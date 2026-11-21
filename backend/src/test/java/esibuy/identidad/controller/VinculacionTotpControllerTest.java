
package esibuy.identidad.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;

import esibuy.identidad.dto.CodigosRespaldoMfaDTO;
import esibuy.identidad.dto.ConfirmacionVinculacionTotpDTO;
import esibuy.identidad.dto.PreparacionVinculacionTotpDTO;
import esibuy.identidad.dto.VinculacionTotpPreparada;
import esibuy.identidad.service.VinculacionTotpService;

/**
 * Pruebas unitarias del controlador de vinculación TOTP.
 *
 * No utilizan MongoDB ni ejecutan operaciones
 * criptográficas reales.
 */
@ExtendWith(MockitoExtension.class)
class VinculacionTotpControllerTest {

    private static final String TOKEN = "token-temporal-prueba";
    private static final String CODIGO = "123456";

    @Mock
    private VinculacionTotpService vinculacion;

    private VinculacionTotpController controlador;

    @BeforeEach
    void preparar() {
        controlador = new VinculacionTotpController(vinculacion);
    }

    @Test
    void debeDevolverDatosDeVinculacion() {
        VinculacionTotpPreparada preparada =
                new VinculacionTotpPreparada(
                        "otpauth://totp/ESIBuy:usuario",
                        Instant.now().plusSeconds(600));

        when(vinculacion.prepararVinculacion(TOKEN))
                .thenReturn(preparada);

        ResponseEntity<VinculacionTotpPreparada> respuesta =
                controlador.preparar(
                        new PreparacionVinculacionTotpDTO(TOKEN));

        assertEquals(HttpStatus.OK, respuesta.getStatusCode());
        assertEquals(preparada, respuesta.getBody());

        assertTrue(respuesta.getHeaders()
                .getCacheControl().contains("no-store"));

        verify(vinculacion).prepararVinculacion(TOKEN);
    }

    @Test
    void debeRechazarPreparacionSinToken() {
        PreparacionVinculacionTotpDTO solicitud =
                new PreparacionVinculacionTotpDTO(" ");

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controlador.preparar(solicitud));

        assertEquals(HttpStatus.BAD_REQUEST,
                error.getStatusCode());

        verifyNoInteractions(vinculacion);
    }

    @Test
    void debeRechazarPreparacionEnEstadoIncorrecto() {
        when(vinculacion.prepararVinculacion(TOKEN))
                .thenThrow(new IllegalStateException(
                        "Estado incorrecto"));

        PreparacionVinculacionTotpDTO solicitud =
                new PreparacionVinculacionTotpDTO(TOKEN);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controlador.preparar(solicitud));

        assertEquals(HttpStatus.CONFLICT,
                error.getStatusCode());
    }

    @Test
    void debeIdentificarLaCausaSinExponerMensajesDesconocidos() {
        assertEquals("clave TOTP no configurada",
                VinculacionTotpController.motivoSeguro(
                        "La clave de cifrado TOTP no está configurada"));
        assertEquals("configuracion pendiente de otro proceso",
                VinculacionTotpController.motivoSeguro(
                        "La configuración no está disponible para este proceso"));
        assertEquals("fallo al descifrar secreto TOTP",
                VinculacionTotpController.motivoSeguro(
                        "No se pudo descifrar el secreto TOTP"));
        assertEquals("causa desconocida",
                VinculacionTotpController.motivoSeguro("mensaje con datos sensibles"));
        assertEquals("causa desconocida",
                VinculacionTotpController.motivoSeguro(null));
    }

    @Test
    void debeConfirmarVinculacionCorrectamente() {
        List<String> codigos = List.of("12345678", "87654321");
        when(vinculacion.confirmarVinculacion(TOKEN, CODIGO))
                .thenReturn(codigos);

        ResponseEntity<CodigosRespaldoMfaDTO> respuesta = controlador.confirmar(
                new ConfirmacionVinculacionTotpDTO(
                        TOKEN, CODIGO));

        assertEquals(HttpStatus.OK,
                respuesta.getStatusCode());

        assertNotNull(respuesta.getBody());
        assertEquals(codigos, respuesta.getBody().backupCodes());

        assertTrue(respuesta.getHeaders()
                .getCacheControl().contains("no-store"));

        verify(vinculacion).confirmarVinculacion(TOKEN, CODIGO);
    }

    @Test
    void debeRechazarCodigoIncorrecto() {
        when(vinculacion.confirmarVinculacion(TOKEN, CODIGO))
                .thenReturn(List.of());

        ConfirmacionVinculacionTotpDTO solicitud =
                new ConfirmacionVinculacionTotpDTO(TOKEN, CODIGO);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controlador.confirmar(solicitud));

        assertEquals(HttpStatus.UNAUTHORIZED,
                error.getStatusCode());
    }

    @Test
    void debeRechazarConfirmacionSinToken() {
        ConfirmacionVinculacionTotpDTO solicitud =
                new ConfirmacionVinculacionTotpDTO("", CODIGO);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controlador.confirmar(solicitud));

        assertEquals(HttpStatus.BAD_REQUEST,
                error.getStatusCode());

        verifyNoInteractions(vinculacion);
    }

    @Test
    void debeRechazarConfirmacionSinCodigo() {
        ConfirmacionVinculacionTotpDTO solicitud =
                new ConfirmacionVinculacionTotpDTO(TOKEN, null);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controlador.confirmar(solicitud));

        assertEquals(HttpStatus.BAD_REQUEST,
                error.getStatusCode());

        verifyNoInteractions(vinculacion);
    }
}
