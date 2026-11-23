
package esibuy.identidad.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.OptionalLong;
import java.util.UUID;

import org.bson.Document;
import org.bson.types.ObjectId;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import esibuy.identidad.model.AutenticacionPendiente;
import esibuy.identidad.model.EstadoAutenticacion;
import esibuy.identidad.model.EstadoUsuario;
import esibuy.identidad.model.RolUsuario;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.AutenticacionPendienteRepository;
import esibuy.identidad.repository.UsuarioRepository;
import esibuy.security.mfa.CifradoTotpService;
import esibuy.security.mfa.TotpService;

/**
 * Verifica la atomicidad real de la vinculación TOTP.
 *
 * Utiliza MongoDB y una base de datos independiente.
 * No debe ejecutarse contra datos de producción.
 */
@SpringBootTest(properties = {
        "spring.mongodb.database=esibuy_mfa_integracion"
})
@EnabledIfEnvironmentVariable(
        named = "ESIBUY_RUN_MONGO_IT",
        matches = "true"
)
class VinculacionTotpTransaccionIntegracionTest {

    private static final String BASE_PRUEBA =
            "esibuy_mfa_integracion";

    private static final String CODIGO = "123456";

    @Autowired
    private MongoTemplate mongoTemplate;

    @Autowired
    private UsuarioRepository usuarios;

    @Autowired
    private AutenticacionPendienteRepository repositorioProcesos;

    @Autowired
    private VinculacionTotpService vinculacion;

    @MockitoSpyBean
    private AutenticacionPendienteService procesos;

    @MockitoBean
    private TotpService totp;

    @MockitoBean
    private CifradoTotpService cifrado;

    private String usuarioId;
    private String tokenProceso;
    private String hashProceso;

    @BeforeEach
    void preparar() throws Exception {
        assertEquals(BASE_PRUEBA,
                mongoTemplate.getDb().getName());

        usuarioId = new ObjectId().toHexString();
        tokenProceso = UUID.randomUUID().toString();

        byte[] hash = MessageDigest.getInstance("SHA-256")
                .digest(tokenProceso.getBytes(StandardCharsets.UTF_8));

        hashProceso = HexFormat.of().formatHex(hash);

        Usuario usuario = new Usuario();
        usuario.setId(usuarioId);
        usuario.setEmail("mfa-" + usuarioId + "@example.test");
        usuario.setEstado(EstadoUsuario.ACTIVO);
        usuario.setRol(RolUsuario.CLIENTE);
        usuarios.save(usuario);

        Instant ahora = Instant.now();

        repositorioProcesos.save(new AutenticacionPendiente(
                usuarioId,
                hashProceso,
                EstadoAutenticacion.CONFIGURACION_TOTP_PENDIENTE,
                ahora,
                ahora.plusSeconds(600)
        ));

        // Preparar una configuración real en MongoDB,
        // sin depender de constructores del modelo.
        mongoTemplate.getCollection("configuraciones_totp")
                .insertOne(new Document()
                        .append("usuarioId", new ObjectId(usuarioId))
                        .append("hashTokenProcesoConfiguracion",
                                hashProceso)
                        .append("secretoCifrado", "cifrado-prueba")
                        .append("vectorInicializacion", "vector-prueba")
                        .append("fechaCreacion",
                                java.util.Date.from(ahora))
                        .append("fechaExpiracionConfiguracion",
                                java.util.Date.from(
                                        ahora.plusSeconds(600))));

        when(cifrado.descifrar(
                eq(usuarioId),
                eq("cifrado-prueba"),
                eq("vector-prueba")))
                .thenReturn("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ");

        when(totp.buscarPeriodoValido(
                anyString(), eq(CODIGO), any(Instant.class)))
                .thenReturn(OptionalLong.of(100L));
    }

    @Test
    void debeConfirmarAmbosDocumentos() {
        List<String> codigos = vinculacion.confirmarVinculacion(
                tokenProceso, CODIGO);
        assertNotNull(codigos);
        assertEquals(8, codigos.size());

        assertEquals(
                EstadoAutenticacion.SEGUNDO_FACTOR_VERIFICADO,
                consultarProceso().getEstado());

        assertNotNull(
                consultarConfiguracion().get("fechaActivacion"));
        assertNotNull(
                consultarConfiguracion().get("codigosRespaldo"));
    }

    @Test
    void debeRevertirActivacionSiFallaFinalizacion() {
        // La reserva y la activación se ejecutarán
        // realmente. Solo simulamos el fallo final.
        doReturn(false).when(procesos)
                .finalizarActivacionTotp(
                        tokenProceso, usuarioId);

        assertThrows(IllegalStateException.class,
                () -> vinculacion.confirmarVinculacion(
                        tokenProceso, CODIGO));

        // El proceso debe recuperar su estado original.
        assertEquals(
                EstadoAutenticacion.CONFIGURACION_TOTP_PENDIENTE,
                consultarProceso().getEstado());

        // La configuración tampoco debe quedar activada.
        assertNull(
                consultarConfiguracion().get("fechaActivacion"));
    }

    private AutenticacionPendiente consultarProceso() {
        return repositorioProcesos
                .findByHashTokenProceso(hashProceso)
                .orElseThrow();
    }

    private Document consultarConfiguracion() {
        Document configuracion = mongoTemplate
                .getCollection("configuraciones_totp")
                .find(new Document(
                        "usuarioId", new ObjectId(usuarioId)))
                .first();

        return java.util.Objects.requireNonNull(configuracion);
    }

    @AfterEach
    void limpiar() {
        if (usuarioId == null) {
            return;
        }

        // Eliminar únicamente los documentos de esta prueba.
        mongoTemplate.getCollection("configuraciones_totp")
                .deleteMany(new Document(
                        "usuarioId", new ObjectId(usuarioId)));

        mongoTemplate.getCollection("autenticaciones_pendientes")
                .deleteMany(new Document(
                        "hashTokenProceso", hashProceso));

        usuarios.deleteById(usuarioId);
    }
}
