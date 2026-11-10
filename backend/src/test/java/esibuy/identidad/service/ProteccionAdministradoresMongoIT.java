
package esibuy.identidad.service;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;

import esibuy.exception.ReglaUsuarioException;
import esibuy.identidad.model.EstadoUsuario;
import esibuy.identidad.model.RolUsuario;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.UsuarioRepository;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import com.mongodb.MongoException;
import org.springframework.dao.DataIntegrityViolationException;

@SpringBootTest(properties = {
        "spring.mongodb.database=esibuy_r102_integracion"
})
@EnabledIfEnvironmentVariable(
        named = "ESIBUY_RUN_R102_IT",
        matches = "true"
)
class ProteccionAdministradoresMongoIT {

    private static final String BASE_DATOS =
            "esibuy_r102_integracion";

    @Autowired
    private AdministradorService administradorService;

    @Autowired
    private UsuarioRepository usuarios;

    @Autowired
    private MongoTemplate mongoTemplate;

    @Autowired
    private UsuarioService usuarioService;

    @BeforeEach
    void prepararControlConcurrencia() {
        assertEquals(BASE_DATOS, mongoTemplate.getDb().getName(),
                "La prueba debe usar una base de datos aislada");

        String coleccion = "controles_concurrencia";

        if (!mongoTemplate.collectionExists(coleccion)) {
            mongoTemplate.createCollection(coleccion);
        }

        Query consulta = Query.query(
                Criteria.where("_id").is("administradores_activos"));

        Update actualizacion = new Update()
                .setOnInsert("revision", 0L);

        mongoTemplate.upsert(
                consulta,
                actualizacion,
                coleccion);
    }

    @Test
    @Timeout(60)
    void dosBajasSimultaneasNoPuedenEliminarTodosLosAdministradores()
            throws Exception {

        assertEquals(BASE_DATOS, mongoTemplate.getDb().getName(),
                "La prueba debe usar una base de datos aislada");

        assertEquals(0L, usuarios.countByRolAndEstado(
                RolUsuario.ADMIN, EstadoUsuario.ACTIVO),
                "La base de pruebas debe empezar sin administradores activos");

        ExecutorService ejecutor = Executors.newFixedThreadPool(2);

        try {
            // Repetimos para aumentar la probabilidad de detectar la carrera.
            for (int intento = 0; intento < 10; intento++) {
                Usuario primero = crearAdministrador();
                Usuario segundo = crearAdministrador();

                String idPrimero = primero.getId();
                String idSegundo = segundo.getId();

                try {
                    CountDownLatch preparados = new CountDownLatch(2);
                    CountDownLatch inicio = new CountDownLatch(1);

                    Callable<Boolean> bajaPrimero = () ->
                            intentarBaja(idPrimero, idSegundo,
                                    preparados, inicio);

                    Callable<Boolean> bajaSegundo = () ->
                            intentarBaja(idSegundo, idPrimero,
                                    preparados, inicio);

                    Future<Boolean> resultadoPrimero =
                            ejecutor.submit(bajaPrimero);

                    Future<Boolean> resultadoSegundo =
                            ejecutor.submit(bajaSegundo);

                    assertTrue(preparados.await(10, TimeUnit.SECONDS));
                    inicio.countDown();

                    boolean primeraBaja =
                            resultadoPrimero.get(15, TimeUnit.SECONDS);

                    boolean segundaBaja =
                            resultadoSegundo.get(15, TimeUnit.SECONDS);

                    assertEquals(1,
                            (primeraBaja ? 1 : 0)
                                    + (segundaBaja ? 1 : 0),
                            "Solo una baja debe completarse");

                    assertEquals(1L,
                            usuarios.countByRolAndEstado(
                                    RolUsuario.ADMIN,
                                    EstadoUsuario.ACTIVO),
                            "Debe quedar un administrador activo");
                } finally {
                    usuarios.deleteById(idPrimero);
                    usuarios.deleteById(idSegundo);
                }
            }
        } finally {
            ejecutor.shutdownNow();
        }
    }

    private Usuario crearAdministrador() {
        Usuario usuario = new Usuario();
        usuario.setEmail(UUID.randomUUID() + "@example.com");
        usuario.setRol(RolUsuario.ADMIN);
        usuario.setEstado(EstadoUsuario.ACTIVO);
        return usuarios.save(usuario);
    }

    private boolean intentarBaja(
            String idObjetivo,
            String idSolicitante,
            CountDownLatch preparados,
            CountDownLatch inicio) throws InterruptedException {

        preparados.countDown();

        if (!inicio.await(10, TimeUnit.SECONDS)) {
            throw new IllegalStateException("Tiempo de espera agotado");
        }


        try {
            administradorService.darDeBaja(idObjetivo, idSolicitante);
            return true;

        } catch (ReglaUsuarioException excepcion) {
            return false;

        } catch (DataIntegrityViolationException excepcion) {
            Throwable causa = excepcion;

            while (causa != null) {
                if (causa instanceof MongoException mongo
                        && mongo.getCode() == 112
                        && mongo.hasErrorLabel("TransientTransactionError")) {
                    return false;
                }
                causa = causa.getCause();
            }

            throw excepcion;
        }

    }

