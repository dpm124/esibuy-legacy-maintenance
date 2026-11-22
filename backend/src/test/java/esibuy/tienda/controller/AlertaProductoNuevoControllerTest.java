package esibuy.tienda.controller;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import esibuy.exception.ManejadorGlobalExcepciones;
import esibuy.exception.RecursoNoEncontradoException;
import esibuy.tienda.dto.AlertaProductoNuevoDto;
import esibuy.tienda.service.AlertaProductoNuevoService;

@ExtendWith(MockitoExtension.class)
class AlertaProductoNuevoControllerTest {

    private static final String USUARIO = "usuario-1";
    private static final String RUTA = "/api/alertas";

    @Mock
    private AlertaProductoNuevoService alertaService;

    @InjectMocks
    private AlertaProductoNuevoController alertaController;

    private MockMvc mockMvc;

    @BeforeEach
    void prepararMockMvc() {
        mockMvc = MockMvcBuilders.standaloneSetup(alertaController)
                .setControllerAdvice(new ManejadorGlobalExcepciones())
                .build();
    }

    @Test
    void listarDevuelveLasAlertasDelClienteAutenticado() throws Exception {
        when(alertaService.listarAlertas(USUARIO)).thenReturn(List.of(new AlertaProductoNuevoDto(
                "a1", "p1", "Auriculares Bluetooth", "Informática", Instant.parse("2026-11-18T10:00:00Z"), false)));

        mockMvc.perform(get(RUTA).principal(() -> USUARIO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("a1"))
                .andExpect(jsonPath("$[0].productoId").value("p1"))
                .andExpect(jsonPath("$[0].nombreProducto").value("Auriculares Bluetooth"))
                .andExpect(jsonPath("$[0].categoria").value("Informática"))
                .andExpect(jsonPath("$[0].leida").value(false));
    }

    @Test
    void marcarLeidaResponde204YDelegaEnElServicio() throws Exception {
        mockMvc.perform(put(RUTA + "/a1/leida").principal(() -> USUARIO))
                .andExpect(status().isNoContent());

        verify(alertaService).marcarLeida(USUARIO, "a1");
    }

    @Test
    void marcarLeidaDeUnaAlertaAjenaResponde404() throws Exception {
        doThrow(new RecursoNoEncontradoException("No se encontró la alerta"))
                .when(alertaService).marcarLeida(USUARIO, "a9");

        mockMvc.perform(put(RUTA + "/a9/leida").principal(() -> USUARIO))
                .andExpect(status().isNotFound());
    }

    @Test
    void eliminarResponde204YDelegaEnElServicio() throws Exception {
        mockMvc.perform(delete(RUTA + "/a1").principal(() -> USUARIO))
                .andExpect(status().isNoContent());

        verify(alertaService).eliminarAlerta(USUARIO, "a1");
    }

    @Test
    void eliminarAlertaInexistenteOAjenaResponde404() throws Exception {
        doThrow(new RecursoNoEncontradoException("No se encontró la alerta"))
                .when(alertaService).eliminarAlerta(USUARIO, "a9");

        mockMvc.perform(delete(RUTA + "/a9").principal(() -> USUARIO))
                .andExpect(status().isNotFound());
    }

    @Test
    void eliminarTodasResponde204YDelegaEnElServicio() throws Exception {
        mockMvc.perform(delete(RUTA).principal(() -> USUARIO))
                .andExpect(status().isNoContent());

        verify(alertaService).eliminarTodasAlertas(USUARIO);
    }
}