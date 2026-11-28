package esibuy.identidad.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import com.mongodb.client.result.UpdateResult;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.UpdateDefinition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import esibuy.identidad.model.AutenticacionPendiente;
import esibuy.identidad.model.ContadorIntentosAutenticacion;
import esibuy.identidad.model.EstadoAutenticacion;
import esibuy.identidad.model.RegistroBloqueo;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.AutenticacionPendienteRepository;
import esibuy.identidad.repository.RegistroBloqueoRepository;
import esibuy.identidad.repository.UsuarioRepository;
import esibuy.identidad.service.ControlIntentosAutenticacionService.Factor;
import esibuy.security.correo.CodigoCorreoService;
import esibuy.security.correo.FinalidadCodigoCorreo;

@ExtendWith(MockitoExtension.class)
class BloqueoProgresivoIntentosTest {

    @Mock
    private MongoTemplate mongoTemplate;

    @Mock
    private RegistroBloqueoRepository registroBloqueoRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private PasswordEncoder codificadorContrasena;

    @Mock
    private CodigoCorreoService codigoCorreoService;

    @Mock
    private AutenticacionPendienteRepository pendienteRepository;

    private ControlIntentosAutenticacionService controlIntentos;

    private Map<String, ContadorIntentosAutenticacion> baseDatosEnMemoria;

    @BeforeEach
    void setUp() {
        baseDatosEnMemoria = new HashMap<>();

        lenient().when(mongoTemplate.findById(anyString(), eq(ContadorIntentosAutenticacion.class)))
                .thenAnswer(invocacion -> {
                    String clave = invocacion.getArgument(0);
                    return baseDatosEnMemoria.get(clave);
                });

        lenient().doAnswer(invocacion -> {
            ContadorIntentosAutenticacion contador = invocacion.getArgument(0);
            baseDatosEnMemoria.put(contador.getId(), contador);
            return contador;
        }).when(mongoTemplate).insert(any(ContadorIntentosAutenticacion.class));

        lenient().doAnswer(invocacion -> {
            ContadorIntentosAutenticacion contador = invocacion.getArgument(0);
            baseDatosEnMemoria.put(contador.getId(), contador);
            return contador;
        }).when(mongoTemplate).save(any(ContadorIntentosAutenticacion.class));

        lenient().doAnswer(invocacion -> {
            Query query = invocacion.getArgument(0);
            baseDatosEnMemoria.clear();
            return null;
        }).when(mongoTemplate).remove(any(Query.class), eq(ContadorIntentosAutenticacion.class));

        controlIntentos = new ControlIntentosAutenticacionService(mongoTemplate, registroBloqueoRepository);
    }

    @Test
    @DisplayName("Criterio 1: Tras 5 intentos fallidos en 10 minutos, la cuenta queda bloqueada durante 30 segundos")
    void debeBloquearTreintaSegundosTrasCincoFallosEnDiezMinutos() {
        String correo = "usuario@ejemplo.com";

        for (int i = 1; i <= 5; i++) {
            assertTrue(controlIntentos.permitirIntento(Factor.CONTRASENA, correo),
                    "El intento " + i + " debe ser permitido");
        }

        // El sexto intento debe ser bloqueado por superar los 5 fallos
        assertFalse(controlIntentos.permitirIntento(Factor.CONTRASENA, correo),
                "El sexto intento debe ser rechazado por bloqueo");

        assertEquals(1, controlIntentos.obtenerNivelBloqueo(Factor.CONTRASENA, correo));
        long segundos = controlIntentos.obtenerSegundosRestantesBloqueo(Factor.CONTRASENA, correo);
        assertTrue(segundos > 0 && segundos <= 30, "El tiempo de bloqueo inicial debe ser de 30 segundos");

        // Verifica que se registró el evento de bloqueo para revisión administrativa
        ArgumentCaptor<RegistroBloqueo> captor = ArgumentCaptor.forClass(RegistroBloqueo.class);
        verify(registroBloqueoRepository, atLeastOnce()).save(captor.capture());
        RegistroBloqueo evento = captor.getValue();
        assertEquals("CONTRASENA", evento.getFactor());
        assertEquals(1, evento.getNivelBloqueo());
        assertEquals(30L, evento.getDuracionSegundos());
        assertFalse(evento.getIdentificadorAnonimizado().contains(correo),
                "No debe incluir datos personales en claro");
    }

