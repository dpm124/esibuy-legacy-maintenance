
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
import org.springframework.web.server.ResponseStatusException;

import esibuy.identidad.dto.VerificacionSegundoFactorMfaDTO;
import esibuy.identidad.service.VerificacionTotpService;

/**
 * Pruebas unitarias del endpoint de verificación TOTP.
 *
 * No ejecutan operaciones criptográficas ni acceden
 * a MongoDB.
 */
@ExtendWith(MockitoExtension.class)
class VerificacionTotpControllerTest {

    private static final String TOKEN = "token-temporal-prueba";
    private static final String CODIGO = "123456";
    private static final String CODIGO_INVALIDO = "ABCDEF";

    @Mock
    private VerificacionTotpService verificacionTotp;

    private VerificacionTotpController controlador;

    @BeforeEach
    void preparar() {
        controlador = new VerificacionTotpController(
                verificacionTotp);
    }

    @Test
    void debeVerificarSegundoFactorCorrectamente() {
        when(verificacionTotp.verificarSegundoFactor(
                TOKEN, CODIGO))
                .thenReturn(true);

        ResponseEntity<Void> respuesta = controlador.verificar(
                new VerificacionSegundoFactorMfaDTO(
                        TOKEN, CODIGO));

        assertEquals(
                HttpStatus.NO_CONTENT,
                respuesta.getStatusCode());

        assertNull(respuesta.getBody());

        assertTrue(respuesta.getHeaders()
                .getCacheControl().contains("no-store"));

        verify(verificacionTotp).verificarSegundoFactor(
                TOKEN, CODIGO);
    }

    @Test
    void debeRechazarCodigoIncorrecto() {
        when(verificacionTotp.verificarSegundoFactor(
                TOKEN, CODIGO))
                .thenReturn(false);

        VerificacionSegundoFactorMfaDTO solicitud =
                new VerificacionSegundoFactorMfaDTO(TOKEN, CODIGO);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controlador.verificar(solicitud));

        assertEquals(
                HttpStatus.UNAUTHORIZED,
                error.getStatusCode());
    }

    @Test
    void debeDelegarCodigoConFormatoInvalido() {
        VerificacionSegundoFactorMfaDTO solicitud =
                new VerificacionSegundoFactorMfaDTO(TOKEN, CODIGO_INVALIDO);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controlador.verificar(solicitud));

        assertEquals(
                HttpStatus.UNAUTHORIZED,
                error.getStatusCode());

        // El servicio debe recibir el código para poder
        // contabilizar el intento fallido.
        verify(verificacionTotp).verificarSegundoFactor(
                TOKEN, CODIGO_INVALIDO);
    }

    @Test
    void debeDelegarCodigoNulo() {
        VerificacionSegundoFactorMfaDTO solicitud =
                new VerificacionSegundoFactorMfaDTO(TOKEN, null);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controlador.verificar(solicitud));

        assertEquals(
                HttpStatus.UNAUTHORIZED,
                error.getStatusCode());

        verify(verificacionTotp).verificarSegundoFactor(
                TOKEN, null);
    }

    @Test
    void debeRechazarTokenVacio() {
        VerificacionSegundoFactorMfaDTO solicitud =
                new VerificacionSegundoFactorMfaDTO(" ", CODIGO);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controlador.verificar(solicitud));

        assertEquals(
                HttpStatus.BAD_REQUEST,
                error.getStatusCode());

        verifyNoInteractions(verificacionTotp);
    }

    @Test
    void debeRechazarSolicitudNula() {
        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controlador.verificar(null));

        assertEquals(
                HttpStatus.BAD_REQUEST,
                error.getStatusCode());

        verifyNoInteractions(verificacionTotp);
    }
}

