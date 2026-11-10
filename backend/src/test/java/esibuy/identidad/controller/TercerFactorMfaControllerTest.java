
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

import esibuy.identidad.dto.VerificacionTercerFactorMfaDTO;
import esibuy.identidad.service.AutenticacionPendienteService;
import esibuy.security.correo.FinalidadCodigoCorreo;

/**
 * Pruebas unitarias del endpoint de confirmación
 * del tercer factor MFA.
 *
 * No utiliza MongoDB ni envía correos reales.
 */
@ExtendWith(MockitoExtension.class)
class TercerFactorMfaControllerTest {

    private static final String TOKEN = "token-temporal-prueba";
    private static final String CODIGO = "123456";

    private static final FinalidadCodigoCorreo FINALIDAD =
            FinalidadCodigoCorreo.TERCER_FACTOR;

    @Mock
    private AutenticacionPendienteService procesos;

    private TercerFactorMfaController controlador;

    @BeforeEach
    void preparar() {
        controlador = new TercerFactorMfaController(procesos);
    }

    @Test
    void debeConfirmarTercerFactorCorrectamente() {
        when(procesos.validarYConsumirCodigoCorreo(
                TOKEN, FINALIDAD, CODIGO))
                .thenReturn(true);

        ResponseEntity<Void> respuesta = controlador.confirmar(
                new VerificacionTercerFactorMfaDTO(
                        TOKEN, CODIGO));

        assertEquals(
                HttpStatus.NO_CONTENT,
                respuesta.getStatusCode());

        assertNull(respuesta.getBody());

        assertTrue(respuesta.getHeaders()
                .getCacheControl().contains("no-store"));

        verify(procesos).validarYConsumirCodigoCorreo(
                TOKEN, FINALIDAD, CODIGO);
    }

    @Test
    void debeRechazarCodigoIncorrecto() {
        when(procesos.validarYConsumirCodigoCorreo(
                TOKEN, FINALIDAD, CODIGO))
                .thenReturn(false);

        VerificacionTercerFactorMfaDTO solicitud =
                new VerificacionTercerFactorMfaDTO(TOKEN, CODIGO);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controlador.confirmar(solicitud));

        assertEquals(
                HttpStatus.UNAUTHORIZED,
                error.getStatusCode());
    }

    @Test
    void debeDelegarCodigoConFormatoInvalido() {
        VerificacionTercerFactorMfaDTO solicitud =
                new VerificacionTercerFactorMfaDTO(TOKEN, "ABCDEF");

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controlador.confirmar(solicitud));

        assertEquals(
                HttpStatus.UNAUTHORIZED,
                error.getStatusCode());

        verify(procesos).validarYConsumirCodigoCorreo(
                TOKEN, FINALIDAD, "ABCDEF");
    }

    @Test
    void debeDelegarCodigoNulo() {
        VerificacionTercerFactorMfaDTO solicitud =
                new VerificacionTercerFactorMfaDTO(TOKEN, null);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controlador.confirmar(solicitud));

        assertEquals(
                HttpStatus.UNAUTHORIZED,
                error.getStatusCode());

        verify(procesos).validarYConsumirCodigoCorreo(
                TOKEN, FINALIDAD, null);
    }

    @Test
    void debeRechazarTokenVacio() {
        VerificacionTercerFactorMfaDTO solicitud =
                new VerificacionTercerFactorMfaDTO(" ", CODIGO);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controlador.confirmar(solicitud));

        assertEquals(
                HttpStatus.BAD_REQUEST,
                error.getStatusCode());

        verifyNoInteractions(procesos);
    }

    @Test
    void debeRechazarTokenNulo() {
        VerificacionTercerFactorMfaDTO solicitud =
                new VerificacionTercerFactorMfaDTO(null, CODIGO);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controlador.confirmar(solicitud));

        assertEquals(
                HttpStatus.BAD_REQUEST,
                error.getStatusCode());

        verifyNoInteractions(procesos);
    }

    @Test
    void debeRechazarSolicitudNula() {
        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controlador.confirmar(null));

        assertEquals(
                HttpStatus.BAD_REQUEST,
                error.getStatusCode());

        verifyNoInteractions(procesos);
    }
}