    @Test
    @DisplayName("Criterio 2: Los bloqueos progresan a 2, 4 y 5 minutos si los intentos fallidos continúan")
    void debeProgresarBloqueosADosCuatroYCincoMinutos() {
        String correo = "progresion@ejemplo.com";

        // 1. Cinco intentos iniciales permitidos
        for (int i = 0; i < 5; i++) {
            assertTrue(controlIntentos.permitirIntento(Factor.CONTRASENA, correo));
        }

        // 2. Sexto intento bloquea a Nivel 1 (30s)
        assertFalse(controlIntentos.permitirIntento(Factor.CONTRASENA, correo));
        assertEquals(1, controlIntentos.obtenerNivelBloqueo(Factor.CONTRASENA, correo));

        // 3. Simulamos expiración de los 30s: el usuario tiene derecho a 1 intento para ingresar contraseña
        ContadorIntentosAutenticacion contador = baseDatosEnMemoria.values().iterator().next();
        contador.setBloqueadoHasta(Instant.now().minusSeconds(1));
        assertTrue(controlIntentos.permitirIntento(Factor.CONTRASENA, correo),
                "Tras expirar el bloqueo debe permitir el intento de credenciales");

        // 4. Si el intento falló y llega el siguiente intento, progresa a Nivel 2 (2 minutos = 120s)
        assertFalse(controlIntentos.permitirIntento(Factor.CONTRASENA, correo));
        assertEquals(2, controlIntentos.obtenerNivelBloqueo(Factor.CONTRASENA, correo));
        assertEquals(120L, ControlIntentosAutenticacionService.obtenerDuracionBloqueoPorNivel(2));

        // 5. Simulamos expiración de 2 minutos: intento concedido
        contador.setBloqueadoHasta(Instant.now().minusSeconds(1));
        assertTrue(controlIntentos.permitirIntento(Factor.CONTRASENA, correo));

        // 6. Si vuelve a fallar, progresa a Nivel 3 (4 minutos = 240s)
        assertFalse(controlIntentos.permitirIntento(Factor.CONTRASENA, correo));
        assertEquals(3, controlIntentos.obtenerNivelBloqueo(Factor.CONTRASENA, correo));
        assertEquals(240L, ControlIntentosAutenticacionService.obtenerDuracionBloqueoPorNivel(3));

        // 7. Simulamos expiración de 4 minutos: intento concedido
        contador.setBloqueadoHasta(Instant.now().minusSeconds(1));
        assertTrue(controlIntentos.permitirIntento(Factor.CONTRASENA, correo));

        // 8. Si vuelve a fallar, progresa a Nivel 4 (5 minutos = 300s)
        assertFalse(controlIntentos.permitirIntento(Factor.CONTRASENA, correo));
        assertEquals(4, controlIntentos.obtenerNivelBloqueo(Factor.CONTRASENA, correo));
        assertEquals(300L, ControlIntentosAutenticacionService.obtenerDuracionBloqueoPorNivel(4));
    }

