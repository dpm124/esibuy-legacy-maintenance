package esibuy.identidad.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.Instant;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import esibuy.identidad.dto.ProcesoAutenticacionCreado;
import esibuy.identidad.model.ConfiguracionTotp;
import esibuy.identidad.model.EstadoAutenticacion;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.ConfiguracionTotpRepository;

@ExtendWith(MockitoExtension.class)
class InicioAutenticacionMfaServiceTest {

    private static final String CORREO = "usuario@ejemplo.test";
    private static final String CONTRASENA = "Contrasena123!";
    private static final String USUARIO_ID = "usuario-prueba";
    private static final String IP_PRUEBA = "127.0.0.1";

    @Mock
    private LoginService loginService;

    @Mock
    private ConfiguracionTotpRepository configuracionesTotp;

    @Mock
    private AutenticacionPendienteService procesos;

    @Mock
    private Usuario usuario;

    @Mock
    private ConfiguracionTotp configuracionTotp;

    private InicioAutenticacionMfaService servicio;

    @BeforeEach
    void preparar() {
        servicio = new InicioAutenticacionMfaService(
                loginService,
                configuracionesTotp,
                procesos);
    }

    @Test
    void debeSolicitarTotpSiEstaActivado() {
        prepararUsuario();

        when(configuracionesTotp.findByUsuarioId(USUARIO_ID))
                .thenReturn(Optional.of(configuracionTotp));

        when(configuracionTotp.estaActiva()).thenReturn(true);

        EstadoAutenticacion estado =
                EstadoAutenticacion.SEGUNDO_FACTOR_PENDIENTE;

        when(procesos.iniciarProceso(USUARIO_ID, estado))
                .thenReturn(crearRespuesta(estado));

        ProcesoAutenticacionCreado resultado =
                servicio.iniciarAutenticacion(CORREO, CONTRASENA, IP_PRUEBA);

        assertEquals(estado, resultado.estado());

        verify(procesos).iniciarProceso(USUARIO_ID, estado);
    }

    @Test
    void debeSolicitarConfirmacionCorreoSinTotp() {
        prepararUsuario();

        when(configuracionesTotp.findByUsuarioId(USUARIO_ID))
                .thenReturn(Optional.empty());

        EstadoAutenticacion estado = EstadoAutenticacion
                .CONFIRMACION_CORREO_CONFIGURACION_PENDIENTE;

        when(procesos.iniciarProceso(USUARIO_ID, estado))
                .thenReturn(crearRespuesta(estado));

        ProcesoAutenticacionCreado resultado =
                servicio.iniciarAutenticacion(CORREO, CONTRASENA, IP_PRUEBA);

        assertEquals(estado, resultado.estado());

        verify(procesos).iniciarProceso(USUARIO_ID, estado);
    }

    @Test
    void debeRechazarCredencialesIncorrectas() {
        when(loginService.validarCredenciales(
                CORREO, CONTRASENA, IP_PRUEBA))
                .thenThrow(new IllegalArgumentException(
                        "Credenciales inválidas"));

        assertThrows(
                IllegalArgumentException.class,
                () -> servicio.iniciarAutenticacion(
                        CORREO, CONTRASENA, IP_PRUEBA));

        verifyNoInteractions(configuracionesTotp, procesos);
    }

    private void prepararUsuario() {
        when(loginService.validarCredenciales(
                CORREO, CONTRASENA, IP_PRUEBA))
                .thenReturn(usuario);

        when(usuario.getId()).thenReturn(USUARIO_ID);
    }

    private ProcesoAutenticacionCreado crearRespuesta(
            EstadoAutenticacion estado) {

        return new ProcesoAutenticacionCreado(
                "token-temporal-prueba",
                estado,
                Instant.now().plusSeconds(600));
    }
}