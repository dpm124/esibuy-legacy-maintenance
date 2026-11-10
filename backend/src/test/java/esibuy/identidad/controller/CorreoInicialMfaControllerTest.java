
package esibuy.identidad.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mail.MailSendException;
import org.springframework.web.server.ResponseStatusException;

import esibuy.identidad.dto.ConfirmacionCorreoInicialMfaDTO;
import esibuy.identidad.dto.SolicitudCorreoInicialMfaDTO;
import esibuy.identidad.service.AutenticacionPendienteService;
import esibuy.identidad.service.EnvioCodigoCorreoService;
import esibuy.security.correo.FinalidadCodigoCorreo;

/**
 * Pruebas unitarias de confirmación inicial del correo.
 *
 * No se realizan envíos SMTP ni conexiones MongoDB.
 */
@ExtendWith(MockitoExtension.class)
class CorreoInicialMfaControllerTest {

    private static final String TOKEN = "token-temporal-prueba";
    private static final String CODIGO = "123456";

    private static final FinalidadCodigoCorreo FINALIDAD =
            FinalidadCodigoCorreo.VINCULACION_TOTP;

    @Mock
    private EnvioCodigoCorreoService envios;

    @Mock
    private AutenticacionPendienteService procesos;

    private CorreoInicialMfaController controlador;

    @BeforeEach
    void preparar() {
        controlador = new CorreoInicialMfaController(
                envios, procesos);
    }

    @Test
    void debeSolicitarEnvioCorrectamente() {
        ResponseEntity<Void> respuesta = controlador.solicitar(
                new SolicitudCorreoInicialMfaDTO(TOKEN));

        assertEquals(HttpStatus.NO_CONTENT,
                respuesta.getStatusCode());

        assertNull(respuesta.getBody());

        assertTrue(respuesta.getHeaders()
                .getCacheControl().contains("no-store"));

        verify(envios).enviarCodigo(TOKEN, FINALIDAD);
    }

    @Test
    void debeRechazarTokenVacio() {
        SolicitudCorreoInicialMfaDTO solicitud =
                new SolicitudCorreoInicialMfaDTO(" ");

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controlador.solicitar(solicitud));

        assertEquals(HttpStatus.BAD_REQUEST,
                error.getStatusCode());

        verifyNoInteractions(envios, procesos);
    }

    @Test
    void debeRechazarEmisionNoPermitida() {
        doThrow(new IllegalStateException("Proceso no válido"))
                .when(envios)
                .enviarCodigo(TOKEN, FINALIDAD);

        SolicitudCorreoInicialMfaDTO solicitud =
                new SolicitudCorreoInicialMfaDTO(TOKEN);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controlador.solicitar(solicitud));

        assertEquals(HttpStatus.CONFLICT,
                error.getStatusCode());
    }

    @Test
    void debeInformarFalloSmtp() {
        doThrow(new MailSendException("Error SMTP"))
                .when(envios)
                .enviarCodigo(TOKEN, FINALIDAD);

        SolicitudCorreoInicialMfaDTO solicitud =
                new SolicitudCorreoInicialMfaDTO(TOKEN);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controlador.solicitar(solicitud));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE,
                error.getStatusCode());
    }

    @Test
    void debeConfirmarCodigoCorrecto() {
        when(procesos.validarYConsumirCodigoCorreo(
                TOKEN, FINALIDAD, CODIGO))
                .thenReturn(true);

        ResponseEntity<Void> respuesta = controlador.confirmar(
                new ConfirmacionCorreoInicialMfaDTO(
                        TOKEN, CODIGO));

        assertEquals(HttpStatus.NO_CONTENT,
                respuesta.getStatusCode());

        assertNull(respuesta.getBody());

        verify(procesos).validarYConsumirCodigoCorreo(
                TOKEN, FINALIDAD, CODIGO);
    }

    @Test
    void debeRechazarCodigoIncorrecto() {
        when(procesos.validarYConsumirCodigoCorreo(
                TOKEN, FINALIDAD, CODIGO))
                .thenReturn(false);

        ConfirmacionCorreoInicialMfaDTO solicitud =
                new ConfirmacionCorreoInicialMfaDTO(TOKEN, CODIGO);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controlador.confirmar(solicitud));

        assertEquals(HttpStatus.UNAUTHORIZED,
                error.getStatusCode());
    }

    @Test
    void debeRechazarConfirmacionSinToken() {
        ConfirmacionCorreoInicialMfaDTO solicitud =
                new ConfirmacionCorreoInicialMfaDTO("", CODIGO);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controlador.confirmar(solicitud));

        assertEquals(HttpStatus.BAD_REQUEST,
                error.getStatusCode());

        verifyNoInteractions(procesos, envios);
    }
}

