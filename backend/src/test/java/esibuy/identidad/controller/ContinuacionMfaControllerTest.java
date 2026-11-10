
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

import esibuy.identidad.dto.ContinuacionMfaRespuestaDTO;
import esibuy.identidad.dto.ContinuacionMfaSolicitudDTO;
import esibuy.identidad.dto.ResultadoContinuacionMfa;
import esibuy.identidad.service.ContinuacionMfaService;

/**
 * Pruebas unitarias del endpoint de continuación MFA.
 *
 * No realizan envíos SMTP ni acceden a MongoDB.
 */
@ExtendWith(MockitoExtension.class)
class ContinuacionMfaControllerTest {

    private static final String TOKEN = "token-temporal-prueba";

    @Mock
    private ContinuacionMfaService continuacion;

    private ContinuacionMfaController controlador;

    @BeforeEach
    void preparar() {
        controlador = new ContinuacionMfaController(
                continuacion);
    }

    @Test
    void debeSolicitarTercerFactorCuandoEsObligatorio() {
        when(continuacion.continuar(TOKEN))
                .thenReturn(
                        ResultadoContinuacionMfa.TERCER_FACTOR_REQUERIDO);

        ResponseEntity<ContinuacionMfaRespuestaDTO> respuesta =
                controlador.continuar(
                        new ContinuacionMfaSolicitudDTO(TOKEN));

        assertEquals(HttpStatus.OK, respuesta.getStatusCode());

        assertNotNull(respuesta.getBody());

        assertEquals(
                ResultadoContinuacionMfa.TERCER_FACTOR_REQUERIDO,
                respuesta.getBody().resultado());

        assertTrue(respuesta.getHeaders()
                .getCacheControl().contains("no-store"));

        verify(continuacion).continuar(TOKEN);
    }

    @Test
    void debePermitirFinalizarSiNoRequiereTercerFactor() {
        when(continuacion.continuar(TOKEN))
                .thenReturn(
                        ResultadoContinuacionMfa.LISTO_PARA_FINALIZAR);

        ResponseEntity<ContinuacionMfaRespuestaDTO> respuesta =
                controlador.continuar(
                        new ContinuacionMfaSolicitudDTO(TOKEN));

        assertEquals(HttpStatus.OK, respuesta.getStatusCode());

        assertNotNull(respuesta.getBody());

        assertEquals(
                ResultadoContinuacionMfa.LISTO_PARA_FINALIZAR,
                respuesta.getBody().resultado());
    }

    @Test
    void debeRechazarTokenVacio() {
        ContinuacionMfaSolicitudDTO solicitud =
                new ContinuacionMfaSolicitudDTO(" ");

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controlador.continuar(solicitud));

        assertEquals(HttpStatus.BAD_REQUEST,
                error.getStatusCode());

        verifyNoInteractions(continuacion);
    }

    @Test
    void debeRechazarSolicitudNula() {
        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controlador.continuar(null));

        assertEquals(HttpStatus.BAD_REQUEST,
                error.getStatusCode());

        verifyNoInteractions(continuacion);
    }

    @Test
    void debeRechazarProcesoEnEstadoIncorrecto() {
        when(continuacion.continuar(TOKEN))
                .thenThrow(new IllegalStateException(
                        "Segundo factor no verificado"));

        ContinuacionMfaSolicitudDTO solicitud =
                new ContinuacionMfaSolicitudDTO(TOKEN);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controlador.continuar(solicitud));

        assertEquals(HttpStatus.CONFLICT,
                error.getStatusCode());
    }

    @Test
    void debeInformarFalloDeCorreo() {
        when(continuacion.continuar(TOKEN))
                .thenThrow(new MailSendException(
                        "Servidor SMTP no disponible"));

        ContinuacionMfaSolicitudDTO solicitud =
                new ContinuacionMfaSolicitudDTO(TOKEN);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controlador.continuar(solicitud));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE,
                error.getStatusCode());
    }
}

