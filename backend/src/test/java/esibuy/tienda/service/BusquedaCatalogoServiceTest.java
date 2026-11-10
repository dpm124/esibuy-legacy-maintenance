package esibuy.tienda.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import esibuy.tienda.dto.FiltroCatalogoDto;
import esibuy.tienda.dto.ProductoCatalogoDto;
import esibuy.tienda.dto.ResumenValoracionDto;
import esibuy.tienda.model.ListaProductos;
import esibuy.tienda.repository.ListaProductosRepository;
import esibuy.tienda.repository.ValoracionResumenRepository;

/**
 * HU-16: pruebas del filtrado del catálogo (BusquedaCatalogoService).
 *
 * El catálogo base, las valoraciones y los favoritos son "mocks" de Mockito: no
 * se usa MongoDB.
 * Cada prueba sigue tres pasos: preparación, acción y comprobación.
 *
 * Catálogo de ejemplo (todos activos y accesibles, como los devuelve
 * ProductoService):
 * - producto-1: "Cafetera Italiana", 19,90 €, categoría "Hogar", con poco stock
 * - producto-2: "Café molido natural", 5,50 €, categoría "Alimentación", con
 * stock holgado
 * - producto-3: "Taza de cerámica", 8,00 €, categoría "Hogar", con stock
 * holgado
 */
@ExtendWith(MockitoExtension.class)
class BusquedaCatalogoServiceTest {

        private static final String ID_CLIENTE = "cliente-1";
        private static final ObjectId ID_P1 = new ObjectId("aaaaaaaaaaaaaaaaaaaaaaa1");
        private static final ObjectId ID_P2 = new ObjectId("aaaaaaaaaaaaaaaaaaaaaaa2");
        private static final ObjectId ID_P3 = new ObjectId("aaaaaaaaaaaaaaaaaaaaaaa3");

        @Mock
        private ProductoService productoService;

        @Mock
        private ValoracionResumenRepository valoracionResumenRepository;

        @Mock
        private ListaProductosRepository listaProductosRepository;

        @InjectMocks
        private BusquedaCatalogoService busqueda;

        /** Un producto del catálogo con los campos que miran los filtros. */
        private static ProductoCatalogoDto producto(
                        ObjectId id, String nombre, String precio, String categoria, boolean pocoStock) {
                return new ProductoCatalogoDto(
                                id.toHexString(), nombre, new BigDecimal(precio), null, List.of(categoria), pocoStock);
        }

        /** Filtro vacío (ningún criterio activo). */
        private static FiltroCatalogoDto sinFiltros() {
                return new FiltroCatalogoDto(null, null, null, null, null, null, false);
        }

        @BeforeEach
        void preparar() {
                // El catálogo base es siempre el mismo; lo usan todas las pruebas (todas llaman
                // a buscar())
                when(productoService.obtenerCatalogo(ID_CLIENTE)).thenReturn(List.of(
                                producto(ID_P1, "Cafetera Italiana", "19.90", "Hogar", true),
                                producto(ID_P2, "Café molido natural", "5.50", "Alimentación", false),
                                producto(ID_P3, "Taza de cerámica", "8.00", "Hogar", false)));
        }

        @Test
        @DisplayName("HU-16: sin filtros devuelve el catálogo completo y no consulta valoraciones ni favoritos")
        void sinFiltrosDevuelveTodo() {
                List<ProductoCatalogoDto> resultado = busqueda.buscar(ID_CLIENTE, sinFiltros());

                assertThat(resultado).extracting(ProductoCatalogoDto::nombre)
                                .containsExactly("Cafetera Italiana", "Café molido natural", "Taza de cerámica");
                verify(valoracionResumenRepository, never()).resumenDeProducto(any());
                verify(listaProductosRepository, never()).findByUsuarioIdAndEsFavoritosTrue(anyString());
        }

        @Test
        @DisplayName("HU-16: busca por nombre sin distinguir mayúsculas ni acentos, por coincidencia parcial")
        void buscaPorNombreSinAcentos() {
                FiltroCatalogoDto filtro = new FiltroCatalogoDto("cafe", null, null, null, null, null, false);

                assertThat(busqueda.buscar(ID_CLIENTE, filtro))
                                .extracting(ProductoCatalogoDto::nombre)
                                .containsExactly("Cafetera Italiana", "Café molido natural");
        }

        @Test
        @DisplayName("HU-16: filtra por categoría")
        void filtraPorCategoria() {
                FiltroCatalogoDto filtro = new FiltroCatalogoDto(null, "Hogar", null, null, null, null, false);

                assertThat(busqueda.buscar(ID_CLIENTE, filtro))
                                .extracting(ProductoCatalogoDto::nombre)
                                .containsExactly("Cafetera Italiana", "Taza de cerámica");
        }

