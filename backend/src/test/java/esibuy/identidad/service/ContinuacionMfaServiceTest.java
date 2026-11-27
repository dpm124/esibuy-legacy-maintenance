
package esibuy.identidad.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;

import esibuy.identidad.dto.ResultadoContinuacionMfa;
import esibuy.identidad.model.AutenticacionPendiente;
import esibuy.identidad.model.EstadoAutenticacion;
import esibuy.identidad.model.EstadoUsuario;
import esibuy.identidad.model.RolUsuario;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.UsuarioRepository;
import esibuy.security.correo.FinalidadCodigoCorreo;

/**
 * Pruebas de coordinación entre el segundo
 * y el tercer factor MFA.
 */
@ExtendWith(MockitoExtension.class)
class ContinuacionMfaServiceTest {

    private static final String TOKEN = "token-prueba";
    private static final String USUARIO_ID = "usuario-prueba";

    @Mock
    private AutenticacionPendienteService procesos;

    @Mock
    private UsuarioRepository usuarios;

    @Mock
    private EnvioCodigoCorreoService envios;

    @Mock
    private AutenticacionPendiente proceso;

    private ContinuacionMfaService servicio;

    @BeforeEach
    void preparar() {
        servicio = new ContinuacionMfaService(
                procesos,
                usuarios,
                new PoliticaTercerFactorService(),
                envios);
    }

    @Test
    void administradorDebeCompletarTercerFactor() {
        prepararProcesoVerificado(
                crearUsuario(RolUsuario.ADMIN, false));

        when(procesos.iniciarTercerFactor(TOKEN))
                .thenReturn(true);

        assertEquals(
                ResultadoContinuacionMfa.TERCER_FACTOR_REQUERIDO,
                servicio.continuar(TOKEN));

        verify(envios).enviarCodigo(
                TOKEN, FinalidadCodigoCorreo.TERCER_FACTOR);
    }

    @Test
    void clienteConTercerFactorHabilitadoDebeVerificarCorreo() {
        prepararProcesoVerificado(
                crearUsuario(RolUsuario.CLIENTE, true));

        when(procesos.iniciarTercerFactor(TOKEN))
                .thenReturn(true);

        assertEquals(
                ResultadoContinuacionMfa.TERCER_FACTOR_REQUERIDO,
                servicio.continuar(TOKEN));

        verify(envios).enviarCodigo(
                TOKEN, FinalidadCodigoCorreo.TERCER_FACTOR);
    }

    @Test
    void clienteSinTercerFactorPuedeContinuar() {
        prepararProcesoVerificado(
                crearUsuario(RolUsuario.CLIENTE, false));

        assertEquals(
                ResultadoContinuacionMfa.LISTO_PARA_FINALIZAR,
                servicio.continuar(TOKEN));

        verify(procesos, never()).iniciarTercerFactor(TOKEN);
        verifyNoInteractions(envios);
    }

    @Test
    void vendedorDebeCompletarTercerFactor() {
        prepararProcesoVerificado(
                crearUsuario(RolUsuario.VENDEDOR, false));

        when(procesos.iniciarTercerFactor(TOKEN))
                .thenReturn(true);

        assertEquals(
                ResultadoContinuacionMfa.TERCER_FACTOR_REQUERIDO,
                servicio.continuar(TOKEN));

        verify(envios).enviarCodigo(
                TOKEN, FinalidadCodigoCorreo.TERCER_FACTOR);
    }

    @Test
    void debeRechazarSegundoFactorNoVerificado() {
        when(procesos.buscarProcesoVigente(TOKEN))
                .thenReturn(Optional.of(proceso));

        when(proceso.getEstado())
                .thenReturn(EstadoAutenticacion.SEGUNDO_FACTOR_PENDIENTE);

        assertThrows(IllegalStateException.class,
                () -> servicio.continuar(TOKEN));

        verifyNoInteractions(usuarios, envios);
    }

    @Test
    void debeRechazarFalloEnTransicion() {
        prepararProcesoVerificado(
                crearUsuario(RolUsuario.ADMIN, false));

        // La transición atómica no ha tenido éxito.
        assertThrows(IllegalStateException.class,
                () -> servicio.continuar(TOKEN));

        verifyNoInteractions(envios);
    }

    @Test
    void debePropagarErrorDeEnvio() {
        prepararProcesoVerificado(
                crearUsuario(RolUsuario.ADMIN, false));

        when(procesos.iniciarTercerFactor(TOKEN))
                .thenReturn(true);

        doThrow(new MailSendException("Error SMTP"))
                .when(envios)
                .enviarCodigo(
                        TOKEN,
                        FinalidadCodigoCorreo.TERCER_FACTOR);

        assertThrows(MailSendException.class,
                () -> servicio.continuar(TOKEN));
    }

    @Test
    void debeRechazarUsuarioInactivo() {
        Usuario usuario = crearUsuario(RolUsuario.CLIENTE, false);
        usuario.setEstado(EstadoUsuario.INACTIVO);

        prepararProcesoVerificado(usuario);

        assertThrows(IllegalArgumentException.class,
                () -> servicio.continuar(TOKEN));

        verifyNoInteractions(envios);
    }

    private void prepararProcesoVerificado(Usuario usuario) {
        when(procesos.buscarProcesoVigente(TOKEN))
                .thenReturn(Optional.of(proceso));

        when(proceso.getEstado())
                .thenReturn(EstadoAutenticacion.SEGUNDO_FACTOR_VERIFICADO);

        when(proceso.getUsuarioId())
                .thenReturn(USUARIO_ID);

        when(usuarios.findById(USUARIO_ID))
                .thenReturn(Optional.of(usuario));
    }

    private Usuario crearUsuario(
            RolUsuario rol,
            boolean tercerFactorHabilitado) {

        Usuario usuario = new Usuario();

        usuario.setRol(rol);
        usuario.setEstado(EstadoUsuario.ACTIVO);
        usuario.setTercerFactorCorreoHabilitado(
                tercerFactorHabilitado);

        return usuario;
    }
}
