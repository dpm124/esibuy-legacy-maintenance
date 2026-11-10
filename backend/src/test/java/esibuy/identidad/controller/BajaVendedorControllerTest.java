
package esibuy.identidad.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

import java.security.Principal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import esibuy.identidad.service.BajaVendedorService;

@ExtendWith(MockitoExtension.class)
class BajaVendedorControllerTest {

    private static final String USUARIO_ID =
            "507f1f77bcf86cd799439011";

    @Mock
    private BajaVendedorService bajaVendedorService;

    @InjectMocks
    private BajaVendedorController controlador;

    @Test
    void debeSolicitarBajaDelVendedorAutenticado() {
        Principal vendedor = () -> USUARIO_ID;

        controlador.darDeBaja(vendedor);

        verify(bajaVendedorService).darDeBaja(USUARIO_ID);
    }

    @Test
    void debePropagarConflictoPorPedidosPendientes() {
        Principal vendedor = () -> USUARIO_ID;

        doThrow(new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Existen pedidos pendientes de gestionar"))
                .when(bajaVendedorService)
                .darDeBaja(USUARIO_ID);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controlador.darDeBaja(vendedor));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
    }
}
