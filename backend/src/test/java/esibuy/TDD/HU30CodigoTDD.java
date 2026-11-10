package esibuy.TDD;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import esibuy.exception.AccesoDenegadoException;
import esibuy.exception.RecursoNoEncontradoException;
import esibuy.exception.ReglaUsuarioException;
import esibuy.tienda.controller.ListaProductosController;
import esibuy.tienda.model.ListaProductos;
import esibuy.tienda.repository.ListaProductosRepository;
import esibuy.tienda.repository.ProductoRepository;
import esibuy.tienda.service.ListaProductosService;

/**
 * HU-30 (TDD): eliminar una lista personalizada.
 * - Tests de servicio: ListaProductosService con los repositorios simulados a mano.
 * - Tests de API: ListaProductosController con MockMvc. Los filtros de seguridad se desactivan
 *   y el cliente autenticado se simula con el "principal" de la petición (su nombre es el id del usuario).
 */
@WebMvcTest(ListaProductosController.class)
@AutoConfigureMockMvc(addFilters = false)
public class HU30CodigoTDD {

    private static final String URL_LISTA = "/api/listas/{listaId}";

    // API: MockMvc y servicio simulado que usa el controlador
    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ListaProductosService listaServiceMock;

    // Servicio: repositorios simulados y servicio real
    private ListaProductosRepository listaRepository;
    private ProductoRepository productoRepository;
    private ListaProductosService listaService;

    @BeforeEach
    void configurar() {
        listaRepository = mock(ListaProductosRepository.class);
        productoRepository = mock(ProductoRepository.class);

        listaService = new ListaProductosService(
                listaRepository, productoRepository
        );
    }

    @Test
    @DisplayName("Un cliente puede eliminar su lista personalizada")
    void eliminarLista_listaPropia_laElimina() {
        String usuarioId = "usuario123";
        String listaId = "lista123";

        ListaProductos lista = new ListaProductos(
                usuarioId, "Mis juegos", false
        );

        when(listaRepository.findById(listaId))
                .thenReturn(Optional.of(lista));

        listaService.eliminarLista(usuarioId, listaId);

        verify(listaRepository).delete(lista);
        verifyNoInteractions(productoRepository);
    }

    @Test
    @DisplayName("No se puede eliminar una lista que no existe")
    void eliminarLista_listaInexistente_lanzaExcepcion() {
        String usuarioId = "usuario123";
        String listaId = "listaInexistente";

        when(listaRepository.findById(listaId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() ->
                listaService.eliminarLista(usuarioId, listaId)
        ).isInstanceOf(RecursoNoEncontradoException.class);

        verify(listaRepository, never()).delete(any(ListaProductos.class));
        verifyNoInteractions(productoRepository);
    }

    @Test
    @DisplayName("La lista de Favoritos no se puede eliminar")
    void eliminarLista_listaFavoritos_lanzaExcepcion() {
        String usuarioId = "usuario123";
        String listaId = "listaFavoritos";

        ListaProductos favoritos = new ListaProductos(
                usuarioId, "Favoritos", true
        );

        when(listaRepository.findById(listaId))
                .thenReturn(Optional.of(favoritos));

        assertThatThrownBy(() ->
                listaService.eliminarLista(usuarioId, listaId)
        ).isInstanceOf(ReglaUsuarioException.class);

        verify(listaRepository, never()).delete(any(ListaProductos.class));
        verifyNoInteractions(productoRepository);
    }

    @Test
    @DisplayName("Un cliente no puede eliminar la lista de otro cliente")
    void eliminarLista_listaDeOtroUsuario_lanzaExcepcion() {
        String usuarioId = "usuario123";
        String otroUsuarioId = "usuario456";
        String listaId = "listaAjena";

        ListaProductos listaAjena = new ListaProductos(
                otroUsuarioId, "Sus juegos", false
        );

        when(listaRepository.findById(listaId))
                .thenReturn(Optional.of(listaAjena));

        assertThatThrownBy(() ->
                listaService.eliminarLista(usuarioId, listaId)
        ).isInstanceOf(AccesoDenegadoException.class);

        verify(listaRepository, never()).delete(any(ListaProductos.class));
        verifyNoInteractions(productoRepository);
    }

    // Ciclo 5 (API)
    @Test
    @DisplayName("Un cliente elimina su lista personalizada y la API responde 204")
    void eliminarLista_listaPropia_devuelve204() throws Exception {
        String usuarioId = "usuario123";
        String listaId = "lista123";

        mockMvc.perform(delete(URL_LISTA, listaId)
                        .principal(cliente(usuarioId)))
                .andExpect(status().isNoContent());

        verify(listaServiceMock).eliminarLista(usuarioId, listaId);
    }

    private static UsernamePasswordAuthenticationToken cliente(String usuarioId) {
        return new UsernamePasswordAuthenticationToken(usuarioId, null, List.of());
    }
}
