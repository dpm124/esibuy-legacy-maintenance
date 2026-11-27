package esibuy.identidad.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import esibuy.identidad.model.ContadorIntentosAutenticacion;
import esibuy.identidad.model.RegistroBloqueo;
import esibuy.identidad.repository.RegistroBloqueoRepository;

/**
 * Controla intentos de autenticación y gestiona el bloqueo progresivo
 * tras intentos fallidos repetidos por cuenta e IP.
 *
 * Duraciones progresivas por cuenta:
 * - Nivel 1: 30 segundos tras 5 fallos en 10 minutos.
 * - Nivel 2: 2 minutos si continúan los fallos.
 * - Nivel 3: 4 minutos.
 * - Nivel 4+: 5 minutos.
 *
 * Registra eventos de bloqueo para revisión administrativa sin exponer PII.
 */
@Service
public class ControlIntentosAutenticacionService {

    private static final Logger LOG = LoggerFactory.getLogger(ControlIntentosAutenticacionService.class);

    public enum Factor {
        CONTRASENA,
        CONTRASENA_IP,
        TOTP,
        CODIGO_CORREO,
        RECUPERACION_CORREO,
        RECUPERACION_IP
    }

    public static final long DURACION_BLOQUEO_NIVEL_1 = 30L;       // 30 segundos
    public static final long DURACION_BLOQUEO_NIVEL_2 = 120L;      // 2 minutos
    public static final long DURACION_BLOQUEO_NIVEL_3 = 240L;      // 4 minutos
    public static final long DURACION_BLOQUEO_NIVEL_4 = 300L;      // 5 minutos

    private static final long SEGUNDOS_VENTANA_CUENTA = 600L;      // 10 minutos
    private static final long SEGUNDOS_VENTANA_IP = 600L;          // 10 minutos
    private static final long SEGUNDOS_VENTANA_RECUPERACION = 900L;// 15 minutos

    private static final int MAX_INTENTOS_CUENTA = 5;
    private static final int MAX_INTENTOS_IP = 20;
    private static final int MAX_RECUPERACION_CORREO = 3;
    private static final int MAX_RECUPERACION_IP = 10;

    private final MongoTemplate mongoTemplate;
    private final RegistroBloqueoRepository registroBloqueoRepository;

    public ControlIntentosAutenticacionService(
            MongoTemplate mongoTemplate) {
        this(mongoTemplate, null);
    }

    @Autowired
    public ControlIntentosAutenticacionService(
            MongoTemplate mongoTemplate,
            @Autowired(required = false) RegistroBloqueoRepository registroBloqueoRepository) {
        this.mongoTemplate = mongoTemplate;
        this.registroBloqueoRepository = registroBloqueoRepository;
    }

    /**
     * Evalúa y registra atómicamente un intento de autenticación.
     *
     * @param factor tipo de factor o comprobación
     * @param identificador cuenta (correo / id) o dirección IP
     * @return true si el intento está permitido; false si está bloqueado
     */
    @Transactional(
        transactionManager = "mfaMongoTransactionManager",
        propagation = Propagation.NOT_SUPPORTED
    )
    public boolean permitirIntento(
            Factor factor,
            String identificador) {

        if (factor == null
                || identificador == null
                || identificador.isBlank()) {
            return false;
        }

        Instant ahora = Instant.now();
        String clave = generarClave(factor, identificador);

        if (esFactorCuenta(factor)) {
            return procesarIntentoCuenta(factor, identificador, clave, ahora);
        } else if (factor == Factor.CONTRASENA_IP) {
            return procesarIntentoIp(factor, identificador, clave, ahora);
        } else {
            return procesarIntentoRecuperacion(factor, identificador, clave, ahora);
        }
    }

    private boolean esFactorCuenta(Factor factor) {
        return factor == Factor.CONTRASENA
                || factor == Factor.TOTP
                || factor == Factor.CODIGO_CORREO;
    }

