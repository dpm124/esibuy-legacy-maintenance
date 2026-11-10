
package esibuy.identidad.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.List;

import org.bson.Document;
import org.bson.conversions.Bson;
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
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import esibuy.identidad.dto.LoginRespuestaDTO;
import esibuy.identidad.dto.ProcesoAutenticacionCreado;
import esibuy.identidad.model.AutenticacionPendiente;
import esibuy.identidad.model.EstadoAutenticacion;
import esibuy.identidad.model.EstadoUsuario;
import esibuy.identidad.model.RolUsuario;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.AutenticacionPendienteRepository;
import esibuy.identidad.repository.UsuarioRepository;

/**
 * Comprueba la finalización MFA con MongoDB real.
 *
 * Utiliza una base de integración independiente.
 */
@SpringBootTest(properties = {
        "spring.mongodb.database=esibuy_mfa_integracion"
})
@EnabledIfEnvironmentVariable(
        named = "ESIBUY_RUN_MONGO_IT",
        matches = "true"
)
class FinalizacionMfaIntegracionTest {

    private static final String BASE_PRUEBA =
            "esibuy_mfa_integracion";

    private static final String COLECCION_SESIONES =
            "sesiones";

    @Autowired
    private MongoTemplate mongoTemplate;

    @Autowired
    private FinalizacionMfaService finalizacion;

    @Autowired
    private AutenticacionPendienteService procesos;

    @Autowired
    private AutenticacionPendienteRepository repositorioProcesos;

    @Autowired
    private UsuarioRepository usuarios;

    @MockitoSpyBean
    private SesionService sesiones;

    private String usuarioId;
    private String procesoId;
    private String tokenProceso;

    @BeforeEach
    void preparar() {
        assertEquals(BASE_PRUEBA,
                mongoTemplate.getDb().getName());

        // Las colecciones deben existir antes de
        // iniciar transacciones multidocumento.
        if (!mongoTemplate.collectionExists(COLECCION_SESIONES)) {
            mongoTemplate.createCollection(COLECCION_SESIONES);
        }

        usuarioId = new ObjectId().toHexString();

        Usuario usuario = new Usuario();
        usuario.setId(usuarioId);
        usuario.setEmail(
                "mfa-finalizacion-" + usuarioId + "@example.test");
        usuario.setNombre("Prueba");
        usuario.setRol(RolUsuario.CLIENTE);
        usuario.setEstado(EstadoUsuario.ACTIVO);
        usuario.setTercerFactorCorreoHabilitado(false);

        usuarios.save(usuario);

        ProcesoAutenticacionCreado creado =
                procesos.iniciarProceso(
                        usuarioId,
                        EstadoAutenticacion.SEGUNDO_FACTOR_PENDIENTE);

        tokenProceso = creado.tokenProceso();

        procesoId = procesos.buscarProcesoVigente(tokenProceso)
                .orElseThrow()
                .getId();

        // Simulamos únicamente que el segundo factor
        // ya ha sido verificado. Esa comprobación
        // cuenta con sus propias pruebas de integración.
        Query consulta = Query.query(
                Criteria.where("id").is(procesoId)
                        .and("estado")
                        .is(EstadoAutenticacion
                                .SEGUNDO_FACTOR_PENDIENTE));

        Update actualizacion = new Update()
                .set("estado",
                        EstadoAutenticacion
                                .SEGUNDO_FACTOR_VERIFICADO);

        assertEquals(1,
                mongoTemplate.updateFirst(
                        consulta,
                        actualizacion,
                        AutenticacionPendiente.class)
                        .getModifiedCount());
    }

    @Test
    void debeCrearUnaSolaSesionPorProceso() {
        assertEquals(0, contarSesiones());

        LoginRespuestaDTO respuesta =
                finalizacion.finalizar(tokenProceso);

        assertNotNull(respuesta.tokenAcceso());
        assertEquals("CLIENTE", respuesta.rol());

        assertEquals(1, contarSesiones());

        assertEquals(
                EstadoAutenticacion.CONSUMIDA,
                consultarProceso().getEstado());

        // Reutilizar el token MFA no debe crear
        // una segunda sesión.
        assertThrows(IllegalStateException.class,
                () -> finalizacion.finalizar(tokenProceso));

        assertEquals(1, contarSesiones());
    }

    @Test
    void debeRevertirProcesoYSesionAnteFallo() {

        // Ejecutamos la creación real de la sesión,
        // pero provocamos una excepción inmediatamente
        // después de que SesionService termine.
        doAnswer(invocacion -> {
            invocacion.callRealMethod();

            throw new IllegalStateException(
                    "Fallo simulado tras crear la sesión");

        }).when(sesiones).iniciarSesion(usuarioId);

        assertThrows(IllegalStateException.class,
                () -> finalizacion.finalizar(tokenProceso));

        // El proceso no debe quedar consumido.
        assertEquals(
                EstadoAutenticacion.SEGUNDO_FACTOR_VERIFICADO,
                consultarProceso().getEstado());

        // La sesión insertada debe haber sido revertida.
        assertEquals(0, contarSesiones());
    }

    @Test
    void administradorNoPuedeFinalizarSinTercerFactor() {
        Usuario usuario = usuarios.findById(usuarioId)
                .orElseThrow();

        usuario.setRol(RolUsuario.ADMIN);
        usuarios.save(usuario);

        assertThrows(IllegalStateException.class,
                () -> finalizacion.finalizar(tokenProceso));

        assertEquals(
                EstadoAutenticacion.SEGUNDO_FACTOR_VERIFICADO,
                consultarProceso().getEstado());

        assertEquals(0, contarSesiones());
    }

    private AutenticacionPendiente consultarProceso() {
        return repositorioProcesos.findById(procesoId)
                .orElseThrow();
    }

    private long contarSesiones() {
        return mongoTemplate.getCollection(COLECCION_SESIONES)
                .countDocuments(filtroSesionesUsuario());
    }

    /**
     * Admite ambos formatos de usuarioId durante
     * la comprobación de documentos MongoDB.
     */
    private Bson filtroSesionesUsuario() {
        return new Document("$or", List.of(
                new Document("usuarioId", usuarioId),
                new Document("usuarioId",
                        new ObjectId(usuarioId))));
    }

    @AfterEach
    void limpiar() {
        if (!BASE_PRUEBA.equals(
                mongoTemplate.getDb().getName())) {
            return;
        }

        if (usuarioId != null) {
            mongoTemplate.getCollection(COLECCION_SESIONES)
                    .deleteMany(filtroSesionesUsuario());
        }

        if (procesoId != null) {
            repositorioProcesos.deleteById(procesoId);
        }

        if (usuarioId != null) {
            usuarios.deleteById(usuarioId);
        }
    }
}
