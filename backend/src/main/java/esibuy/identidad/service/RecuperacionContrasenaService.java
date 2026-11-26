
package esibuy.identidad.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import esibuy.identidad.model.RecuperacionContrasena;
import esibuy.identidad.repository.RecuperacionContrasenaRepository;
import esibuy.identidad.repository.UsuarioRepository;
import esibuy.security.correo.CorreoService;
import esibuy.identidad.service.ControlIntentosAutenticacionService.Factor;

import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import esibuy.identidad.model.Usuario;
import esibuy.security.contrasenas.PoliticaContrasena;

import esibuy.identidad.repository.AutenticacionPendienteRepository;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
public class RecuperacionContrasenaService {

    private static final Logger log =
            LoggerFactory.getLogger(RecuperacionContrasenaService.class);

    private static final Duration DURACION_TOKEN =
            Duration.ofMinutes(10);

    private static final int BYTES_TOKEN = 32;

    private final UsuarioRepository usuarioRepository;
    private final RecuperacionContrasenaRepository recuperacionRepository;
    private final CorreoService correoService;
    private final String urlFrontend;

    private final ControlIntentosAutenticacionService controlIntentos;
    
    private final MongoTemplate mongoTemplate;
    private final PasswordEncoder codificadorContrasena;
    private final PoliticaContrasena politicaContrasena;
    private final SesionService sesionService;
    private final AutenticacionPendienteRepository autenticacionPendienteRepository;

    private final SecureRandom generadorAleatorio = new SecureRandom();

    public RecuperacionContrasenaService(
            UsuarioRepository usuarioRepository,
            RecuperacionContrasenaRepository recuperacionRepository,
            CorreoService correoService,
            ControlIntentosAutenticacionService controlIntentos,
            MongoTemplate mongoTemplate,
            PasswordEncoder codificadorContrasena,
            PoliticaContrasena politicaContrasena,
            SesionService sesionService,
            AutenticacionPendienteRepository autenticacionPendienteRepository,
            @Value("${ESIBUY_FRONTEND_URL:https://localhost:4200}")
            String urlFrontend) {

        this.usuarioRepository = usuarioRepository;
        this.recuperacionRepository = recuperacionRepository;
        this.correoService = correoService;
        this.controlIntentos = controlIntentos;
        this.autenticacionPendienteRepository = autenticacionPendienteRepository;
        this.mongoTemplate = mongoTemplate;
        this.codificadorContrasena = codificadorContrasena;
        this.politicaContrasena = politicaContrasena;
        this.sesionService = sesionService;
        this.urlFrontend = urlFrontend;
    }

    /**
     * HU-06: solicita la recuperación de contraseña.
     *
     * Si el correo no está registrado, finaliza sin revelar
     * información sobre la existencia de la cuenta.
     *
     * No crea sesiones ni modifica la contraseña.
     */
    public void solicitarRecuperacion(String correo, String direccionIp) {

        String email = normalizarCorreo(correo);

        if (email.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El correo electrónico es obligatorio");
        }

        boolean ipPermitida = controlIntentos.permitirIntento(
                Factor.RECUPERACION_IP,
                direccionIp
        );

        boolean correoPermitido = controlIntentos.permitirIntento(
                Factor.RECUPERACION_CORREO,
                email
        );

        if (!ipPermitida || !correoPermitido) {
            return;
        }

        usuarioRepository.findByEmail(email).ifPresent(usuario -> {

            String token = generarToken();
            Instant ahora = Instant.now();

            RecuperacionContrasena recuperacion =
                    new RecuperacionContrasena(
                            usuario.getId(),
                            calcularHash(token),
                            ahora,
                            ahora.plus(DURACION_TOKEN)
                    );

            recuperacionRepository.save(recuperacion);

            String enlace = construirEnlace(token);

            try {
                correoService.enviarEnlaceRecuperacion(
                        usuario.getEmail(),
                        enlace
                );
            } catch (RuntimeException excepcion) {

                log.error(
                        "No se pudo enviar el correo de recuperación",
                        excepcion
                );

                try {
                    recuperacionRepository.deleteById(
                            recuperacion.getId()
                    );
                } catch (RuntimeException errorLimpieza) {
                    log.error(
                            "No se pudo limpiar la recuperación fallida",
                            errorLimpieza
                    );
                }
            }
        });
    }

    /**
     * Genera un token criptográficamente seguro de 256 bits.
     */
    private String generarToken() {

        byte[] bytes = new byte[BYTES_TOKEN];
        generadorAleatorio.nextBytes(bytes);

        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(bytes);
    }