    /**
     * Aplica la progresión de bloqueos por cuenta (30s, 2m, 4m, 5m).
     */
    private synchronized boolean procesarIntentoCuenta(
            Factor factor,
            String identificador,
            String clave,
            Instant ahora) {

        ContadorIntentosAutenticacion contador =
                mongoTemplate.findById(clave, ContadorIntentosAutenticacion.class);

        if (contador == null) {
            Instant eliminacion = ahora.plus(Duration.ofDays(1));
            contador = new ContadorIntentosAutenticacion(
                    clave,
                    1,
                    ahora,
                    ahora,
                    null,
                    0,
                    eliminacion
            );
            try {
                mongoTemplate.insert(contador);
            } catch (DuplicateKeyException e) {
                contador = mongoTemplate.findById(clave, ContadorIntentosAutenticacion.class);
                if (contador == null) {
                    return true;
                }
            }
            return true;
        }

        // 1. Si está activamente bloqueado, se rechaza
        if (contador.estaBloqueado(ahora)) {
            return false;
        }

        // 2. Si pasaron más de 10 minutos desde el último intento, se reinicia la ventana y se limpian penalizaciones previas
        if (contador.getUltimoIntento() != null
                && Duration.between(contador.getUltimoIntento(), ahora).getSeconds() > SEGUNDOS_VENTANA_CUENTA) {
            contador.setPrimerIntento(ahora);
            contador.setIntentos(1);
            contador.setUltimoIntento(ahora);
            contador.setNivelBloqueo(0);
            contador.setBloqueadoHasta(null);
            contador.setPostBloqueoPendiente(false);
            mongoTemplate.save(contador);
            return true;
        }

        // 3. Si el bloqueo previo ha expirado: el usuario tiene derecho a 1 intento para ingresar credenciales
        if (contador.getBloqueadoHasta() != null && !contador.estaBloqueado(ahora)) {
            // El bloqueo ya expiró. Levantamos el bloqueo temporal para permitir este intento.
            contador.setBloqueadoHasta(null);
            contador.setPostBloqueoPendiente(true);
            contador.setUltimoIntento(ahora);
            mongoTemplate.save(contador);
            return true;
        }

        // 4. Si se concedió el intento post-bloqueo y vuelve a llegar un intento sin haberse reiniciado,
        // significa que el intento previo falló: progresa el bloqueo al siguiente nivel
        if (contador.isPostBloqueoPendiente()) {
            int siguienteNivel = Math.min(contador.getNivelBloqueo() + 1, 4);
            long duracion = obtenerDuracionBloqueoPorNivel(siguienteNivel);
            Instant nuevoBloqueoHasta = ahora.plusSeconds(duracion);

            contador.setNivelBloqueo(siguienteNivel);
            contador.setBloqueadoHasta(nuevoBloqueoHasta);
            contador.setPostBloqueoPendiente(false);
            contador.setUltimoIntento(ahora);
            mongoTemplate.save(contador);

            registrarEventoBloqueo(
                    factor,
                    identificador,
                    siguienteNivel,
                    duracion,
                    ahora,
                    nuevoBloqueoHasta,
                    "BLOQUEO_CUENTA"
            );
            return false;
        }

        // 5. Si pasaron más de 10 minutos desde el primer intento (sin bloqueo previo activo), reiniciamos la ventana
        if (contador.getPrimerIntento() != null
                && Duration.between(contador.getPrimerIntento(), ahora).getSeconds() > SEGUNDOS_VENTANA_CUENTA) {
            contador.setPrimerIntento(ahora);
            contador.setIntentos(1);
            contador.setUltimoIntento(ahora);
            contador.setNivelBloqueo(0);
            contador.setBloqueadoHasta(null);
            contador.setPostBloqueoPendiente(false);
            mongoTemplate.save(contador);
            return true;
        }

        // 5. Incremento de intentos dentro de la ventana de 10 minutos
        int nuevosIntentos = contador.getIntentos() + 1;
        contador.setIntentos(nuevosIntentos);
        contador.setUltimoIntento(ahora);

        if (nuevosIntentos <= MAX_INTENTOS_CUENTA) {
            mongoTemplate.save(contador);
            return true;
        }

        // 6. Al superar los 5 intentos fallidos en 10 minutos: Bloqueo Nivel 1 (30 segundos)
        long duracion = DURACION_BLOQUEO_NIVEL_1;
        Instant nuevoBloqueoHasta = ahora.plusSeconds(duracion);
        contador.setNivelBloqueo(1);
        contador.setBloqueadoHasta(nuevoBloqueoHasta);
        contador.setPostBloqueoPendiente(false);
        mongoTemplate.save(contador);

        registrarEventoBloqueo(
                factor,
                identificador,
                1,
                duracion,
                ahora,
                nuevoBloqueoHasta,
                "BLOQUEO_CUENTA"
        );
        return false;
    }

