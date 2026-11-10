package esibuy.tienda.controller;

import esibuy.exception.CategoriaDuplicadaException;
import esibuy.exception.CategoriaEnUsoException;
import esibuy.exception.RecursoNoEncontradoException;
import esibuy.tienda.dto.CategoriaPeticion;
import esibuy.tienda.dto.CategoriaRespuesta;
import esibuy.tienda.service.CategoriaService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CategoriaController.class)
// Spring Security se prueba aparte: aquí solo interesa el controlador, así que se desactivan los filtros de seguridad
@AutoConfigureMockMvc(addFilters = false)
class CategoriaControllerTest {

    private static final String URL_CATEGORIAS = "/api/categorias";
    private static final String URL_CATEGORIA = "/api/categorias/abc123";
    private static final String JSON_VALIDO = "{\"nombre\":\"Hogar\",\"descripcion\":\"Artículos para la casa\"}";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CategoriaService categoriaService;

    private static CategoriaRespuesta categoria(String id, String nombre) {
        return new CategoriaRespuesta(id, nombre, "Descripción de " + nombre, Instant.now(), null);
    }

    @Test
    void listarCategoriasDevuelve200ConLaLista() throws Exception {
        when(categoriaService.listarCategorias()).thenReturn(List.of(categoria("1", "Deportes"), categoria("2", "Hogar")));

        mockMvc.perform(get(URL_CATEGORIAS))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].nombre").value("Deportes"))
                .andExpect(jsonPath("$[0].descripcion").value("Descripción de Deportes"))
                .andExpect(jsonPath("$[0].fechaCreacion").exists());
    }

    @Test
    void crearCategoriaValidaDevuelve201ConLaCategoria() throws Exception {
        when(categoriaService.crearCategoria(any(CategoriaPeticion.class))).thenReturn(categoria("abc123", "Hogar"));

        mockMvc.perform(post(URL_CATEGORIAS).contentType(MediaType.APPLICATION_JSON).content(JSON_VALIDO))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("abc123"))
                .andExpect(jsonPath("$.nombre").value("Hogar"));
    }

    @Test
    void crearCategoriaDuplicadaDevuelve409ConMensajeClaro() throws Exception {
        when(categoriaService.crearCategoria(any(CategoriaPeticion.class)))
                .thenThrow(new CategoriaDuplicadaException("Hogar"));

        mockMvc.perform(post(URL_CATEGORIAS).contentType(MediaType.APPLICATION_JSON).content(JSON_VALIDO))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje").value("Ya existe una categoría con el nombre «Hogar»"));
    }

    @Test
    void crearCategoriaSinNombreDevuelve400SinLlamarAlServicio() throws Exception {
        mockMvc.perform(post(URL_CATEGORIAS)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"   \",\"descripcion\":\"Casa\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").exists());

        verify(categoriaService, never()).crearCategoria(any());
    }

    @Test
    void crearCategoriaSinDescripcionDevuelve400() throws Exception {
        mockMvc.perform(post(URL_CATEGORIAS)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Hogar\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("La descripción de la categoría es obligatoria"));
    }

    @Test
    void crearCategoriaConNombreDemasiadoLargoDevuelve400() throws Exception {
        String nombreLargo = "a".repeat(CategoriaPeticion.NOMBRE_MAXIMO + 1);

        mockMvc.perform(post(URL_CATEGORIAS)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"" + nombreLargo + "\",\"descripcion\":\"Casa\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("El nombre debe tener entre 2 y 50 caracteres"));
    }

    @Test
    void actualizarCategoriaDevuelve200ConLosNuevosDatos() throws Exception {
        when(categoriaService.actualizarCategoria(eq("abc123"), any(CategoriaPeticion.class)))
                .thenReturn(categoria("abc123", "Hogar"));

        mockMvc.perform(put(URL_CATEGORIA).contentType(MediaType.APPLICATION_JSON).content(JSON_VALIDO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Hogar"));
    }

    @Test
    void actualizarCategoriaInexistenteDevuelve404() throws Exception {
        when(categoriaService.actualizarCategoria(eq("abc123"), any(CategoriaPeticion.class)))
                .thenThrow(new RecursoNoEncontradoException("La categoría no existe o ya ha sido borrada"));

        mockMvc.perform(put(URL_CATEGORIA).contentType(MediaType.APPLICATION_JSON).content(JSON_VALIDO))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensaje").value("La categoría no existe o ya ha sido borrada"));
    }

    @Test
    void eliminarCategoriaDevuelve204() throws Exception {
        mockMvc.perform(delete(URL_CATEGORIA))
                .andExpect(status().isNoContent());

        verify(categoriaService).eliminarCategoria("abc123");
    }

    @Test
    void eliminarCategoriaEnUsoDevuelve409() throws Exception {
        doThrow(new CategoriaEnUsoException("Hogar")).when(categoriaService).eliminarCategoria("abc123");

        mockMvc.perform(delete(URL_CATEGORIA))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje").value(
                        "No se puede borrar la categoría «Hogar» porque la usan productos o vendedores"));
    }
}
