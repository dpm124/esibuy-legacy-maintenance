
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

import esibuy.identidad.dto.ContinuacionMfaSolicitudDTO;
import esibuy.identidad.service.EnvioCodigoCorreoService;
import esibuy.security.correo.FinalidadCodigoCorreo;

/**
 * Pruebas unitarias del reintento de envío
 * del OTP del tercer factor.
 */
@ExtendWith(MockitoExtension.class)
class ReintentoCorreoTercerFactorControllerTest {

    private static final String TOKEN = "token-temporal-prueba";

    @Mock
    private EnvioCodigoCorreoService envios;

    private ReintentoCorreoTercerFactorController controlador;

    @BeforeEach
    void preparar() {
        controlador = new ReintentoCorreoTercerFactorController(
                envios);
    }

    @Test
    void debeReintentarEnvioCorrectamente() {
        ContinuacionMfaSolicitudDTO solicitud =
                new ContinuacionMfaSolicitudDTO(TOKEN);

        ResponseEntity<Void> respuesta =
                controlador.reintentarEnvio(solicitud);

        assertEquals(
                HttpStatus.NO_CONTENT,
                respuesta.getStatusCode());

        assertTrue(respuesta.getHeaders()
                .getCacheControl().contains("no-store"));

        verify(envios).enviarCodigo(
                TOKEN,
                FinalidadCodigoCorreo.TERCER_FACTOR);
    }

    @Test
    void debeRechazarTokenVacio() {
        ContinuacionMfaSolicitudDTO solicitud =
                new ContinuacionMfaSolicitudDTO(" ");

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controlador.reintentarEnvio(solicitud));

        assertEquals(
                HttpStatus.BAD_REQUEST,
                error.getStatusCode());

        verifyNoInteractions(envios);
    }

    @Test
    void debeRechazarSolicitudNula() {
        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controlador.reintentarEnvio(null));

        assertEquals(
                HttpStatus.BAD_REQUEST,
                error.getStatusCode());

        verifyNoInteractions(envios);
    }

    @Test
    void debeRechazarProcesoNoDisponible() {
        doThrow(new IllegalStateException(
                "Proceso no disponible"))
                .when(envios).enviarCodigo(
                        TOKEN,
                        FinalidadCodigoCorreo.TERCER_FACTOR);

        ContinuacionMfaSolicitudDTO solicitud =
                new ContinuacionMfaSolicitudDTO(TOKEN);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controlador.reintentarEnvio(solicitud));

        assertEquals(
                HttpStatus.CONFLICT,
                error.getStatusCode());
    }

    @Test
    void debeInformarFalloDeCorreo() {
        doThrow(new MailSendException("Fallo SMTP"))
                .when(envios).enviarCodigo(
                        TOKEN,
                        FinalidadCodigoCorreo.TERCER_FACTOR);

        ContinuacionMfaSolicitudDTO solicitud =
                new ContinuacionMfaSolicitudDTO(TOKEN);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controlador.reintentarEnvio(solicitud));

        assertEquals(
                HttpStatus.SERVICE_UNAVAILABLE,
                error.getStatusCode());
    }
}
