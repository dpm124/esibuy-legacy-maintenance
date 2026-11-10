
package esibuy.identidad.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;

import esibuy.identidad.dto.InicioMfaSolicitudDTO;
import esibuy.identidad.dto.ProcesoAutenticacionCreado;
import esibuy.identidad.model.EstadoAutenticacion;
import esibuy.identidad.service.InicioAutenticacionMfaService;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Pruebas del endpoint de inicio de MFA.
 */
@ExtendWith(MockitoExtension.class)
class AutenticacionMfaControllerTest {

    private static final String CORREO = "usuario@ejemplo.test";
    private static final String CONTRASENA = "Contrasena123!";

    @Mock
    private InicioAutenticacionMfaService inicioMfa;

    @Mock
    private HttpServletRequest request;

    private AutenticacionMfaController controlador;

    @BeforeEach
    void preparar() {
        controlador = new AutenticacionMfaController(inicioMfa);
    }

    @Test
    void debeDevolverProcesoTemporalSinSesion() {
        when(request.getRemoteAddr()).thenReturn("127.0.0.1");

        ProcesoAutenticacionCreado proceso =
                new ProcesoAutenticacionCreado(
                        "token-temporal",
                        EstadoAutenticacion.SEGUNDO_FACTOR_PENDIENTE,
                        Instant.now().plusSeconds(600));

        when(inicioMfa.iniciarAutenticacion(
                CORREO, CONTRASENA, "127.0.0.1"))
                .thenReturn(proceso);

        ResponseEntity<ProcesoAutenticacionCreado> respuesta =
                controlador.iniciar(
                        new InicioMfaSolicitudDTO(
                                CORREO, CONTRASENA), request);

        assertEquals(
                HttpStatus.OK,
                respuesta.getStatusCode());

        assertEquals(proceso, respuesta.getBody());

        assertNotNull(
                respuesta.getHeaders().getCacheControl());

        assertTrue(
                respuesta.getHeaders()
                        .getCacheControl()
                        .contains("no-store"));

        verify(inicioMfa).iniciarAutenticacion(
                CORREO, CONTRASENA, "127.0.0.1");
    }

    @Test
    void debeRechazarCorreoVacio() {
        InicioMfaSolicitudDTO solicitud =
                new InicioMfaSolicitudDTO(
                        " ", CONTRASENA);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controlador.iniciar(solicitud, request));

        assertEquals(
                HttpStatus.BAD_REQUEST,
                error.getStatusCode());

        verifyNoInteractions(inicioMfa);
    }

    @Test
    void debeRechazarContrasenaVacia() {
        InicioMfaSolicitudDTO solicitud =
                new InicioMfaSolicitudDTO(
                        CORREO, "");

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controlador.iniciar(solicitud, request));

        assertEquals(
                HttpStatus.BAD_REQUEST,
                error.getStatusCode());

        verifyNoInteractions(inicioMfa);
    }

    @Test
    void debeRechazarSolicitudNula() {
        assertThrows(
                ResponseStatusException.class,
                () -> controlador.iniciar(null, request));

        verifyNoInteractions(inicioMfa);
    }
}

