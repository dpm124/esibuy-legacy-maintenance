package esibuy.tienda.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.bson.types.ObjectId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import esibuy.tienda.dto.ProductoValoradoDto;
import esibuy.tienda.dto.ResumenValoracionDto;
import esibuy.tienda.dto.ValoracionesVendedorDto;
import esibuy.tienda.model.Producto;
import esibuy.tienda.repository.ProductoRepository;
import esibuy.tienda.repository.ValoracionResumenRepository;

@ExtendWith(MockitoExtension.class)
class ValoracionVendedorServiceTest {

    private static final ObjectId ID_VENDEDOR = new ObjectId();
    private static final String ID_VENDEDOR_TEXTO = ID_VENDEDOR.toHexString();

    @Mock
    private ProductoRepository productoRepository;

    @Mock
    private ValoracionResumenRepository valoracionResumenRepository;

    @InjectMocks
    private ValoracionVendedorService valoracionVendedorService;

    private final Map<ObjectId, ResumenValoracionDto> resumenes = new HashMap<>();

    private Producto producto(String nombre, Double media, long total) {
        Producto producto = new Producto();
        producto.setId(new ObjectId());
        producto.setVendedorId(ID_VENDEDOR);
        producto.setNombre(nombre);
        producto.setImagen("/imagenes/productos/producto.jpg");
        if (media != null) {
            resumenes.put(producto.getId(), new ResumenValoracionDto(media, total));
        }
        return producto;
    }

    private void vendedorConProductos(List<Producto> productos, ResumenValoracionDto global) {
        List<ObjectId> ids = productos.stream().map(Producto::getId).toList();
        when(productoRepository.findByVendedorId(ID_VENDEDOR)).thenReturn(productos);
        when(valoracionResumenRepository.resumenGlobalDeProductos(ids)).thenReturn(global);
        when(valoracionResumenRepository.resumenDeProductos(ids)).thenReturn(resumenes);
    }

    @Test
    @DisplayName("Un vendedor sin productos recibe nota media null y rankings vacíos")
    void vendedorSinProductosDevuelveRespuestaVacia() {
        when(productoRepository.findByVendedorId(ID_VENDEDOR)).thenReturn(List.of());

        ValoracionesVendedorDto resultado = valoracionVendedorService.obtenerValoraciones(ID_VENDEDOR_TEXTO);

        assertThat(resultado.notaMedia()).isNull();
        assertThat(resultado.totalValoraciones()).isZero();
        assertThat(resultado.mejorValorados()).isEmpty();
        assertThat(resultado.peorValorados()).isEmpty();
        verifyNoInteractions(valoracionResumenRepository);
    }

    @Test
    @DisplayName("Si ningún producto tiene valoraciones no se calculan los rankings")
    void productosSinValoracionesDevuelveRespuestaVacia() {
        List<Producto> productos = List.of(producto("Teclado", null, 0), producto("Ratón", null, 0));
        List<ObjectId> ids = productos.stream().map(Producto::getId).toList();
        when(productoRepository.findByVendedorId(ID_VENDEDOR)).thenReturn(productos);
        when(valoracionResumenRepository.resumenGlobalDeProductos(ids)).thenReturn(new ResumenValoracionDto(null, 0));

        ValoracionesVendedorDto resultado = valoracionVendedorService.obtenerValoraciones(ID_VENDEDOR_TEXTO);

        assertThat(resultado.notaMedia()).isNull();
        assertThat(resultado.totalValoraciones()).isZero();
        assertThat(resultado.mejorValorados()).isEmpty();
        assertThat(resultado.peorValorados()).isEmpty();
        verify(valoracionResumenRepository, never()).resumenDeProductos(anyCollection());
    }

    @Test
    @DisplayName("La nota media es la de todas las valoraciones, no la media de las medias de cada producto")
    void notaMediaEsLaGlobalDeTodasLasValoraciones() {
        // 1 valoración de 5 estrellas y 3 de 3 estrellas: media global 3,5 (la media de medias daría 4,0).
        List<Producto> productos = List.of(producto("Teclado", 5.0, 1), producto("Ratón", 3.0, 3));
        vendedorConProductos(productos, new ResumenValoracionDto(3.5, 4));

        ValoracionesVendedorDto resultado = valoracionVendedorService.obtenerValoraciones(ID_VENDEDOR_TEXTO);

        assertThat(resultado.notaMedia()).isEqualTo(3.5);
        assertThat(resultado.totalValoraciones()).isEqualTo(4);
    }

    @Test
    @DisplayName("Los rankings se ordenan por media y desempatan por número de valoraciones y por nombre")
    void rankingsOrdenadosConDesempate() {
        List<Producto> productos = List.of(
                producto("Auriculares", 4.5, 10),
                producto("Teclado", 4.5, 20),
                producto("Ratón", 3.0, 5),
                producto("Alfombrilla", 3.0, 5));
        vendedorConProductos(productos, new ResumenValoracionDto(3.9, 40));

        ValoracionesVendedorDto resultado = valoracionVendedorService.obtenerValoraciones(ID_VENDEDOR_TEXTO);

        assertThat(resultado.mejorValorados()).extracting(ProductoValoradoDto::nombre)
                .containsExactly("Teclado", "Auriculares", "Alfombrilla", "Ratón");
        assertThat(resultado.peorValorados()).extracting(ProductoValoradoDto::nombre)
                .containsExactly("Alfombrilla", "Ratón", "Teclado", "Auriculares");
    }

    @Test
    @DisplayName("Cada ranking se limita a diez productos")
    void cadaRankingSeLimitaADiezProductos() {
        List<Producto> productos = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            productos.add(producto("Producto " + i, 1.0 + i * 0.3, 1));
        }
        vendedorConProductos(productos, new ResumenValoracionDto(2.7, 12));

        ValoracionesVendedorDto resultado = valoracionVendedorService.obtenerValoraciones(ID_VENDEDOR_TEXTO);

        assertThat(resultado.mejorValorados()).hasSize(10);
        assertThat(resultado.mejorValorados()).extracting(ProductoValoradoDto::nombre)
                .startsWith("Producto 11")
                .doesNotContain("Producto 0", "Producto 1");
        assertThat(resultado.peorValorados()).hasSize(10);
        assertThat(resultado.peorValorados()).extracting(ProductoValoradoDto::nombre)
                .startsWith("Producto 0")
                .doesNotContain("Producto 10", "Producto 11");
    }

    @Test
    @DisplayName("Los productos sin valoraciones no aparecen en los rankings")
    void productosSinValoracionesNoApareceEnLosRankings() {
        List<Producto> productos = List.of(producto("Teclado", 4.0, 2), producto("Ratón", null, 0));
        vendedorConProductos(productos, new ResumenValoracionDto(4.0, 2));

        ValoracionesVendedorDto resultado = valoracionVendedorService.obtenerValoraciones(ID_VENDEDOR_TEXTO);

        assertThat(resultado.mejorValorados()).extracting(ProductoValoradoDto::nombre).containsExactly("Teclado");
        assertThat(resultado.peorValorados()).extracting(ProductoValoradoDto::nombre).containsExactly("Teclado");
    }

    @Test
    @DisplayName("Un identificador de vendedor no válido responde 400 sin consultar nada")
    void identificadorNoValidoResponde400() {
        assertThatThrownBy(() -> valoracionVendedorService.obtenerValoraciones("no-es-un-id"))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));

        verifyNoInteractions(productoRepository, valoracionResumenRepository);
    }
}