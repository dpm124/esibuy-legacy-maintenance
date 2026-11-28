package esibuy.identidad.service;

import esibuy.identidad.dto.SesionCreada;
import esibuy.identidad.model.Sesion;
import esibuy.identidad.repository.SesionRepository;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

import esibuy.identidad.repository.UsuarioRepository;
import org.springframework.data.mongodb.core.MongoTemplate;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.model.RolUsuario;

import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

@Service
public class SesionService {

    /** Lo que dura una sesión desde que se inicia (también la caducidad del token del login). */
    public static final Duration DURACION_SESION = Duration.ofHours(2);
    private static final Duration INACTIVIDAD_ADMIN =
        Duration.ofMinutes(15);

    private static final Duration INACTIVIDAD_GENERAL =
            Duration.ofMinutes(20);
    private static final int BYTES_TOKEN = 32;
    private static final String CAMPO_FECHA_ULTIMA_ACTIVIDAD = "fechaUltimaActividad";

    private final SecureRandom generadorAleatorio = new SecureRandom();

    private final SesionRepository sesionRepository;
    private final UsuarioRepository usuarioRepository;
    private final MongoTemplate mongoTemplate;

    public SesionService(
            SesionRepository sesionRepository,
            UsuarioRepository usuarioRepository,
            MongoTemplate mongoTemplate) {

        this.sesionRepository = sesionRepository;
        this.usuarioRepository = usuarioRepository;
        this.mongoTemplate = mongoTemplate;
    }


    /**
     * Crea una sesión activa con un token aleatorio y devuelve el token en claro.
     * Lo usa el login después de validar las credenciales y las pruebas de HU-07.
     */
    public SesionCreada iniciarSesion(String usuarioId) {
        String token = generarToken();
        Instant ahora = Instant.now();
        Instant expiracion = ahora.plus(DURACION_SESION);
        guardarSesion(usuarioId, token, ahora, expiracion);
        return new SesionCreada(token, expiracion);
    }

    /**
     * Qué: Guarda una sesión para el usuario.
     * Para qué: Persistir su vigencia sin almacenar el token en claro.
     * Cómo: Calcula el hash del token y guarda la sesión con sus fechas.
     */
    private void guardarSesion(String usuarioId, String token, Instant creacion, Instant expiracion) {
        sesionRepository.save(new Sesion(usuarioId, calcularHash(token), creacion, expiracion));
    }

    /**
     * HU-07: invalida la sesión del token recibido. Si el token no existe o la sesión ya estaba cerrada
     * no se hace nada (TDD ciclo 2: cerrar dos veces no falla), para no dar pistas a quien pruebe tokens al azar.
     */
    public void cerrarSesion(String token) {
        sesionRepository.findByToken(calcularHash(token))
                .filter(Sesion::isActiva)
                .ifPresent(sesion -> {
                    sesion.cerrar();
                    sesionRepository.save(sesion);
                });
    }

    /**
     * TDD · HU-07 (ciclo 2): devuelve la sesión del token solo si sigue vigente (activa y sin caducar).
     * Tras cerrar sesión devuelve vacío: hay que volver a iniciar sesión para entrar.
     */

    public Optional<Sesion> buscarSesionVigente(String token) {
        String hashToken = calcularHash(token);
        Instant ahora = Instant.now();

        return sesionRepository.findByToken(hashToken)
                .filter(sesion -> sesion.estaVigente(ahora))
                .flatMap(sesion -> usuarioRepository
                        .findById(sesion.getUsuarioId())
                        .filter(Usuario::estaActivo)
                        .filter(usuario -> usuario.getRol() != null)
                        .flatMap(usuario -> {
                            Duration limite = usuario.getRol() == RolUsuario.ADMIN
                                    ? INACTIVIDAD_ADMIN
                                    : INACTIVIDAD_GENERAL;        
                            return actualizarActividadAtomica(
                                    sesion, hashToken, ahora, limite);
                        }));
    }

    /**
     * Qué: Devuelve el rol real de un usuario según la base de datos.
     * Para qué: Que el front compare el rol guardado en el navegador con el verdadero (PBI 362).
     * Cómo: Busca el usuario por id y devuelve su rol, o null si ya no existe.
     */
    public RolUsuario buscarRol(String usuarioId) {
        return usuarioRepository.findById(usuarioId)
                .map(Usuario::getRol)
                .orElse(null);
    }
    
    /**
     * Comprueba y renueva la actividad de una sesión mediante
     * una única operación atómica de MongoDB.
     *
     * Una sesión caducada o cerrada no puede reactivarse.
     */
    private Optional<Sesion> actualizarActividadAtomica(
            Sesion sesion,
            String hashToken,
            Instant ahora,
            Duration limiteInactividad) {

        Instant umbral = ahora.minus(limiteInactividad);

        // Compatibilidad con sesiones antiguas sin fechaUltimaActividad.
        Criteria actividadVigente = new Criteria().orOperator(
                Criteria.where(CAMPO_FECHA_ULTIMA_ACTIVIDAD).gt(umbral),
                new Criteria().andOperator(
                        Criteria.where(CAMPO_FECHA_ULTIMA_ACTIVIDAD).is(null),
                        Criteria.where("fechaCreacion").gt(umbral)
                )
        );

        Query consulta = new Query(new Criteria().andOperator(
                Criteria.where("token").is(hashToken),
                Criteria.where("usuarioId").is(sesion.getUsuarioId()),
                Criteria.where("activa").is(true),
                Criteria.where("fechaExpiracion").gt(ahora),
                actividadVigente
        ));

        // $max evita retroceder la fecha ante peticiones concurrentes.
        Update actualizacion = new Update()
                .max(CAMPO_FECHA_ULTIMA_ACTIVIDAD, ahora);

        Sesion actualizada = mongoTemplate.findAndModify(
                consulta,
                actualizacion,
                FindAndModifyOptions.options().returnNew(true),
                Sesion.class
        );

        return Optional.ofNullable(actualizada);
    }



    /**
     * Qué: Genera un token de sesión aleatorio.
     * Para qué: Identificar la sesión con un valor difícil de adivinar.
     * Cómo: Genera bytes con SecureRandom y los codifica en Base64 apto para URL.
     */
    private String generarToken() {
        byte[] bytes = new byte[BYTES_TOKEN];
        generadorAleatorio.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /**
     * Qué: Calcula el hash de un token de sesión.
     * Para qué: Buscar y guardar sesiones sin conservar el token en claro.
     * Cómo: Aplica SHA-256 a los bytes UTF-8 y representa el resultado en hexadecimal.
     */
    private static String calcularHash(String token) {
        try {
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(sha256.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException excepcion) {
            // Todas las JVM están obligadas a incluir SHA-256, así que esto no debería ocurrir nunca
            throw new IllegalStateException("SHA-256 no disponible", excepcion);
        }
    }

    /**
     * HU-06: revoca todas las sesiones de un usuario
     * después de restablecer su contraseña.
     */
    public void revocarSesionesUsuario(String usuarioId) {
        sesionRepository.deleteByUsuarioId(usuarioId);
    }

}