        @Test
        @DisplayName("HU-16: filtra por rango de precio (mínimo y máximo incluidos)")
        void filtraPorRangoDePrecio() {
                FiltroCatalogoDto filtro = new FiltroCatalogoDto(
                                null, null, new BigDecimal("6.00"), new BigDecimal("19.90"), null, null, false);

                assertThat(busqueda.buscar(ID_CLIENTE, filtro))
                                .extracting(ProductoCatalogoDto::nombre)
                                .containsExactly("Cafetera Italiana", "Taza de cerámica");
        }

        @Test
        @DisplayName("HU-16: filtra por disponibilidad (solo stock holgado)")
        void filtraPorStockHolgado() {
                FiltroCatalogoDto filtro = new FiltroCatalogoDto(
                                null, null, null, null, null, FiltroCatalogoDto.DISPONIBILIDAD_HOLGADO, false);

                assertThat(busqueda.buscar(ID_CLIENTE, filtro))
                                .extracting(ProductoCatalogoDto::nombre)
                                .containsExactly("Café molido natural", "Taza de cerámica");
        }

        @Test
        @DisplayName("HU-16: filtra por disponibilidad (solo con aviso de poco stock)")
        void filtraPorPocoStock() {
                FiltroCatalogoDto filtro = new FiltroCatalogoDto(
                                null, null, null, null, null, FiltroCatalogoDto.DISPONIBILIDAD_POCO, false);

                assertThat(busqueda.buscar(ID_CLIENTE, filtro))
                                .extracting(ProductoCatalogoDto::nombre)
                                .containsExactly("Cafetera Italiana");
        }

        @Test
        @DisplayName("HU-16: filtra por valoración media mínima y descarta los productos sin valoraciones")
        void filtraPorValoracionMinima() {
                // producto-1: media 4,5 (pasa el mínimo de 4); producto-2: 3,0 (no pasa)
                // producto-3: sin valoraciones
                when(valoracionResumenRepository.resumenDeProducto(ID_P1))
                                .thenReturn(new ResumenValoracionDto(4.5, 10));
                when(valoracionResumenRepository.resumenDeProducto(ID_P2)).thenReturn(new ResumenValoracionDto(3.0, 2));
                when(valoracionResumenRepository.resumenDeProducto(ID_P3))
                                .thenReturn(new ResumenValoracionDto(null, 0));

                FiltroCatalogoDto filtro = new FiltroCatalogoDto(null, null, null, null, 4, null, false);

                assertThat(busqueda.buscar(ID_CLIENTE, filtro))
                                .extracting(ProductoCatalogoDto::nombre)
                                .containsExactly("Cafetera Italiana");
        }

        @Test
        @DisplayName("HU-16: muestra únicamente los favoritos del cliente")
        void filtraPorFavoritos() {
                ListaProductos favoritos = new ListaProductos(ID_CLIENTE, "Favoritos", true);
                favoritos.anadirProducto(ID_P2.toHexString());
                when(listaProductosRepository.findByUsuarioIdAndEsFavoritosTrue(ID_CLIENTE))
                                .thenReturn(Optional.of(favoritos));

                FiltroCatalogoDto filtro = new FiltroCatalogoDto(null, null, null, null, null, null, true);

                assertThat(busqueda.buscar(ID_CLIENTE, filtro))
                                .extracting(ProductoCatalogoDto::nombre)
                                .containsExactly("Café molido natural");
        }

        @Test
        @DisplayName("HU-16: con el filtro de favoritos activo y sin lista de favoritos, no muestra ninguno")
        void sinListaDeFavoritosNoMuestraNada() {
                when(listaProductosRepository.findByUsuarioIdAndEsFavoritosTrue(ID_CLIENTE))
                                .thenReturn(Optional.empty());

                FiltroCatalogoDto filtro = new FiltroCatalogoDto(null, null, null, null, null, null, true);

                assertThat(busqueda.buscar(ID_CLIENTE, filtro)).isEmpty();
        }

        @Test
        @DisplayName("HU-16: combina varios filtros (categoría Hogar + precio máximo)")
        void combinaVariosFiltros() {
                FiltroCatalogoDto filtro = new FiltroCatalogoDto(
                                null, "Hogar", null, new BigDecimal("10.00"), null, null, false);

                assertThat(busqueda.buscar(ID_CLIENTE, filtro))
                                .extracting(ProductoCatalogoDto::nombre)
                                .containsExactly("Taza de cerámica");
        }

        @Test
        @DisplayName("HU-16: si ningún producto cumple los criterios, devuelve una lista vacía")
        void sinCoincidenciasDevuelveVacio() {
                FiltroCatalogoDto filtro = new FiltroCatalogoDto("inexistente", null, null, null, null, null, false);

                assertThat(busqueda.buscar(ID_CLIENTE, filtro)).isEmpty();
        }
}
