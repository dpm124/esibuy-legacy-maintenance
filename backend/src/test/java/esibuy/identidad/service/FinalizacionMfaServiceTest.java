
package esibuy.identidad.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.Instant;
import java.util.Optional;

import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import com.mongodb.client.result.UpdateResult;

import esibuy.identidad.dto.LoginRespuestaDTO;
import esibuy.identidad.dto.SesionCreada;
import esibuy.identidad.model.AutenticacionPendiente;
import esibuy.identidad.model.EstadoAutenticacion;
import esibuy.identidad.model.EstadoUsuario;
import esibuy.identidad.model.RolUsuario;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.UsuarioRepository;

/**
 * Pruebas de finalización del proceso MFA.
 *
 * No utilizan MongoDB real ni crean sesiones persistentes.
 */
@ExtendWith(MockitoExtension.class)
class FinalizacionMfaServiceTest {

    private static final String TOKEN = "token-temporal";
    private static final String HASH = "a".repeat(64);
    private static final String USUARIO_ID = "usuario-prueba";
    private static final String EMAIL = "usuario@ejemplo.test";

    @Mock
    private AutenticacionPendienteService procesos;

    @Mock
    private UsuarioRepository usuarios;

    @Mock
    private SesionService sesiones;

    @Mock
    private MongoTemplate mongoTemplate;

    private FinalizacionMfaService servicio;

    @BeforeEach
    void preparar() {
        servicio = new FinalizacionMfaService(
                procesos,
                usuarios,
                new PoliticaTercerFactorService(),
                sesiones,
                mongoTemplate);
    }

    @Test
    void debeCrearSesionTrasSegundoFactorDeCliente() {
        prepararProceso(
                EstadoAutenticacion.SEGUNDO_FACTOR_VERIFICADO,
                crearUsuario(RolUsuario.CLIENTE, false));

        prepararConsumoCorrecto();
        prepararSesionCorrecta();

        LoginRespuestaDTO respuesta = servicio.finalizar(TOKEN);

        assertEquals("token-sesion", respuesta.tokenAcceso());
        assertEquals("CLIENTE", respuesta.rol());
        assertEquals(EMAIL, respuesta.email());
        assertEquals("Usuario", respuesta.nombre());

        verificarConsumo();
        verify(sesiones).iniciarSesion(USUARIO_ID);
    }

    @Test
    void debeCrearSesionDeAdministradorConTercerFactor() {
        prepararProceso(
                EstadoAutenticacion.TERCER_FACTOR_VERIFICADO,
                crearUsuario(RolUsuario.ADMIN, false));

        prepararConsumoCorrecto();
        prepararSesionCorrecta();

        LoginRespuestaDTO respuesta = servicio.finalizar(TOKEN);

        assertEquals("ADMIN", respuesta.rol());
        assertEquals("token-sesion", respuesta.tokenAcceso());

        verificarConsumo();
        verify(sesiones).iniciarSesion(USUARIO_ID);
    }

    @Test
    void debeRechazarAdministradorSinTercerFactor() {
        prepararProceso(
                EstadoAutenticacion.SEGUNDO_FACTOR_VERIFICADO,
                crearUsuario(RolUsuario.ADMIN, false));

        assertThrows(IllegalStateException.class,
                () -> servicio.finalizar(TOKEN));

        verifyNoInteractions(mongoTemplate, sesiones);
    }

    @Test
    void debeRechazarVendedorSinTercerFactor() {
        prepararProceso(
                EstadoAutenticacion.SEGUNDO_FACTOR_VERIFICADO,
                crearUsuario(RolUsuario.VENDEDOR, false));

        assertThrows(IllegalStateException.class,
                () -> servicio.finalizar(TOKEN));

        verifyNoInteractions(mongoTemplate, sesiones);
    }

    @Test
    void debeCrearSesionDeVendedorConTercerFactor() {
        prepararProceso(
                EstadoAutenticacion.TERCER_FACTOR_VERIFICADO,
                crearUsuario(RolUsuario.VENDEDOR, false));

        prepararConsumoCorrecto();
        prepararSesionCorrecta();

        LoginRespuestaDTO respuesta = servicio.finalizar(TOKEN);

        assertEquals("VENDEDOR", respuesta.rol());
        assertEquals("token-sesion", respuesta.tokenAcceso());

        verificarConsumo();
        verify(sesiones).iniciarSesion(USUARIO_ID);
    }

