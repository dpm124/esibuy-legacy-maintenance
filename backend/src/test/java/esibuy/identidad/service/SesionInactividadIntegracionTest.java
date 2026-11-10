
package esibuy.identidad.service;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.bson.types.ObjectId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import esibuy.identidad.model.EstadoUsuario;
import esibuy.identidad.model.RolUsuario;
import esibuy.identidad.model.Sesion;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.SesionRepository;
import esibuy.identidad.repository.UsuarioRepository;

@SpringBootTest(properties = {
        "spring.mongodb.database=esibuy_mfa_integracion"
})
@EnabledIfEnvironmentVariable(
        named = "ESIBUY_RUN_MONGO_IT",
        matches = "true"
)
class SesionInactividadIntegracionTest {

    @Autowired
    private SesionService sesiones;

    @Autowired
    private SesionRepository sesionRepository;

    @Autowired
    private UsuarioRepository usuarios;

    @Autowired
    private MongoTemplate mongoTemplate;

    private String usuarioId;
    private String token;

    @BeforeEach
    void preparar() {
        usuarioId = new ObjectId().toHexString();

        Usuario usuario = new Usuario(
                usuarioId,
                "Usuario",
                "Prueba",
                "sesion-" + UUID.randomUUID() + "@ejemplo.test",
                RolUsuario.CLIENTE,
                EstadoUsuario.ACTIVO,
                Instant.now());

        usuarios.save(usuario);
        token = sesiones.iniciarSesion(usuarioId).token();
    }

    @AfterEach
    void limpiar() {
        if (usuarioId != null) {
            sesionRepository.deleteByUsuarioId(usuarioId);
            usuarios.deleteById(usuarioId);
        }
    }

    @Test
    void actividadRecienteRenuevaSesion() {
        retrocederActividad(Duration.ofMinutes(10));

        assertTrue(sesiones.buscarSesionVigente(token).isPresent());

        Sesion actualizada = obtenerSesion();

        assertNotNull(actualizada);
        assertTrue(actualizada.getFechaUltimaActividad()
                .isAfter(Instant.now().minusSeconds(60)));
    }

    @Test
    void clienteCaducaTrasVeinteMinutosDeInactividad() {
        retrocederActividad(Duration.ofMinutes(21));

        Instant actividadAnterior =
                obtenerSesion().getFechaUltimaActividad();

        assertTrue(sesiones.buscarSesionVigente(token).isEmpty());

        // Un segundo intento tampoco puede reactivarla.
        assertTrue(sesiones.buscarSesionVigente(token).isEmpty());

        assertEquals(
                actividadAnterior,
                obtenerSesion().getFechaUltimaActividad());
    }

    @Test
    void administradorCaducaTrasQuinceMinutos() {
        Usuario usuario = usuarios.findById(usuarioId)
                .orElseThrow();

        usuario.setRol(RolUsuario.ADMIN);
        usuarios.save(usuario);

        retrocederActividad(Duration.ofMinutes(16));

        assertTrue(sesiones.buscarSesionVigente(token).isEmpty());
    }

    @Test
    void peticionesConcurrentesNoReactivanSesionCaducada()
            throws Exception {

        retrocederActividad(Duration.ofMinutes(21));

        Instant actividadAnterior =
                obtenerSesion().getFechaUltimaActividad();

        ExecutorService ejecutor =
                Executors.newFixedThreadPool(2);

        CountDownLatch salida = new CountDownLatch(1);

        try {
            Callable<Boolean> comprobar = () -> {
                salida.await();
                return sesiones.buscarSesionVigente(token)
                        .isPresent();
            };

            Future<Boolean> primera = ejecutor.submit(comprobar);
            Future<Boolean> segunda = ejecutor.submit(comprobar);

            salida.countDown();

            assertFalse(primera.get(15, TimeUnit.SECONDS));
            assertFalse(segunda.get(15, TimeUnit.SECONDS));

            assertEquals(
                    actividadAnterior,
                    obtenerSesion().getFechaUltimaActividad());
        } finally {
            ejecutor.shutdownNow();
        }
    }

    private void retrocederActividad(Duration tiempo) {
        Query consulta = Query.query(
                Criteria.where("usuarioId").is(usuarioId));

        Update actualizacion = new Update()
                .set("fechaUltimaActividad",
                        Instant.now().minus(tiempo));

        mongoTemplate.updateFirst(
                consulta, actualizacion, Sesion.class);
    }

    private Sesion obtenerSesion() {
        return mongoTemplate.findOne(
                Query.query(
                        Criteria.where("usuarioId").is(usuarioId)),
                Sesion.class);
    }
}
