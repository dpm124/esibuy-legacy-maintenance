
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

import esibuy.identidad.dto.FinalizacionMfaSolicitudDTO;
import esibuy.identidad.dto.LoginRespuestaDTO;
import esibuy.identidad.service.FinalizacionMfaService;

/**
 * Pruebas unitarias del endpoint de finalización MFA.
 *
 * No acceden a MongoDB ni crean sesiones reales.
 */
@ExtendWith(MockitoExtension.class)
class FinalizacionMfaControllerTest {

    private static final String TOKEN = "token-temporal-prueba";

    @Mock
    private FinalizacionMfaService finalizacion;

    private FinalizacionMfaController controlador;

    @BeforeEach
    void preparar() {
        controlador = new FinalizacionMfaController(
                finalizacion);
    }

    @Test
    void debeDevolverSesionDefinitivaDeCliente() {
        LoginRespuestaDTO sesion = crearRespuesta("CLIENTE");

        when(finalizacion.finalizar(TOKEN))
                .thenReturn(sesion);

        ResponseEntity<LoginRespuestaDTO> respuesta =
                controlador.finalizar(
                        new FinalizacionMfaSolicitudDTO(TOKEN));

        assertEquals(HttpStatus.OK, respuesta.getStatusCode());
        assertEquals(sesion, respuesta.getBody());

        assertNotNull(respuesta.getBody());
        assertEquals("token-sesion-definitiva",
                respuesta.getBody().tokenAcceso());

        assertTrue(respuesta.getHeaders()
                .getCacheControl().contains("no-store"));

        verify(finalizacion).finalizar(TOKEN);
    }

    @Test
    void debeDevolverSesionDeAdministradorVerificado() {
        LoginRespuestaDTO sesion = crearRespuesta("ADMIN");

        when(finalizacion.finalizar(TOKEN))
                .thenReturn(sesion);

        ResponseEntity<LoginRespuestaDTO> respuesta =
                controlador.finalizar(
                        new FinalizacionMfaSolicitudDTO(TOKEN));

        assertNotNull(respuesta.getBody());
        assertEquals("ADMIN", respuesta.getBody().rol());

        verify(finalizacion).finalizar(TOKEN);
    }

    @Test
    void debeRechazarTokenVacio() {
        FinalizacionMfaSolicitudDTO solicitud =
                new FinalizacionMfaSolicitudDTO(" ");

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controlador.finalizar(solicitud));

        assertEquals(HttpStatus.BAD_REQUEST,
                error.getStatusCode());

        verifyNoInteractions(finalizacion);
    }

    @Test
    void debeRechazarSolicitudNula() {
        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controlador.finalizar(null));

        assertEquals(HttpStatus.BAD_REQUEST,
                error.getStatusCode());

        verifyNoInteractions(finalizacion);
    }

    @Test
    void debeRechazarProcesoNoFinalizable() {
        when(finalizacion.finalizar(TOKEN))
                .thenThrow(new IllegalStateException(
                        "Factores pendientes"));

        FinalizacionMfaSolicitudDTO solicitud =
                new FinalizacionMfaSolicitudDTO(TOKEN);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controlador.finalizar(solicitud));

        assertEquals(HttpStatus.CONFLICT,
                error.getStatusCode());

        verify(finalizacion).finalizar(TOKEN);
    }

    @Test
    void noDebeOcultarErroresInesperados() {
        when(finalizacion.finalizar(TOKEN))
                .thenThrow(new UnsupportedOperationException(
                        "Fallo inesperado"));

        FinalizacionMfaSolicitudDTO solicitud =
                new FinalizacionMfaSolicitudDTO(TOKEN);

        assertThrows(
                UnsupportedOperationException.class,
                () -> controlador.finalizar(solicitud));
    }

    private LoginRespuestaDTO crearRespuesta(String rol) {
        return new LoginRespuestaDTO(
                "token-sesion-definitiva",
                rol,
                "usuario@ejemplo.test",
                "Usuario",
                null
        );
    }
}