    @Test
    void debeRechazarClienteQueRequiereTercerFactor() {
        prepararProceso(
                EstadoAutenticacion.SEGUNDO_FACTOR_VERIFICADO,
                crearUsuario(RolUsuario.CLIENTE, true));

        assertThrows(IllegalStateException.class,
                () -> servicio.finalizar(TOKEN));

        verifyNoInteractions(mongoTemplate, sesiones);
    }

    @Test
    void debeRechazarProcesoSinSegundoFactor() {
        when(procesos.buscarProcesoVigente(TOKEN))
                .thenReturn(Optional.of(
                        crearProceso(
                                EstadoAutenticacion
                                        .SEGUNDO_FACTOR_PENDIENTE)));

        assertThrows(IllegalStateException.class,
                () -> servicio.finalizar(TOKEN));

        verifyNoInteractions(usuarios, mongoTemplate, sesiones);
    }

    @Test
    void debeRechazarUsuarioInactivo() {
        Usuario usuario = crearUsuario(RolUsuario.CLIENTE, false);
        usuario.setEstado(EstadoUsuario.INACTIVO);

        prepararProceso(
                EstadoAutenticacion.SEGUNDO_FACTOR_VERIFICADO,
                usuario);

        assertThrows(IllegalArgumentException.class,
                () -> servicio.finalizar(TOKEN));

        verifyNoInteractions(mongoTemplate, sesiones);
    }

    @Test
    void debeRechazarProcesoYaConsumido() {
        prepararProceso(
                EstadoAutenticacion.SEGUNDO_FACTOR_VERIFICADO,
                crearUsuario(RolUsuario.CLIENTE, false));

        // Ningún documento cumple las condiciones de consumo.
        when(mongoTemplate.updateFirst(
                any(Query.class),
                any(Update.class),
                eq(AutenticacionPendiente.class)))
                .thenReturn(UpdateResult.acknowledged(0, 0L, null));

        assertThrows(IllegalStateException.class,
                () -> servicio.finalizar(TOKEN));

        verifyNoInteractions(sesiones);
    }

    @Test
    void debePropagarFalloAlCrearSesion() {
        prepararProceso(
                EstadoAutenticacion.SEGUNDO_FACTOR_VERIFICADO,
                crearUsuario(RolUsuario.CLIENTE, false));

        prepararConsumoCorrecto();

        when(sesiones.iniciarSesion(USUARIO_ID))
                .thenThrow(new IllegalStateException(
                        "No se pudo crear la sesión"));

        assertThrows(IllegalStateException.class,
                () -> servicio.finalizar(TOKEN));

        verificarConsumo();
    }

    private void prepararProceso(
            EstadoAutenticacion estado,
            Usuario usuario) {

        when(procesos.buscarProcesoVigente(TOKEN))
                .thenReturn(Optional.of(crearProceso(estado)));

        when(usuarios.findById(USUARIO_ID))
                .thenReturn(Optional.of(usuario));
    }

    private AutenticacionPendiente crearProceso(
            EstadoAutenticacion estado) {

        Instant ahora = Instant.now();

        return new AutenticacionPendiente(
                USUARIO_ID,
                HASH,
                estado,
                ahora,
                ahora.plusSeconds(600));
    }

    private Usuario crearUsuario(
            RolUsuario rol,
            boolean tercerFactorHabilitado) {

        Usuario usuario = new Usuario();

        usuario.setId(USUARIO_ID);
        usuario.setEmail(EMAIL);
        usuario.setNombre("Usuario");
        usuario.setRol(rol);
        usuario.setEstado(EstadoUsuario.ACTIVO);
        usuario.setTercerFactorCorreoHabilitado(
                tercerFactorHabilitado);

        return usuario;
    }

    private void prepararConsumoCorrecto() {
        when(mongoTemplate.updateFirst(
                any(Query.class),
                any(Update.class),
                eq(AutenticacionPendiente.class)))
                .thenReturn(UpdateResult.acknowledged(1, 1L, null));
    }

    private void prepararSesionCorrecta() {
        when(sesiones.iniciarSesion(USUARIO_ID))
                .thenReturn(new SesionCreada(
                        "token-sesion",
                        Instant.now().plusSeconds(7200)));
    }

    private void verificarConsumo() {
        ArgumentCaptor<Update> captor =
                ArgumentCaptor.forClass(Update.class);

        verify(mongoTemplate).updateFirst(
                any(Query.class),
                captor.capture(),
                eq(AutenticacionPendiente.class));

        Document cambios = captor.getValue().getUpdateObject();

        assertEquals(
                EstadoAutenticacion.CONSUMIDA,
                cambios.get("$set", Document.class).get("estado"));
    }
}