        @Test
        @Timeout(60)
        void dosBloqueosSimultaneosNoPuedenBloquearTodosLosAdministradores()
                throws Exception {

        assertEquals(BASE_DATOS, mongoTemplate.getDb().getName());

        assertEquals(0L, usuarios.countByRolAndEstado(
                RolUsuario.ADMIN, EstadoUsuario.ACTIVO));

        ExecutorService ejecutor = Executors.newFixedThreadPool(2);

        try {
                for (int intento = 0; intento < 10; intento++) {
                Usuario primero = crearAdministrador();
                Usuario segundo = crearAdministrador();

                try {
                        CountDownLatch preparados = new CountDownLatch(2);
                        CountDownLatch inicio = new CountDownLatch(1);

                        Future<Boolean> bloqueoPrimero = ejecutor.submit(
                                () -> intentarBloqueo(
                                        primero.getId(),
                                        segundo.getId(),
                                        preparados,
                                        inicio));

                        Future<Boolean> bloqueoSegundo = ejecutor.submit(
                                () -> intentarBloqueo(
                                        segundo.getId(),
                                        primero.getId(),
                                        preparados,
                                        inicio));

                        assertTrue(preparados.await(10, TimeUnit.SECONDS));
                        inicio.countDown();

                        boolean resultadoPrimero =
                                bloqueoPrimero.get(15, TimeUnit.SECONDS);

                        boolean resultadoSegundo =
                                bloqueoSegundo.get(15, TimeUnit.SECONDS);

                        assertEquals(1,
                                (resultadoPrimero ? 1 : 0)
                                        + (resultadoSegundo ? 1 : 0),
                                "Solo un bloqueo debe completarse");

                        assertEquals(1L,
                                usuarios.countByRolAndEstado(
                                        RolUsuario.ADMIN,
                                        EstadoUsuario.ACTIVO),
                                "Debe quedar un administrador activo");

                } finally {
                        usuarios.deleteById(primero.getId());
                        usuarios.deleteById(segundo.getId());
                }
                }
        } finally {
                ejecutor.shutdownNow();
        }
        }

private boolean intentarBloqueo(
        String idObjetivo,
        String idSolicitante,
        CountDownLatch preparados,
        CountDownLatch inicio) throws InterruptedException {

    preparados.countDown();

    if (!inicio.await(10, TimeUnit.SECONDS)) {
        throw new IllegalStateException("Tiempo de espera agotado");
    }

    // Simulamos un administrador autenticado en cada hilo.
    var contexto = SecurityContextHolder.createEmptyContext();

    contexto.setAuthentication(
            new UsernamePasswordAuthenticationToken(
                    idSolicitante,
                    null,
                    List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));

    SecurityContextHolder.setContext(contexto);

    try {
        usuarioService.cambiarEstado(
                idObjetivo, idSolicitante, "BLOQUEADO");

        return true;

    } catch (ReglaUsuarioException excepcion) {
        return false;

    } catch (DataIntegrityViolationException excepcion) {
        Throwable causa = excepcion;

        while (causa != null) {
            if (causa instanceof MongoException mongo
                    && mongo.getCode() == 112
                    && mongo.hasErrorLabel("TransientTransactionError")) {
                return false;
            }
            causa = causa.getCause();
        }

        throw excepcion;

    } finally {
        SecurityContextHolder.clearContext();
    }
}


@Test
@Timeout(60)
void bloqueoYBajaSimultaneosNoPuedenDejarSinAdministradores()
        throws Exception {

    assertEquals(0L, usuarios.countByRolAndEstado(
            RolUsuario.ADMIN, EstadoUsuario.ACTIVO));

    ExecutorService ejecutor = Executors.newFixedThreadPool(2);

    try {
        for (int intento = 0; intento < 10; intento++) {
            Usuario primero = crearAdministrador();
            Usuario segundo = crearAdministrador();

            try {
                CountDownLatch preparados = new CountDownLatch(2);
                CountDownLatch inicio = new CountDownLatch(1);

                // El primero intenta bloquear al segundo.
                Future<Boolean> bloqueo = ejecutor.submit(
                        () -> intentarBloqueo(
                                segundo.getId(),
                                primero.getId(),
                                preparados,
                                inicio));

                // El segundo intenta eliminar al primero.
                Future<Boolean> baja = ejecutor.submit(
                        () -> intentarBaja(
                                primero.getId(),
                                segundo.getId(),
                                preparados,
                                inicio));

                assertTrue(preparados.await(10, TimeUnit.SECONDS));
                inicio.countDown();

                boolean bloqueoCorrecto =
                        bloqueo.get(15, TimeUnit.SECONDS);

                boolean bajaCorrecta =
                        baja.get(15, TimeUnit.SECONDS);

                assertEquals(1,
                        (bloqueoCorrecto ? 1 : 0)
                                + (bajaCorrecta ? 1 : 0),
                        "Solo una operación debe completarse");

                assertEquals(1L,
                        usuarios.countByRolAndEstado(
                                RolUsuario.ADMIN,
                                EstadoUsuario.ACTIVO),
                        "Debe quedar un administrador activo");

            } finally {
                usuarios.deleteById(primero.getId());
                usuarios.deleteById(segundo.getId());
            }
        }
    } finally {
        ejecutor.shutdownNow();
    }
}


}
