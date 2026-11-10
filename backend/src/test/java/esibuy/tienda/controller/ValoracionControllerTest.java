package esibuy.tienda.controller;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

import org.bson.types.ObjectId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import esibuy.exception.ValoracionDuplicadaException;
import esibuy.tienda.dto.ValoracionProductoDto;
import esibuy.tienda.dto.ValoracionRespuestaDto;
import esibuy.tienda.service.ValoracionService;

@WebMvcTest(ValoracionController.class)
// Spring Security se prueba aparte (ConfiguracionSeguridadTest): aquí solo interesa el controlador
@AutoConfigureMockMvc(addFilters = false)
class ValoracionControllerTest {

    private static final String ID_CLIENTE = new ObjectId().toHexString();
    private static final String ID_PRODUCTO = new ObjectId().toHexString();
    private static final String URL = "/api/productos/catalogo/" + ID_PRODUCTO + "/valoracion";
    private static final String JSON_MENSAJE = "$.mensaje";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ValoracionService valoracionService;

    private static String cuerpo(String puntuacion) {
        return "{\"puntuacion\":" + puntuacion + "}";
    }

    @Test
    @DisplayName("Una valoración válida devuelve 201 con la valoración guardada")
    void valorarProducto_puntuacionValida_devuelve201() throws Exception {
        when(valoracionService.valorarProducto(eq(ID_CLIENTE), eq(ID_PRODUCTO), eq(4)))
                .thenReturn(new ValoracionRespuestaDto(ID_PRODUCTO, 4, Instant.parse("2026-11-02T10:00:00Z")));

        mockMvc.perform(post(URL).principal(() -> ID_CLIENTE)
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo("4")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.productoId").value(ID_PRODUCTO))
                .andExpect(jsonPath("$.puntuacion").value(4));
    }

    @Test
    @DisplayName("Una puntuación fuera de 1 a 5 o ausente devuelve 400 sin llegar al servicio")
    void valorarProducto_puntuacionNoValida_devuelve400() throws Exception {
        for (String puntuacion : new String[] {"0", "6", "-1", "null"}) {
            mockMvc.perform(post(URL).principal(() -> ID_CLIENTE)
                            .contentType(MediaType.APPLICATION_JSON).content(cuerpo(puntuacion)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath(JSON_MENSAJE).exists());
        }
        verifyNoInteractions(valoracionService);
    }

    @Test
    @DisplayName("Si el cliente ya valoró el producto se responde 409 con el motivo")
    void valorarProducto_yaValorado_devuelve409() throws Exception {
        when(valoracionService.valorarProducto(eq(ID_CLIENTE), eq(ID_PRODUCTO), eq(3)))
                .thenThrow(new ValoracionDuplicadaException());

        mockMvc.perform(post(URL).principal(() -> ID_CLIENTE)
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo("3")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath(JSON_MENSAJE).value("Ya has valorado este producto"));
    }

    @Test
    @DisplayName("Si el cliente no ha recibido el producto se responde 403")
    void valorarProducto_sinCompra_devuelve403() throws Exception {
        when(valoracionService.valorarProducto(eq(ID_CLIENTE), eq(ID_PRODUCTO), eq(5)))
                .thenThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "No has comprado este producto"));

        mockMvc.perform(post(URL).principal(() -> ID_CLIENTE)
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo("5")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath(JSON_MENSAJE).value("No has comprado este producto"));
    }

    @Test
    @DisplayName("La consulta devuelve la media, el número de valoraciones y si el cliente puede valorar")
    void consultarValoracion_devuelveElResumen() throws Exception {
        when(valoracionService.consultarValoracion(ID_CLIENTE, ID_PRODUCTO))
                .thenReturn(new ValoracionProductoDto(4.5, 12, true, null, null));

        mockMvc.perform(get(URL).principal(() -> ID_CLIENTE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.media").value(4.5))
                .andExpect(jsonPath("$.numeroValoraciones").value(12))
                .andExpect(jsonPath("$.puedeValorar").value(true));
    }
}
