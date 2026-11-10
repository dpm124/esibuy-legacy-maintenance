
package esibuy.identidad.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import esibuy.identidad.model.ContadorIntentosAutenticacion;

import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Limita intentos de autenticación por cuenta y factor.
 *
 * Utiliza incrementos atómicos de MongoDB.
 */
@Service
public class ControlIntentosAutenticacionService {

    public enum Factor {
        CONTRASENA,
        CONTRASENA_IP,
        TOTP,
        RECUPERACION_CORREO,
        RECUPERACION_IP
    }

    private static final long SEGUNDOS_VENTANA = 900;
    private static final long SEGUNDOS_VENTANA_LOGIN = 300;
    private static final int MAX_CONTRASENA = 5;
    private static final int MAX_TOTP = 5;

    private static final int MAX_CONTRASENA_IP = 20;

    private static final int MAX_RECUPERACION_CORREO = 3;
    private static final int MAX_RECUPERACION_IP = 10;

    private final MongoTemplate mongoTemplate;

    public ControlIntentosAutenticacionService(
            MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    /**
     * Reserva atómicamente un intento de autenticación.
     *
     * @return true si se permite el intento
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

        long segundosVentana = obtenerSegundosVentana(factor);

        long ventana = Math.floorDiv(
                Instant.now().getEpochSecond(),
                segundosVentana);

        String clave = generarClave(
                factor, identificador, ventana);

        Instant eliminacion = Instant.ofEpochSecond(
                (ventana + 1) * segundosVentana)
                .plus(Duration.ofDays(1));

        Query consulta = new Query(
                Criteria.where("_id").is(clave));

        Update actualizacion = new Update()
                .inc("intentos", 1)
                .setOnInsert("fechaEliminacion", eliminacion);

        FindAndModifyOptions opciones =
                FindAndModifyOptions.options()
                        .upsert(true)
                        .returnNew(true);

        ContadorIntentosAutenticacion contador;

        try {
            contador = mongoTemplate.findAndModify(
                    consulta,
                    actualizacion,
                    opciones,
                    ContadorIntentosAutenticacion.class);

        } catch (DuplicateKeyException excepcion) {
            // Dos primeras solicitudes simultáneas
            // pueden competir al crear el documento.
            // Reintentamos sin upsert.
            contador = mongoTemplate.findAndModify(
                    consulta,
                    actualizacion,
                    FindAndModifyOptions.options()
                            .returnNew(true),
                    ContadorIntentosAutenticacion.class);
        }

        int limite = switch (factor) {
                case CONTRASENA -> MAX_CONTRASENA;
                case CONTRASENA_IP -> MAX_CONTRASENA_IP;
                case TOTP -> MAX_TOTP;
                case RECUPERACION_CORREO -> MAX_RECUPERACION_CORREO;
                case RECUPERACION_IP -> MAX_RECUPERACION_IP;
        };

        return contador != null
                && contador.getIntentos() <= limite;
    }

    /**
     * Reinicia el contador de la ventana actual
     * cuando el factor se verifica correctamente.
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

        long segundosVentana = obtenerSegundosVentana(factor);

        long ventana = Math.floorDiv(
                Instant.now().getEpochSecond(),
                segundosVentana);

        String clave = generarClave(
                factor, identificador, ventana);

        mongoTemplate.remove(
                new Query(Criteria.where("_id").is(clave)),
                ContadorIntentosAutenticacion.class);
    }

    /**
     * Qué: Genera la clave de un contador de intentos.
     * Para qué: Identificar el contador de un factor, usuario y ventana temporal.
     * Cómo: Normaliza el identificador, concatena los componentes y calcula su SHA-256.
     */
    private String generarClave(
            Factor factor,
            String identificador,
            long ventana) {

        String normalizado = identificador
                .trim()
                .toLowerCase(Locale.ROOT);

        String contenido = factor.name()
                + ":" + normalizado
                + ":" + ventana;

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

    private long obtenerSegundosVentana(Factor factor) {
        return factor == Factor.CONTRASENA
                || factor == Factor.CONTRASENA_IP
                ? SEGUNDOS_VENTANA_LOGIN
                : SEGUNDOS_VENTANA;
        }
}
