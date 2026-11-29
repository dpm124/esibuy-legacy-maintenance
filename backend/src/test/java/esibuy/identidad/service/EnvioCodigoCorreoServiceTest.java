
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

import esibuy.identidad.dto.TipoLimiteEnvioCodigo;
import esibuy.identidad.model.AutenticacionPendiente;
import esibuy.identidad.model.EstadoAutenticacion;
import esibuy.identidad.model.EstadoUsuario;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.UsuarioRepository;
import esibuy.security.correo.CorreoService;
import esibuy.security.correo.FinalidadCodigoCorreo;

/**
 * Pruebas de coordinación del envío de códigos OTP.
 *
 * No envían mensajes SMTP reales.
 */
@ExtendWith(MockitoExtension.class)
class EnvioCodigoCorreoServiceTest {

    private static final String TOKEN = "token-prueba";
    private static final String USUARIO_ID = "usuario-prueba";
    private static final String EMAIL = "usuario@ejemplo.test";
    private static final String CODIGO = "123456";

    private static final FinalidadCodigoCorreo FINALIDAD =
            FinalidadCodigoCorreo.TERCER_FACTOR;

    @Mock
    private AutenticacionPendienteService procesos;

    @Mock
    private UsuarioRepository usuarios;

    @Mock
    private CorreoService correos;

    @Mock
    private LimiteEnvioCodigoCorreoService limiteEnvios;

    @Mock
    private AutenticacionPendiente proceso;

    @Mock
    private Usuario usuario;

    private EnvioCodigoCorreoService servicio;

    @BeforeEach
    void preparar() {
        servicio = new EnvioCodigoCorreoService(
                procesos, usuarios, correos, limiteEnvios);
    }

    @Test
    void debeEnviarCodigoAlCorreoRegistrado() {
        prepararProcesoYUsuario();
        when(usuario.getId()).thenReturn(USUARIO_ID);

        when(procesos.prepararCodigoCorreo(TOKEN, FINALIDAD))
                .thenReturn(Optional.of(CODIGO));

        servicio.enviarCodigo(TOKEN, FINALIDAD);

        verify(correos).enviarCodigoAutenticacion(
                EMAIL, CODIGO);
        verify(limiteEnvios).reservarEnvio(USUARIO_ID);
        
        verify(procesos, never()).anularCodigoCorreoNoEnviado(
            TOKEN, FINALIDAD, CODIGO);
    }

    @Test
    void debeRechazarProcesoInexistente() {
        when(procesos.buscarProcesoVigente(TOKEN))
                .thenReturn(Optional.empty());

        assertThrows(IllegalStateException.class,
                () -> servicio.enviarCodigo(TOKEN, FINALIDAD));

        verifyNoInteractions(usuarios, correos);
    }

    @Test
    void debeRechazarUsuarioInactivo() {
        prepararProceso();

        when(usuarios.findById(USUARIO_ID))
                .thenReturn(Optional.of(usuario));

        when(usuario.getEstado())
                .thenReturn(EstadoUsuario.INACTIVO);

        assertThrows(IllegalStateException.class,
                () -> servicio.enviarCodigo(TOKEN, FINALIDAD));

        verify(procesos, never())
                .prepararCodigoCorreo(TOKEN, FINALIDAD);

        verifyNoInteractions(correos);
    }

    @Test
    void debeRechazarUsuarioSinCorreo() {
        prepararProceso();

        when(usuarios.findById(USUARIO_ID))
                .thenReturn(Optional.of(usuario));

        when(usuario.getEstado())
                .thenReturn(EstadoUsuario.ACTIVO);

        when(usuario.getEmail()).thenReturn("");

        assertThrows(IllegalStateException.class,
                () -> servicio.enviarCodigo(TOKEN, FINALIDAD));

        verifyNoInteractions(correos);
    }

    @Test
    void debeRechazarSegundaEmision() {
        prepararProcesoYUsuario();

        when(procesos.prepararCodigoCorreo(TOKEN, FINALIDAD))
                .thenReturn(Optional.empty());

        assertThrows(IllegalStateException.class,
                () -> servicio.enviarCodigo(TOKEN, FINALIDAD));

        verifyNoInteractions(correos);
    }

    @Test
    void debeContarTambienCadaReenvioPermitido() {
        prepararProcesoYUsuario();

        when(procesos.prepararCodigoCorreo(TOKEN, FINALIDAD))
                .thenReturn(Optional.of(CODIGO), Optional.of("654321"));

        servicio.enviarCodigo(TOKEN, FINALIDAD);
        servicio.enviarCodigo(TOKEN, FINALIDAD);

        verify(limiteEnvios, times(2)).reservarEnvio(USUARIO_ID);
        verify(correos).enviarCodigoAutenticacion(EMAIL, CODIGO);
        verify(correos).enviarCodigoAutenticacion(EMAIL, "654321");
    }

    @Test
    void debePropagarErrorSmtp() {
        prepararProcesoYUsuario();

        when(procesos.prepararCodigoCorreo(TOKEN, FINALIDAD))
                .thenReturn(Optional.of(CODIGO));

        doThrow(new MailSendException("Fallo SMTP"))
                .when(correos)
                .enviarCodigoAutenticacion(EMAIL, CODIGO);

        assertThrows(MailSendException.class,
                () -> servicio.enviarCodigo(TOKEN, FINALIDAD));

        verify(procesos).anularCodigoCorreoNoEnviado(
        TOKEN, FINALIDAD, CODIGO);
    }

    @Test
    void debeAnularCodigoCuandoSeAlcanzaElLimiteDeEnvios() {
        prepararProcesoYUsuario();

        doThrow(new LimiteEnvioCodigoCorreoException(
                java.time.Instant.parse("2026-11-28T16:00:00Z"),
                TipoLimiteEnvioCodigo.POR_HORA))
                .when(limiteEnvios).reservarEnvio(USUARIO_ID);

        assertThrows(LimiteEnvioCodigoCorreoException.class,
                () -> servicio.enviarCodigo(TOKEN, FINALIDAD));

        verify(procesos, never()).prepararCodigoCorreo(TOKEN, FINALIDAD);
        verifyNoInteractions(correos);
    }

    private void prepararProceso() {
        when(procesos.buscarProcesoVigente(TOKEN))
                .thenReturn(Optional.of(proceso));

        when(proceso.getUsuarioId())
                .thenReturn(USUARIO_ID);
    }

    private void prepararProcesoYUsuario() {
        prepararProceso();

        when(usuarios.findById(USUARIO_ID))
                .thenReturn(Optional.of(usuario));

        when(usuario.getEstado())
                .thenReturn(EstadoUsuario.ACTIVO);

        when(usuario.getEmail())
                .thenReturn(EMAIL);

        when(usuario.getId())
                .thenReturn(USUARIO_ID);

        when(proceso.getEstado())
                .thenReturn(EstadoAutenticacion.TERCER_FACTOR_PENDIENTE);
    }
}