    /**
     * Aplica el límite de intentos por dirección IP (máximo 20 intentos en 10 minutos).
     */
    private synchronized boolean procesarIntentoIp(
            Factor factor,
            String identificador,
            String clave,
            Instant ahora) {

        ContadorIntentosAutenticacion contador =
                mongoTemplate.findById(clave, ContadorIntentosAutenticacion.class);

        if (contador == null) {
            Instant eliminacion = ahora.plus(Duration.ofDays(1));
            contador = new ContadorIntentosAutenticacion(
                    clave,
                    1,
                    ahora,
                    ahora,
                    null,
                    0,
                    eliminacion
            );
            try {
                mongoTemplate.insert(contador);
            } catch (DuplicateKeyException e) {
                contador = mongoTemplate.findById(clave, ContadorIntentosAutenticacion.class);
                if (contador == null) {
                    return true;
                }
            }
            return true;
        }

        if (contador.estaBloqueado(ahora)) {
            return false;
        }

        if (contador.getPrimerIntento() != null
                && Duration.between(contador.getPrimerIntento(), ahora).getSeconds() > SEGUNDOS_VENTANA_IP) {
            contador.setPrimerIntento(ahora);
            contador.setIntentos(1);
            contador.setUltimoIntento(ahora);
            contador.setBloqueadoHasta(null);
            mongoTemplate.save(contador);
            return true;
        }

        int nuevosIntentos = contador.getIntentos() + 1;
        contador.setIntentos(nuevosIntentos);
        contador.setUltimoIntento(ahora);

        if (nuevosIntentos <= MAX_INTENTOS_IP) {
            mongoTemplate.save(contador);
            return true;
        }

        long restantes = SEGUNDOS_VENTANA_IP - Duration.between(contador.getPrimerIntento(), ahora).getSeconds();
        if (restantes <= 0) {
            restantes = 30L;
        }
        Instant nuevoBloqueoHasta = ahora.plusSeconds(restantes);
        contador.setBloqueadoHasta(nuevoBloqueoHasta);
        mongoTemplate.save(contador);

        registrarEventoBloqueo(
                factor,
                identificador,
                1,
                restantes,
                ahora,
                nuevoBloqueoHasta,
                "BLOQUEO_IP"
        );
        return false;
    }

    /**
     * Procesa intentos de recuperación de contraseña.
     */
    private synchronized boolean procesarIntentoRecuperacion(
            Factor factor,
            String identificador,
            String clave,
            Instant ahora) {

        ContadorIntentosAutenticacion contador =
                mongoTemplate.findById(clave, ContadorIntentosAutenticacion.class);

        int limite = factor == Factor.RECUPERACION_CORREO
                ? MAX_RECUPERACION_CORREO
                : MAX_RECUPERACION_IP;

        if (contador == null) {
            Instant eliminacion = ahora.plus(Duration.ofDays(1));
            contador = new ContadorIntentosAutenticacion(
                    clave,
                    1,
                    ahora,
                    ahora,
                    null,
                    0,
                    eliminacion
            );
            try {
                mongoTemplate.insert(contador);
            } catch (DuplicateKeyException e) {
                contador = mongoTemplate.findById(clave, ContadorIntentosAutenticacion.class);
                if (contador == null) {
                    return true;
                }
            }
            return true;
        }

        if (contador.getPrimerIntento() != null
                && Duration.between(contador.getPrimerIntento(), ahora).getSeconds() > SEGUNDOS_VENTANA_RECUPERACION) {
            contador.setPrimerIntento(ahora);
            contador.setIntentos(1);
            contador.setUltimoIntento(ahora);
            mongoTemplate.save(contador);
            return true;
        }

        int nuevosIntentos = contador.getIntentos() + 1;
        contador.setIntentos(nuevosIntentos);
        contador.setUltimoIntento(ahora);
        mongoTemplate.save(contador);

        return nuevosIntentos <= limite;
    }

    /**
     * Comprueba si una cuenta o IP está actualmente bloqueada sin registrar ni sumar intentos.
     */
    public boolean estaBloqueado(Factor factor, String identificador) {
        if (factor == null || identificador == null || identificador.isBlank()) {
            return false;
        }

        String clave = generarClave(factor, identificador);
        ContadorIntentosAutenticacion contador =
                mongoTemplate.findById(clave, ContadorIntentosAutenticacion.class);

        return contador != null && contador.estaBloqueado(Instant.now());
    }

    /**
     * Obtiene los segundos restantes de bloqueo de la cuenta o IP.
     */
    public long obtenerSegundosRestantesBloqueo(Factor factor, String identificador) {
        if (factor == null || identificador == null || identificador.isBlank()) {
            return DURACION_BLOQUEO_NIVEL_1;
        }

        String clave = generarClave(factor, identificador);
        ContadorIntentosAutenticacion contador =
                mongoTemplate.findById(clave, ContadorIntentosAutenticacion.class);

        if (contador == null) {
            return DURACION_BLOQUEO_NIVEL_1;
        }

        Instant ahora = Instant.now();
        if (contador.getBloqueadoHasta() != null && contador.getBloqueadoHasta().isAfter(ahora)) {
            long segundos = Duration.between(ahora, contador.getBloqueadoHasta()).getSeconds();
            return Math.max(segundos, 1L);
        }

        if (contador.getNivelBloqueo() > 0) {
            return obtenerDuracionBloqueoPorNivel(contador.getNivelBloqueo());
        }

        return DURACION_BLOQUEO_NIVEL_1;
    }

