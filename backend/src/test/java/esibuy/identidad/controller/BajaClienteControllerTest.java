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

import esibuy.identidad.service.BajaClienteService;

/** Pruebas unitarias de BajaClienteController (HU-36). */
@ExtendWith(MockitoExtension.class)
class BajaClienteControllerTest {

    private static final String USUARIO_ID = "507f1f77bcf86cd799439011";

    @Mock
    private BajaClienteService bajaClienteService;

    @InjectMocks
    private BajaClienteController controlador;

    @Test
    void debeSolicitarLaBajaDelClienteDeLaSesion() {
        Principal cliente = () -> USUARIO_ID;

        controlador.darDeBaja(cliente);

        verify(bajaClienteService).darDeBaja(USUARIO_ID);
    }

    @Test
    void debePropagarElConflictoDelServicio() {
        Principal cliente = () -> USUARIO_ID;
        doThrow(new ResponseStatusException(HttpStatus.CONFLICT, "Pedidos en curso"))
                .when(bajaClienteService).darDeBaja(USUARIO_ID);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controlador.darDeBaja(cliente));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
    }
}