    @Test
    @DisplayName("Criterio 7: Un acceso correcto reinicia el contador de fallos de la cuenta")
    void debeReiniciarContadorTrasAccesoCorrecto() {
        String correo = "reset@ejemplo.com";

        for (int i = 0; i < 5; i++) {
            assertTrue(controlIntentos.permitirIntento(Factor.CONTRASENA, correo));
        }
        assertFalse(controlIntentos.permitirIntento(Factor.CONTRASENA, correo));

        // Reinicio tras acceso correcto
        controlIntentos.reiniciarIntentos(Factor.CONTRASENA, correo);

        // Debe permitir nuevamente desde el primer intento
        assertTrue(controlIntentos.permitirIntento(Factor.CONTRASENA, correo));
        assertEquals(0, controlIntentos.obtenerNivelBloqueo(Factor.CONTRASENA, correo));
    }

    @Test
    @DisplayName("Criterio 4 y TASK 395: Límite por IP para ataques contra múltiples cuentas (máx 20 intentos)")
    void debeLimitarIntentosPorIp() {
        String ip = "192.168.1.100";

        for (int i = 1; i <= 20; i++) {
            assertTrue(controlIntentos.permitirIntento(Factor.CONTRASENA_IP, ip),
                    "Intento " + i + " de la IP debe ser permitido");
        }

        // Intento 21 desde la misma IP debe ser bloqueado
        assertFalse(controlIntentos.permitirIntento(Factor.CONTRASENA_IP, ip),
                "El intento 21 desde la misma IP debe ser bloqueado");

        ArgumentCaptor<RegistroBloqueo> captor = ArgumentCaptor.forClass(RegistroBloqueo.class);
        verify(registroBloqueoRepository, atLeastOnce()).save(captor.capture());
        assertEquals("BLOQUEO_IP", captor.getValue().getTipoBloqueo());
    }

