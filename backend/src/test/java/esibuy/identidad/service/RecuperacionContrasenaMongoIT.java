
package esibuy.identidad.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.server.ResponseStatusException;

import esibuy.identidad.model.AutenticacionPendiente;
import esibuy.identidad.model.RecuperacionContrasena;
import esibuy.identidad.model.Sesion;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.RecuperacionContrasenaRepository;
import esibuy.identidad.repository.UsuarioRepository;
import esibuy.security.correo.CorreoService;

import org.bson.Document;
import org.bson.types.ObjectId;
import com.mongodb.client.model.Filters;

import esibuy.identidad.repository.SesionRepository;
import esibuy.identidad.repository.AutenticacionPendienteRepository;

import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Timeout;
import org.springframework.http.HttpStatus;

import com.mongodb.MongoException;
import org.springframework.dao.DataIntegrityViolationException;

@SpringBootTest(properties = {
        "spring.mongodb.database=esibuy_hu06_integracion"
})
@EnabledIfEnvironmentVariable(
        named = "ESIBUY_RUN_HU06_IT",
        matches = "true"
)
class RecuperacionContrasenaMongoIT {

    private static final String BASE_DATOS =
            "esibuy_hu06_integracion";

    private static final String CONTRASENA_ANTIGUA =
            "Inicial123!";

    private static final String CONTRASENA_NUEVA =
            "NuevaClave9!";

    @Autowired
    private RecuperacionContrasenaService servicio;

    @Autowired
    private UsuarioRepository usuarios;

    @Autowired
    private RecuperacionContrasenaRepository recuperaciones;

    @Autowired
    private PasswordEncoder codificador;

    @Autowired
    private MongoTemplate mongoTemplate;

    @Autowired
    private SesionRepository sesionesRepository;

    @Autowired
    private AutenticacionPendienteRepository autenticacionesRepository;

    @MockitoBean
    private CorreoService correos;

    private String usuarioId;
    private String email;
    private String token;
    private String recuperacionId;

    @BeforeEach
    void preparar() throws Exception {

        assertEquals(BASE_DATOS, mongoTemplate.getDb().getName(),
                "La prueba no está usando la base de datos aislada");

        // Las colecciones deben existir antes de la transacción.
        if (!mongoTemplate.collectionExists(Sesion.class)) {
            mongoTemplate.createCollection(Sesion.class);
        }

        if (!mongoTemplate.collectionExists(
                AutenticacionPendiente.class)) {
            mongoTemplate.createCollection(
                    AutenticacionPendiente.class);
        }

        email = "hu06-" + UUID.randomUUID() + "@example.com";

        Usuario usuario = new Usuario();
        usuario.setEmail(email);
        usuario.setNombre("Prueba");
        usuario.setPasswordHash(
                codificador.encode(CONTRASENA_ANTIGUA));

        usuarioId = usuarios.save(usuario).getId();

        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);

        token = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(bytes);

        byte[] hash = MessageDigest
                .getInstance("SHA-256")
                .digest(token.getBytes(StandardCharsets.UTF_8));

        String hashToken = HexFormat.of().formatHex(hash);

        RecuperacionContrasena recuperacion =
                new RecuperacionContrasena(
                        usuarioId,
                        hashToken,
                        Instant.now(),
                        Instant.now().plusSeconds(600));

