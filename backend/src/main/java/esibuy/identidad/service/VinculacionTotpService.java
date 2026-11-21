
package esibuy.identidad.service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.List;
import java.util.OptionalLong;
import java.util.stream.IntStream;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import org.springframework.transaction.annotation.Transactional;

import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import esibuy.identidad.dto.VinculacionTotpPreparada;
import esibuy.identidad.model.AutenticacionPendiente;
import esibuy.identidad.model.ConfiguracionTotp;
import esibuy.identidad.model.EstadoAutenticacion;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.ConfiguracionTotpRepository;
import esibuy.identidad.repository.UsuarioRepository;
import esibuy.security.mfa.CifradoTotpService;
import esibuy.security.mfa.SecretoTotpCifrado;
import esibuy.security.mfa.TotpService;

/**
 * Prepara la vinculación de un autenticador TOTP a una cuenta.
 *
 * Solo admite procesos temporales que hayan alcanzado el
 * estado CONFIGURACION_TOTP_PENDIENTE.
 *
 * No activa el segundo factor ni concede acceso a ESIBuy.
 */
@Service
public class VinculacionTotpService {

    private final MongoTemplate mongoTemplate;

    private static final String EMISOR = "ESIBuy";
    private static final int NUMERO_CODIGOS_RESPALDO = 8;
    private static final int LIMITE_CODIGO_RESPALDO = 100_000_000;

    private final AutenticacionPendienteService procesos;
    private final UsuarioRepository usuarios;
    private final ConfiguracionTotpRepository configuraciones;
    private final TotpService totpService;
    private final CifradoTotpService cifradoService;
    private final PasswordEncoder passwordEncoder;