    @Test
    @DisplayName("TASK 396: Aplicar control y respuesta 429 con Retry-After en LoginService")
    void debeDevolver429ConRetryAfterEnLogin() {
        String correo = "bloqueado@ejemplo.com";
        String ip = "10.0.0.1";

        ControlIntentosAutenticacionService mockControl = mock(ControlIntentosAutenticacionService.class);
        when(mockControl.permitirIntento(Factor.CONTRASENA, correo)).thenReturn(false);
        when(mockControl.obtenerSegundosRestantesBloqueo(Factor.CONTRASENA, correo)).thenReturn(30L);
        when(mockControl.permitirIntento(Factor.CONTRASENA_IP, ip)).thenReturn(true);

        LoginService loginService = new LoginService(usuarioRepository, codificadorContrasena, mockControl);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> loginService.validarCredenciales(correo, "Password123!", ip));

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, ex.getStatusCode());
        assertEquals("30", ex.getHeaders().getFirst(HttpHeaders.RETRY_AFTER));
        assertTrue(ex.getReason().contains("30 segundos"),
                "Debe informar del tiempo restante: " + ex.getReason());
        verifyNoInteractions(usuarioRepository, codificadorContrasena);
    }

    @Test
    @DisplayName("TASK 396: Aplicar control y respuesta 429 con Retry-After en TOTP")
    void debeDevolver429ConRetryAfterEnTotp() {
        String usuarioId = "usr-123";
        String tokenProceso = "tok-mfa";

        AutenticacionPendienteService procesos = mock(AutenticacionPendienteService.class);
        AutenticacionPendiente pendiente = mock(AutenticacionPendiente.class);
        when(pendiente.getEstado()).thenReturn(EstadoAutenticacion.SEGUNDO_FACTOR_PENDIENTE);
        when(pendiente.getUsuarioId()).thenReturn(usuarioId);
        when(procesos.buscarProcesoVigente(tokenProceso)).thenReturn(Optional.of(pendiente));

        ControlIntentosAutenticacionService mockControl = mock(ControlIntentosAutenticacionService.class);
        when(mockControl.permitirIntento(Factor.TOTP, usuarioId)).thenReturn(false);
        when(mockControl.obtenerSegundosRestantesBloqueo(Factor.TOTP, usuarioId)).thenReturn(120L);

        VerificacionTotpService totpService = new VerificacionTotpService(
                procesos, null, null, null, mongoTemplate, mockControl, codificadorContrasena);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> totpService.verificarSegundoFactor(tokenProceso, "123456"));

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, ex.getStatusCode());
        assertEquals("120", ex.getHeaders().getFirst(HttpHeaders.RETRY_AFTER));
        assertTrue(ex.getReason().contains("120 segundos"));
    }

    @Test
    @DisplayName("TASK 396: Aplicar control y respuesta 429 con Retry-After en Código por Correo")
    void debeDevolver429ConRetryAfterEnCodigoCorreo() {
        String usuarioId = "usr-456";
        String tokenProceso = "tok-correo";

        AutenticacionPendiente proceso = mock(AutenticacionPendiente.class);
        when(proceso.getEstado()).thenReturn(EstadoAutenticacion.CONFIRMACION_CORREO_CONFIGURACION_PENDIENTE);
        when(proceso.getUsuarioId()).thenReturn(usuarioId);
        when(proceso.estaVigente(any())).thenReturn(true);
        when(pendienteRepository.findByHashTokenProceso(anyString())).thenReturn(Optional.of(proceso));

        ControlIntentosAutenticacionService mockControl = mock(ControlIntentosAutenticacionService.class);
        when(mockControl.permitirIntento(Factor.CODIGO_CORREO, usuarioId)).thenReturn(false);
        when(mockControl.obtenerSegundosRestantesBloqueo(Factor.CODIGO_CORREO, usuarioId)).thenReturn(240L);

        AutenticacionPendienteService pendienteService = new AutenticacionPendienteService(
                mongoTemplate, codigoCorreoService, pendienteRepository, mockControl);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> pendienteService.validarYConsumirCodigoCorreo(
                        tokenProceso, FinalidadCodigoCorreo.VINCULACION_TOTP, "654321"));

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, ex.getStatusCode());
        assertEquals("240", ex.getHeaders().getFirst(HttpHeaders.RETRY_AFTER));
        assertTrue(ex.getReason().contains("240 segundos"));
    }

    @Test
    @DisplayName("TASK 397: Cada bloqueo queda registrado sin contraseñas, códigos ni datos personales en claro")
    void debeRegistrarEventoBloqueoSinDatosSensibles() {
        String correoSensible = "victima_ataque@dominio-privado.com";

        for (int i = 0; i < 5; i++) {
            assertTrue(controlIntentos.permitirIntento(Factor.CONTRASENA, correoSensible));
        }
        assertFalse(controlIntentos.permitirIntento(Factor.CONTRASENA, correoSensible));

        ArgumentCaptor<RegistroBloqueo> captor = ArgumentCaptor.forClass(RegistroBloqueo.class);
        verify(registroBloqueoRepository, atLeastOnce()).save(captor.capture());

        RegistroBloqueo registro = captor.getValue();
        assertNotNull(registro);
        assertNotNull(registro.getIdentificadorAnonimizado());
        assertFalse(registro.getIdentificadorAnonimizado().contains(correoSensible),
                "El correo no debe aparecer en claro en el identificador");
        assertFalse(registro.getIdentificadorAnonimizado().contains("@"),
                "No debe incluir arroba ni formato de email");
        assertEquals(30L, registro.getDuracionSegundos());
        assertEquals(1, registro.getNivelBloqueo());
        assertEquals("BLOQUEO_CUENTA", registro.getTipoBloqueo());
    }

    @Test
    @DisplayName("Hallazgo 2: Reiniciar ventana y penalización tras inactividad superior a 10 minutos")
    void debeReiniciarNivelYPenalizacionTrasInactividadSuperiorADiezMinutos() {
        String correo = "inactividad@ejemplo.com";

        for (int i = 0; i < 5; i++) {
            assertTrue(controlIntentos.permitirIntento(Factor.CONTRASENA, correo));
        }
        assertFalse(controlIntentos.permitirIntento(Factor.CONTRASENA, correo));
        assertEquals(1, controlIntentos.obtenerNivelBloqueo(Factor.CONTRASENA, correo));

        // Simulamos que el usuario estuvo inactivo más de 10 minutos (ej. 15 minutos)
        ContadorIntentosAutenticacion contador = baseDatosEnMemoria.values().iterator().next();
        contador.setUltimoIntento(Instant.now().minusSeconds(900));
        // Con ese tiempo de inactividad el bloqueo de 30 segundos ya habria vencido
        contador.setBloqueadoHasta(Instant.now().minusSeconds(870));

        // Al intentar tras 15 minutos, debe iniciar una ventana limpia desde cero (Nivel 0)
        assertTrue(controlIntentos.permitirIntento(Factor.CONTRASENA, correo));
        assertEquals(0, controlIntentos.obtenerNivelBloqueo(Factor.CONTRASENA, correo));
    }

    @Test
    @DisplayName("Hallazgo 1: iniciarTercerFactor no debe consumir un intento de la cuenta")
    void iniciarTercerFactorNoDebeConsumirIntentosSiNoEstaBloqueado() {
        String tokenProceso = "token-tercer-factor";
        String usuarioId = "usr-tercer-factor";

        AutenticacionPendiente proceso = mock(AutenticacionPendiente.class);
        when(proceso.getEstado()).thenReturn(EstadoAutenticacion.SEGUNDO_FACTOR_VERIFICADO);
        when(proceso.getUsuarioId()).thenReturn(usuarioId);
        when(proceso.estaVigente(any())).thenReturn(true);
        when(pendienteRepository.findByHashTokenProceso(anyString())).thenReturn(Optional.of(proceso));

        ControlIntentosAutenticacionService mockControl = mock(ControlIntentosAutenticacionService.class);
        when(mockControl.estaBloqueado(Factor.CODIGO_CORREO, usuarioId)).thenReturn(false);

        AutenticacionPendienteService servicio = new AutenticacionPendienteService(
                mongoTemplate, codigoCorreoService, pendienteRepository, mockControl);

        // La transicion en MongoDB modifica un documento (updateFirst devuelve un resultado)
        when(mongoTemplate.updateFirst(any(Query.class), any(UpdateDefinition.class), eq(AutenticacionPendiente.class)))
                .thenReturn(UpdateResult.acknowledged(1L, 1L, null));

        servicio.iniciarTercerFactor(tokenProceso);

        // Verifica que permitirIntento NO se llamó en iniciarTercerFactor
        verify(mockControl, never()).permitirIntento(eq(Factor.CODIGO_CORREO), anyString());
    }

    @Test
    @DisplayName("Observación 1: Comprobar IP primero y no consumir intento de cuenta si la IP está bloqueada")
    void debeComprobarIpPrimeroYNoSumarIntentoACuentaSiIpBloqueada() {
        String correo = "inocente@ejemplo.com";
        String ipBloqueada = "192.168.1.50";

        ControlIntentosAutenticacionService mockControl = mock(ControlIntentosAutenticacionService.class);
        when(mockControl.permitirIntento(Factor.CONTRASENA_IP, ipBloqueada)).thenReturn(false);
        when(mockControl.obtenerSegundosRestantesBloqueo(Factor.CONTRASENA_IP, ipBloqueada)).thenReturn(300L);

        LoginService loginService = new LoginService(usuarioRepository, codificadorContrasena, mockControl);

        assertThrows(ResponseStatusException.class,
                () -> loginService.validarCredenciales(correo, "Password123!", ipBloqueada));

        // Debe comprobar la IP pero NUNCA comprobar ni consumir intentos de la cuenta inocente
        verify(mockControl).permitirIntento(Factor.CONTRASENA_IP, ipBloqueada);
        verify(mockControl, never()).permitirIntento(eq(Factor.CONTRASENA), anyString());
    }
}