        recuperacionId =
                recuperaciones.save(recuperacion).getId();
    }

    @AfterEach
    void limpiar() {

        if (BASE_DATOS.equals(mongoTemplate.getDb().getName())
                && usuarioId != null) {
            
            sesionesRepository.deleteByUsuarioId(usuarioId);
            autenticacionesRepository.deleteByUsuarioId(usuarioId);
            recuperaciones.deleteByUsuarioId(usuarioId);
            usuarios.deleteById(usuarioId);
        }
    }

    @Test
    void debeRestablecerYNoPermitirReutilizacion() {

        servicio.restablecerContrasena(
                token, CONTRASENA_NUEVA);

        Usuario actualizado = usuarios.findById(usuarioId)
                .orElseThrow();

        assertTrue(codificador.matches(
                CONTRASENA_NUEVA,
                actualizado.getPasswordHash()));

        assertFalse(recuperaciones.existsById(recuperacionId));

        verify(correos).enviarConfirmacionCambioContrasena(
                email);

        assertThrows(
                ResponseStatusException.class,
                () -> servicio.restablecerContrasena(
                        token, CONTRASENA_NUEVA));
    }

    @Test
    void debeRevertirConsumoSiLaContrasenaEsInvalida() {

        assertThrows(
                ResponseStatusException.class,
                () -> servicio.restablecerContrasena(
                        token, "debil"));

        RecuperacionContrasena recuperacion =
                recuperaciones.findById(recuperacionId)
                        .orElseThrow();

        assertFalse(recuperacion.isConsumido());

        Usuario usuario = usuarios.findById(usuarioId)
                .orElseThrow();

        assertTrue(codificador.matches(
                CONTRASENA_ANTIGUA,
                usuario.getPasswordHash()));

        verify(correos, never())
                .enviarConfirmacionCambioContrasena(email);

        // El mismo enlace sigue siendo válido para
        // establecer una contraseña que cumpla la política.
        servicio.restablecerContrasena(
                token, CONTRASENA_NUEVA);

        Usuario actualizado = usuarios.findById(usuarioId)
                .orElseThrow();

        assertTrue(codificador.matches(
                CONTRASENA_NUEVA,
                actualizado.getPasswordHash()));
    }

    @Test
    void debeRevocarSesionesYProcesosMfa() {

        // Crear una sesión real del usuario.
        String hashSesion = "a".repeat(64);

        sesionesRepository.save(new Sesion(
                usuarioId,
                hashSesion,
                Instant.now(),
                Instant.now().plusSeconds(3600)
        ));

        assertTrue(
                sesionesRepository.findByToken(hashSesion)
                        .isPresent()
        );

        // Crear un proceso MFA directamente en MongoDB.
        // usuarioId se almacena como ObjectId en este modelo.
        ObjectId idMongo = new ObjectId(usuarioId);

        Document procesoMfa = new Document()
                .append("usuarioId", idMongo)
                .append(
                        "hashTokenProceso",
                        "hu06-" + UUID.randomUUID()
                );

        mongoTemplate.getCollection(
                "autenticaciones_pendientes"
        ).insertOne(procesoMfa);

        assertEquals(
                1L,
                mongoTemplate.getCollection(
                        "autenticaciones_pendientes"
                ).countDocuments(
                        Filters.eq("usuarioId", idMongo)
                )
        );

        // Restablecer la contraseña.
        servicio.restablecerContrasena(
                token,
                CONTRASENA_NUEVA
        );

        // La sesión anterior debe desaparecer.
        assertTrue(
                sesionesRepository.findByToken(hashSesion)
                        .isEmpty()
        );

        // El proceso MFA también debe desaparecer.
        assertEquals(
                0L,
                mongoTemplate.getCollection(
                        "autenticaciones_pendientes"
                ).countDocuments(
                        Filters.eq("usuarioId", idMongo)
                )
        );
    }

    
    @Test
    void debeRechazarTokenExpirado() {

        // Forzar la expiración del enlace.
        mongoTemplate.updateFirst(
                org.springframework.data.mongodb.core.query.Query
                        .query(
                                org.springframework.data.mongodb.core
                                        .query.Criteria
                                        .where("_id")
                                        .is(recuperacionId)
                        ),
                new org.springframework.data.mongodb.core
                        .query.Update()
                        .set(
                                "fechaExpiracion",
                                Instant.now().minusSeconds(60)
                        ),
                RecuperacionContrasena.class
        );

        // El token expirado no debe permitir el cambio.
        assertThrows(
                ResponseStatusException.class,
                () -> servicio.restablecerContrasena(
                        token,
                        CONTRASENA_NUEVA
                )
        );

        // La contraseña original debe permanecer intacta.
        Usuario usuario = usuarios.findById(usuarioId)
                .orElseThrow();

        assertTrue(
                codificador.matches(
                        CONTRASENA_ANTIGUA,
                        usuario.getPasswordHash()
                )
        );

        // No debe enviarse confirmación.
        verify(correos, never())
                .enviarConfirmacionCambioContrasena(email);
    }

    @Test
    @Timeout(30)
    void noDebePermitirDosRestablecimientosSimultaneos()
            throws Exception {

        ExecutorService ejecutor =
                Executors.newFixedThreadPool(2);

        CountDownLatch preparados = new CountDownLatch(2);
        CountDownLatch inicio = new CountDownLatch(1);

        Callable<Boolean> intento = () -> {

            preparados.countDown();

            if (!inicio.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException(
                        "Tiempo de espera agotado");
            }

            try {
                servicio.restablecerContrasena(
                        token,
                        CONTRASENA_NUEVA
                );

                return true;

            } catch (ResponseStatusException excepcion) {

                assertEquals(
                        HttpStatus.BAD_REQUEST,
                        excepcion.getStatusCode()
                );

                return false;
            }catch (DataIntegrityViolationException excepcion) {

                Throwable causa = excepcion;

                while (causa != null) {
                    if (causa instanceof MongoException errorMongo
                            && errorMongo.getCode() == 112) {
                        // MongoDB ha abortado la transacción
                        // por un conflicto de escritura.
                        return false;
                    }

                    causa = causa.getCause();
                }

                throw excepcion;
            }
        };

        try {
            Future<Boolean> primero = ejecutor.submit(intento);
            Future<Boolean> segundo = ejecutor.submit(intento);

            assertTrue(
                    preparados.await(10, TimeUnit.SECONDS),
                    "No se prepararon ambas solicitudes"
            );

            // Lanzar ambas solicitudes simultáneamente.
            inicio.countDown();

            boolean resultadoPrimero =
                    primero.get(15, TimeUnit.SECONDS);

            boolean resultadoSegundo =
                    segundo.get(15, TimeUnit.SECONDS);

            // Exactamente una solicitud debe completarse.
            assertNotEquals(
                    resultadoPrimero,
                    resultadoSegundo,
                    "Solo una solicitud debe restablecer la contraseña"
            );

            Usuario actualizado =
                    usuarios.findById(usuarioId).orElseThrow();

            assertTrue(
                    codificador.matches(
                            CONTRASENA_NUEVA,
                            actualizado.getPasswordHash()
                    )
            );

            // Solo debe enviarse una confirmación.
            verify(correos, times(1))
                    .enviarConfirmacionCambioContrasena(email);

        } finally {
            inicio.countDown();
            ejecutor.shutdownNow();
        }
    }

}

