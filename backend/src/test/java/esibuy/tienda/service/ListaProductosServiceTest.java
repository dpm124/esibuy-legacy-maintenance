
package esibuy.tienda.service;

import esibuy.exception.ReglaUsuarioException;
import esibuy.tienda.model.ListaProductos;
import esibuy.tienda.model.Producto;
import esibuy.tienda.repository.ListaProductosRepository;
import esibuy.tienda.repository.ProductoRepository;


import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ListaProductosServiceTest {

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
    void obtenerFavoritos_CuandoNoExiste_LaCrea() {
        String usuarioId = "usuario123";

        when(listaRepository.findByUsuarioIdAndEsFavoritosTrue(usuarioId))
                .thenReturn(Optional.empty());

        when(listaRepository.save(any(ListaProductos.class)))
                .thenAnswer(invocacion -> invocacion.getArgument(0));

        ListaProductos resultado = listaService.obtenerFavoritos(usuarioId);

        assertNotNull(resultado);
        assertEquals("Favoritos", resultado.getNombre());
        assertTrue(resultado.isEsFavoritos());
        assertEquals(usuarioId, resultado.getUsuarioId());

        verify(listaRepository).save(any(ListaProductos.class));
    }

    @Test
    void crearLista_CuandoNombreEsValido_CreaLaLista() {
        String usuarioId = "usuario123";

        when(listaRepository.findByUsuarioIdAndEsFavoritosTrue(usuarioId))
                .thenReturn(Optional.of(
                        new ListaProductos(usuarioId, "Favoritos", true)
                ));

        when(listaRepository.existsByUsuarioIdAndNombreIgnoreCase(
                usuarioId, "Mis juegos"))
                .thenReturn(false);

        when(listaRepository.save(any(ListaProductos.class)))
                .thenAnswer(invocacion -> invocacion.getArgument(0));

        ListaProductos resultado = listaService.crearLista(
                usuarioId, "Mis juegos"
        );

        assertEquals("Mis juegos", resultado.getNombre());
        assertFalse(resultado.isEsFavoritos());
        assertEquals(usuarioId, resultado.getUsuarioId());

        verify(listaRepository).save(any(ListaProductos.class));
    }

    @Test
    void crearLista_CuandoNombreYaExiste_LanzaExcepcion() {
        String usuarioId = "usuario123";

        when(listaRepository.findByUsuarioIdAndEsFavoritosTrue(usuarioId))
                .thenReturn(Optional.of(
                        new ListaProductos(usuarioId, "Favoritos", true)
                ));

        when(listaRepository.existsByUsuarioIdAndNombreIgnoreCase(
                usuarioId, "Mis juegos"))
                .thenReturn(true);

        assertThrows(ReglaUsuarioException.class,
                () -> listaService.crearLista(usuarioId, "Mis juegos"));

        verify(listaRepository, never()).save(any(ListaProductos.class));
    }

    @Test
    void renombrarLista_CuandoEsFavoritos_LanzaExcepcion() {
        String usuarioId = "usuario123";
        String listaId = "lista123";

        ListaProductos favoritos = mock(ListaProductos.class);

        when(listaRepository.findById(listaId))
                .thenReturn(Optional.of(favoritos));

        when(favoritos.getUsuarioId()).thenReturn(usuarioId);
        when(favoritos.isEsFavoritos()).thenReturn(true);

        assertThrows(ReglaUsuarioException.class,
                () -> listaService.renombrarLista(
                        usuarioId, listaId, "Nuevo nombre"));

        verify(listaRepository, never()).save(any(ListaProductos.class));
    }



    @Test
    void anadirProducto_CuandoProductoExiste_LoAnade() {
        String usuarioId = "usuario123";
        String listaId = "lista123";
        String productoId = new ObjectId().toString();

        ListaProductos lista = new ListaProductos(
                usuarioId, "Mis juegos", false
        );

        when(listaRepository.findById(listaId))
                .thenReturn(Optional.of(lista));

        when(productoRepository.findById(new ObjectId(productoId)))
                .thenReturn(Optional.of(mock(Producto.class)));

        when(listaRepository.save(any(ListaProductos.class)))
                .thenAnswer(invocacion -> invocacion.getArgument(0));

        ListaProductos resultado = listaService.anadirProducto(
                usuarioId, listaId, productoId
        );

        assertTrue(resultado.getProductosId().contains(productoId));

        verify(listaRepository).save(lista);
    }
}