    /**
     * Calcula el hash SHA-256 del token.
     * El token original nunca se almacena en MongoDB.
     */
    private static String calcularHash(String token) {

        try {
            MessageDigest sha256 =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash = sha256.digest(
                    token.getBytes(StandardCharsets.UTF_8)
            );

            return HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException excepcion) {
            throw new IllegalStateException(
                    "SHA-256 no disponible",
                    excepcion
            );
        }
    }

    /**
     * Construye el enlace de recuperación utilizando
     * exclusivamente la URL configurada del frontend.
     */
    private String construirEnlace(String token) {

        int fin = urlFrontend.length();

        while (fin > 0 && urlFrontend.charAt(fin - 1) == '/') {
            fin--;
        }

        String base = urlFrontend.substring(0, fin);

        return base
                + "/restablecer-contrasena?token="
                + token;
    }

    /**
     * Qué: Normaliza un correo para recuperación.
     * Para qué: Buscar las cuentas con el mismo formato usado al registrarlas.
     * Cómo: Elimina espacios exteriores, convierte a minúsculas y trata null como texto vacío.
     */
    private static String normalizarCorreo(String correo) {

        if (correo == null) {
            return "";
        }

        return correo.trim().toLowerCase(Locale.ROOT);
    }

    /**
     * HU-06: restablece la contraseña mediante un token
     * temporal de un solo uso.
     *
     * La transacción garantiza que, si falla la operación,
     * no se consume el token ni se modifica parcialmente
     * la contraseña.
     */
    @Transactional(transactionManager = "mfaMongoTransactionManager")
    public void restablecerContrasena(
            String token,
            String nuevaContrasena) {

        if (token == null
                || !token.matches("[A-Za-z0-9_-]{43}")) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El enlace de recuperación no es válido");
        }

        Instant ahora = Instant.now();

        Query consulta = new Query(
                Criteria.where("hashToken")
                        .is(calcularHash(token))
                        .and("consumido").is(false)
                        .and("fechaExpiracion").gt(ahora)
        );

        // Reclamar el token de manera atómica.
        RecuperacionContrasena recuperacion =
                mongoTemplate.findAndModify(
                        consulta,
                        new Update().set("consumido", true),
                        RecuperacionContrasena.class
                );

        if (recuperacion == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El enlace ha caducado o ya se ha utilizado");
        }

        // Recuperar el usuario asociado.
        Usuario usuario = usuarioRepository
                .findById(recuperacion.getUsuarioId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "El enlace de recuperación no es válido"
                ));

        // Aplicar exactamente la política del registro.
        politicaContrasena.validar(
                nuevaContrasena,
                usuario.getEmail(),
                usuario.getNombre()
        );

        // Impedir reutilizar la contraseña actual.
        if (codificadorContrasena.matches(
                nuevaContrasena,
                usuario.getPasswordHash())) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "La nueva contraseña debe ser diferente de la anterior"
                );
        }

        // Guardar la nueva contraseña mediante BCrypt.
        usuario.setPasswordHash(
                codificadorContrasena.encode(nuevaContrasena)
        );

        usuarioRepository.save(usuario);

        
        // Revocar todas las sesiones anteriores.
        sesionService.revocarSesionesUsuario(usuario.getId());

        // Invalidar los procesos MFA pendientes.
        autenticacionPendienteRepository.deleteByUsuarioId(
                usuario.getId()
        );

        // Invalidar todos los enlaces de recuperación.
        recuperacionRepository.deleteByUsuarioId(
                usuario.getId()
        );

        // Notificar al usuario después de confirmar la transacción.
        notificarCambioTrasConfirmacion(usuario.getEmail());
    }

    /**
     * HU-06: programa la notificación de cambio de contraseña.
     *
     * El correo solo se envía después de confirmar
     * correctamente la transacción MongoDB.
     *
     * Un fallo SMTP no revierte una contraseña ya modificada.
     */
    private void notificarCambioTrasConfirmacion(String email) {

        if (!TransactionSynchronizationManager.isSynchronizationActive()
                || !TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException(
                    "La notificación requiere una transacción activa");
        }

        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {

                    @Override
                    public void afterCommit() {
                        try {
                            correoService.enviarConfirmacionCambioContrasena(
                                    email
                            );
                        } catch (RuntimeException excepcion) {
                            log.error(
                                    "No se pudo enviar la confirmación "
                                    + "del cambio de contraseña",
                                    excepcion
                            );
                        }
                    }
                }
        );
    }

}