    /**
     * Devuelve el nivel actual de bloqueo (0 si no está bloqueado).
     */
    public int obtenerNivelBloqueo(Factor factor, String identificador) {
        if (factor == null || identificador == null || identificador.isBlank()) {
            return 0;
        }

        String clave = generarClave(factor, identificador);
        ContadorIntentosAutenticacion contador =
                mongoTemplate.findById(clave, ContadorIntentosAutenticacion.class);

        return contador != null ? contador.getNivelBloqueo() : 0;
    }

    /**
     * Reinicia el contador de intentos y desbloquea tras un acceso correcto.
     */
    @Transactional(
        transactionManager = "mfaMongoTransactionManager",
        propagation = Propagation.NOT_SUPPORTED
    )
    public void reiniciarIntentos(
            Factor factor,
            String identificador) {

        if (factor == null
                || identificador == null
                || identificador.isBlank()) {
            return;
        }

        String clave = generarClave(factor, identificador);

        mongoTemplate.remove(
                new Query(Criteria.where("_id").is(clave)),
                ContadorIntentosAutenticacion.class);
    }

    /**
     * Reinicia todos los factores de una cuenta tras un inicio de sesión exitoso.
     */
    public void reiniciarIntentosCuenta(String correo, String usuarioId) {
        if (correo != null && !correo.isBlank()) {
            reiniciarIntentos(Factor.CONTRASENA, correo);
        }
        if (usuarioId != null && !usuarioId.isBlank()) {
            reiniciarIntentos(Factor.TOTP, usuarioId);
            reiniciarIntentos(Factor.CODIGO_CORREO, usuarioId);
        }
    }

    /**
     * Devuelve la duración en segundos del bloqueo según el nivel de progresión.
     */
    public static long obtenerDuracionBloqueoPorNivel(int nivel) {
        return switch (nivel) {
            case 1 -> DURACION_BLOQUEO_NIVEL_1; // 30s
            case 2 -> DURACION_BLOQUEO_NIVEL_2; // 2 min
            case 3 -> DURACION_BLOQUEO_NIVEL_3; // 4 min
            default -> DURACION_BLOQUEO_NIVEL_4; // 5 min
        };
    }

    /**
     * Registra un evento de bloqueo para revisión administrativa.
     * No almacena contraseñas, códigos ni datos personales en claro.
     */
    private void registrarEventoBloqueo(
            Factor factor,
            String identificador,
            int nivelBloqueo,
            long duracionSegundos,
            Instant fechaBloqueo,
            Instant bloqueadoHasta,
            String tipoBloqueo) {

        String idAnonimizado = anonimizar(identificador);

        RegistroBloqueo evento = new RegistroBloqueo(
                factor.name(),
                idAnonimizado,
                nivelBloqueo,
                duracionSegundos,
                fechaBloqueo,
                bloqueadoHasta,
                tipoBloqueo
        );

        try {
            if (registroBloqueoRepository != null) {
                registroBloqueoRepository.save(evento);
            } else {
                mongoTemplate.save(evento);
            }
        } catch (Exception e) {
            LOG.error("Error al persistir registro de bloqueo", e);
        }

        LOG.warn("Bloqueo de seguridad registrado para revisión administrativa: factor={}, tipo={}, nivel={}, duracion={}s, idAnonimizado={}",
                factor.name(), tipoBloqueo, nivelBloqueo, duracionSegundos, idAnonimizado);
    }

    /**
     * Anonimiza un identificador mediante SHA-256 para no almacenar datos personales en claro.
     */
    private String anonimizar(String texto) {
        if (texto == null || texto.isBlank()) {
            return "anonimo";
        }
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(texto.trim().toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            return "hash_error";
        }
    }

    /**
     * Genera la clave única SHA-256 para el factor e identificador.
     */
    private String generarClave(
            Factor factor,
            String identificador) {

        String normalizado = identificador
                .trim()
                .toLowerCase(Locale.ROOT);

        String contenido = factor.name()
                + ":" + normalizado;

        try {
            byte[] hash = MessageDigest
                    .getInstance("SHA-256")
                    .digest(contenido.getBytes(
                            StandardCharsets.UTF_8));

            return HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException excepcion) {
            throw new IllegalStateException(
                    "SHA-256 no disponible", excepcion);
        }
    }
}
