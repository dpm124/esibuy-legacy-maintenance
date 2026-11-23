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
import esibuy.identidad.dto.SesionCreada;
import esibuy.identidad.model.ConfiguracionTotp;
import esibuy.identidad.model.EstadoAutenticacion;
import esibuy.identidad.model.RolUsuario;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.ConfiguracionTotpRepository;
import esibuy.security.correo.FinalidadCodigoCorreo;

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
    private SesionService sesionService;

    @Mock
    private PoliticaTercerFactorService politica;

    @Mock
    private EnvioCodigoCorreoService envios;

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
                procesos,
                sesionService,
                politica,
                envios);
    }

    @Test
    void debeSolicitarTotpSiEstaActivadoParaAdmin() {
        prepararUsuario(RolUsuario.ADMIN);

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
    void debeSolicitarConfirmacionCorreoSinTotpParaAdmin() {
        prepararUsuario(RolUsuario.ADMIN);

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
    void debeExpedirTokenDirectoSiClienteTieneFactoresInactivos() {
        prepararUsuario(RolUsuario.CLIENTE);
        when(usuario.isSegundoFactorTotpHabilitado()).thenReturn(false);
        when(politica.requiereTercerFactor(usuario)).thenReturn(false);
        when(usuario.getNombre()).thenReturn("Cliente Prueba");
        when(usuario.getEmail()).thenReturn(CORREO);
        when(usuario.getImagen()).thenReturn("/imagen.png");

        when(sesionService.iniciarSesion(USUARIO_ID))
                .thenReturn(new SesionCreada("token-jwt-directo", Instant.now().plusSeconds(3600)));

        ProcesoAutenticacionCreado resultado =
                servicio.iniciarAutenticacion(CORREO, CONTRASENA, IP_PRUEBA);

        assertNotNull(resultado.tokenAcceso());
        assertEquals("token-jwt-directo", resultado.tokenAcceso());
        assertEquals(RolUsuario.CLIENTE.name(), resultado.rol());
        assertEquals(CORREO, resultado.email());
        assertNull(resultado.tokenProceso());

        verifyNoInteractions(procesos, configuracionesTotp);
        verify(sesionService).iniciarSesion(USUARIO_ID);
    }

    @Test
    void debeSolicitarSegundoFactorSiClienteTiene2FaActivo() {
        prepararUsuario(RolUsuario.CLIENTE);
        when(usuario.isSegundoFactorTotpHabilitado()).thenReturn(true);
        when(politica.requiereTercerFactor(usuario)).thenReturn(false);

        when(configuracionesTotp.findByUsuarioId(USUARIO_ID))
                .thenReturn(Optional.of(configuracionTotp));
        when(configuracionTotp.estaActiva()).thenReturn(true);

        EstadoAutenticacion estado = EstadoAutenticacion.SEGUNDO_FACTOR_PENDIENTE;
        when(procesos.iniciarProceso(USUARIO_ID, estado))
                .thenReturn(crearRespuesta(estado));

        ProcesoAutenticacionCreado resultado =
                servicio.iniciarAutenticacion(CORREO, CONTRASENA, IP_PRUEBA);

        assertEquals(estado, resultado.estado());
        assertNotNull(resultado.tokenProceso());
        assertNull(resultado.tokenAcceso());
        verify(procesos).iniciarProceso(USUARIO_ID, estado);
    }

    @Test
    void debeSolicitarTercerFactorSiClienteTiene2FaInactivoY3FaActivo() {
        prepararUsuario(RolUsuario.CLIENTE);
        when(usuario.isSegundoFactorTotpHabilitado()).thenReturn(false);
        when(politica.requiereTercerFactor(usuario)).thenReturn(true);

        EstadoAutenticacion estado = EstadoAutenticacion.TERCER_FACTOR_PENDIENTE;
        ProcesoAutenticacionCreado respuestaProceso = crearRespuesta(estado);
        when(procesos.iniciarProceso(USUARIO_ID, estado))
                .thenReturn(respuestaProceso);

        ProcesoAutenticacionCreado resultado =
                servicio.iniciarAutenticacion(CORREO, CONTRASENA, IP_PRUEBA);

        assertEquals(estado, resultado.estado());
        verify(procesos).iniciarProceso(USUARIO_ID, estado);
        verify(envios).enviarCodigo(respuestaProceso.tokenProceso(), FinalidadCodigoCorreo.TERCER_FACTOR);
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

        verifyNoInteractions(configuracionesTotp, procesos, sesionService);
    }

    private void prepararUsuario(RolUsuario rol) {
        when(loginService.validarCredenciales(
                CORREO, CONTRASENA, IP_PRUEBA))
                .thenReturn(usuario);

        when(usuario.getId()).thenReturn(USUARIO_ID);
        when(usuario.getRol()).thenReturn(rol);
    }

    private ProcesoAutenticacionCreado crearRespuesta(
            EstadoAutenticacion estado) {

        return new ProcesoAutenticacionCreado(
                "token-temporal-prueba",
                estado,
                Instant.now().plusSeconds(600));
    }
}