    public VinculacionTotpService(
            AutenticacionPendienteService procesos,
            UsuarioRepository usuarios,
            ConfiguracionTotpRepository configuraciones,
            TotpService totpService,
            CifradoTotpService cifradoService,
            MongoTemplate mongoTemplate,
            PasswordEncoder passwordEncoder) {

        this.procesos = procesos;
        this.usuarios = usuarios;
        this.configuraciones = configuraciones;
        this.totpService = totpService;
        this.cifradoService = cifradoService;
        this.mongoTemplate = mongoTemplate;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Prepara la vinculación usando un proceso de
     * autenticación parcial autorizado.
     *
     * @param tokenProceso identificador temporal secreto
     * @return datos para presentar el QR de vinculación
     */
    public VinculacionTotpPreparada prepararVinculacion(
            String tokenProceso) {

        AutenticacionPendiente proceso = procesos
                .buscarProcesoVigente(tokenProceso)
                .filter(p -> p.getEstado()
                        == EstadoAutenticacion.CONFIGURACION_TOTP_PENDIENTE)
                .orElseThrow(() -> new IllegalStateException(
                        "Proceso de vinculación no válido"));

        Usuario usuario = usuarios.findById(proceso.getUsuarioId())
                .filter(Usuario::estaActivo)
                .orElseThrow(() -> new IllegalStateException(
                        "No se puede configurar el autenticador"));

        if (usuario.getEmail() == null
                || usuario.getEmail().isBlank()) {
            throw new IllegalStateException(
                    "El usuario no tiene un correo válido");
        }

        Instant ahora = Instant.now();

        
        ConfiguracionTotp configuracion = configuraciones
                .findByUsuarioId(usuario.getId())
                .map(existente -> recuperarSiCaducada(
                        existente, proceso, ahora))
                .orElseGet(() -> crearConfiguracion(
                        usuario.getId(), proceso));


        
        if (!configuracion.estaPendiente(ahora)
                || !proceso.getHashTokenProceso().equals(
                        configuracion.getHashTokenProcesoConfiguracion())) {

        throw new IllegalStateException(
                "La configuración no está disponible para este proceso");
        }


        String secreto = cifradoService.descifrar(
                usuario.getId(),
                configuracion.getSecretoCifrado(),
                configuracion.getVectorInicializacion());

        String uri = generarUri(usuario.getEmail(), secreto);

        return new VinculacionTotpPreparada(
                uri,
                configuracion.getFechaExpiracionConfiguracion());
    }

    /**
     * Crea y almacena una configuración todavía inactiva.
     */
    private ConfiguracionTotp crearConfiguracion(
            String usuarioId,
            AutenticacionPendiente proceso) {

        String secreto = totpService.generarSecreto();

        SecretoTotpCifrado cifrado =
                cifradoService.cifrar(usuarioId, secreto);

        ConfiguracionTotp configuracion = new ConfiguracionTotp(
                usuarioId,
                cifrado.secretoCifrado(),
                cifrado.vectorInicializacion(),
                Instant.now(),
                proceso.getFechaExpiracion(),
                proceso.getHashTokenProceso());

        return configuraciones.insert(configuracion);
    }

    /**
     * Construye una URI compatible con aplicaciones TOTP.
     */
    private static String generarUri(
            String correo,
            String secretoBase32) {

        return "otpauth://totp/"
                + codificar(EMISOR)
                + ":"
                + codificar(correo)
                + "?secret="
                + secretoBase32
                + "&issuer="
                + codificar(EMISOR)
                + "&algorithm=SHA1"
                + "&digits=6"
                + "&period=30";
    }

    /**
     * Qué: Codifica un valor para la URI del autenticador.
     * Para qué: Representar correctamente emisores y correos en la URI TOTP.
     * Cómo: Aplica codificación URL UTF-8 y representa espacios como %20.
     */
    private static String codificar(String valor) {
        return URLEncoder.encode(valor, StandardCharsets.UTF_8)
                .replace("+", "%20");
    }
    
        /**
         * Recupera una configuración TOTP que haya caducado
         * sin llegar a activarse.
         *
         * No modifica configuraciones activas ni pendientes
         * que todavía estén vigentes.
         *
         * La renovación del secreto y su asociación al nuevo
         * proceso se realizan atómicamente en MongoDB.
         *
         * @param existente configuración encontrada
         * @param proceso proceso temporal autorizado
         * @param ahora instante de comprobación
         * @return configuración vigente para el proceso
         */
        private ConfiguracionTotp recuperarSiCaducada(
                ConfiguracionTotp existente,
                AutenticacionPendiente proceso,
                Instant ahora) {

        if (existente.estaActiva()) {
                throw new IllegalStateException(
                        "El autenticador ya está configurado");
        }

        // Las configuraciones todavía vigentes no se sustituyen.
        // La comprobación de propiedad se mantiene en
        // prepararVinculacion().
        if (existente.estaPendiente(ahora)) {
                return existente;
        }

        Instant expiracionAnterior =
                existente.getFechaExpiracionConfiguracion();

        String hashAnterior =
                existente.getHashTokenProcesoConfiguracion();

        if (expiracionAnterior == null
                || expiracionAnterior.isAfter(ahora)
                || hashAnterior == null
                || hashAnterior.isBlank()
                || !proceso.getFechaExpiracion().isAfter(ahora)) {
                throw new IllegalStateException(
                        "No se puede recuperar la configuración TOTP");
        }

        // Generar un secreto nuevo: nunca reutilizar el caducado.
        String nuevoSecreto = totpService.generarSecreto();

        SecretoTotpCifrado cifrado = cifradoService.cifrar(
                proceso.getUsuarioId(),
                nuevoSecreto);

        Query consulta = new Query(
                Criteria.where(ConfiguracionTotp::getUsuarioId)
                        .is(proceso.getUsuarioId())
                        .and(ConfiguracionTotp::getHashTokenProcesoConfiguracion)
                        .is(hashAnterior)
                        .and(ConfiguracionTotp::getFechaActivacion)
                        .is(null)
                        .and(ConfiguracionTotp::getFechaExpiracionConfiguracion)
                        .lte(ahora)
                        .and(ConfiguracionTotp::getUltimoPeriodoAceptado)
                        .is(null)
        );

        Update actualizacion = new Update()
                .set(ConfiguracionTotp::getHashTokenProcesoConfiguracion,
                        proceso.getHashTokenProceso())
                .set(ConfiguracionTotp::getSecretoCifrado,
                        cifrado.secretoCifrado())
                .set(ConfiguracionTotp::getVectorInicializacion,
                        cifrado.vectorInicializacion())
                .set(ConfiguracionTotp::getFechaCreacion, ahora)
                .set(ConfiguracionTotp::getFechaExpiracionConfiguracion,
                        proceso.getFechaExpiracion());

        ConfiguracionTotp renovada = mongoTemplate.findAndModify(
                consulta,
                actualizacion,
                FindAndModifyOptions.options().returnNew(true),
                ConfiguracionTotp.class
        );

        if (renovada == null) {
                throw new IllegalStateException(
                        "No se pudo recuperar la configuración TOTP");
        }

        return renovada;
        }


    
        /**
         * Confirma y activa una configuración TOTP pendiente, generando códigos de respaldo.
         *
         * El proceso temporal se reserva atómicamente antes
         * de modificar la configuración del autenticador.
         *
         * No crea una sesión definitiva ni concede permisos.
         *
         * @param tokenProceso token temporal de autenticación
         * @param codigo código TOTP proporcionado por el usuario
         * @return lista de códigos de respaldo generados en texto plano, o lista vacía si falla la verificación
         */
        @Transactional(transactionManager = "mfaMongoTransactionManager")
        public List<String> confirmarVinculacion(
                String tokenProceso,
                String codigo) {

        EstadoAutenticacion estadoRequerido =
                EstadoAutenticacion.CONFIGURACION_TOTP_PENDIENTE;

        AutenticacionPendiente proceso = procesos
                .buscarProcesoVigente(tokenProceso)
                .filter(p -> p.getEstado() == estadoRequerido)
                .orElseThrow(() -> new IllegalStateException(
                        "Proceso de vinculación no válido"));

        Usuario usuario = usuarios.findById(proceso.getUsuarioId())
                .filter(Usuario::estaActivo)
                .orElseThrow(() -> new IllegalStateException(
                        "No se puede configurar el autenticador"));

        Instant ahora = Instant.now();

        
        ConfiguracionTotp configuracion = configuraciones
                .findByUsuarioId(usuario.getId())
                .filter(c -> c.estaPendiente(ahora))
                .filter(c -> proceso.getHashTokenProceso().equals(
                        c.getHashTokenProcesoConfiguracion()))
                .orElseThrow(() -> new IllegalStateException(
                        "Configuración TOTP no disponible"));


        String secreto = cifradoService.descifrar(
                usuario.getId(),
                configuracion.getSecretoCifrado(),
                configuracion.getVectorInicializacion());

        OptionalLong periodo = totpService.buscarPeriodoValido(
                secreto,
                codigo,
                ahora);

        // Código incorrecto: registrar fallo sin cambiar de estado.
        if (periodo.isEmpty()) {
                procesos.registrarIntentoFallido(
                        tokenProceso,
                        estadoRequerido);
                return List.of();
        }

        // Reservar el proceso antes de activar el autenticador.
        if (!procesos.reservarActivacionTotp(
                tokenProceso, usuario.getId())) {
                return List.of();
        }

        List<String> codigosPlanos = generarCodigosRespaldo();
        List<String> codigosHasheados = passwordEncoder != null
                ? codigosPlanos.stream().map(passwordEncoder::encode).toList()
                : codigosPlanos;

        // Activar TOTP solamente si sigue sin activar y vigente.
        Query consulta = new Query(
                Criteria.where(ConfiguracionTotp::getUsuarioId)
                        .is(usuario.getId())
                        .and(ConfiguracionTotp::getFechaActivacion)
                        .is(null)
                        .and(ConfiguracionTotp::getFechaExpiracionConfiguracion)
                        .gt(Instant.now())
                        .and(ConfiguracionTotp::getUltimoPeriodoAceptado)
                        .is(null)
                        .and(ConfiguracionTotp::getHashTokenProcesoConfiguracion)
                        .is(proceso.getHashTokenProceso())
        );

        Update actualizacion = new Update()
                .set(ConfiguracionTotp::getFechaActivacion, Instant.now())
                .set(ConfiguracionTotp::getUltimoPeriodoAceptado, periodo.getAsLong())
                .set("codigosRespaldo", codigosHasheados);

        ConfiguracionTotp activada = mongoTemplate.findAndModify(
                consulta,
                actualizacion,
                FindAndModifyOptions.options().returnNew(true),
                ConfiguracionTotp.class);

        if (activada == null) {
                throw new IllegalStateException(
                        "No se pudo activar la configuración TOTP");
        }

        // La vinculación solo finaliza si se actualiza el proceso.
        if (!procesos.finalizarActivacionTotp(
                tokenProceso, usuario.getId())) {
                throw new IllegalStateException(
                        "No se pudo completar el proceso de vinculación");
        }

        return codigosPlanos;
        }

        public List<String> generarCodigosRespaldo() {
                SecureRandom random = new SecureRandom();
                return IntStream.range(0, NUMERO_CODIGOS_RESPALDO)
                        .mapToObj(i -> String.format("%08d", random.nextInt(LIMITE_CODIGO_RESPALDO)))
                        .toList();
        }

}
