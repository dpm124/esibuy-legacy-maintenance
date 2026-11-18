package esibuy.tienda.service;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

import org.bson.types.ObjectId;
import org.springframework.stereotype.Service;

import esibuy.tienda.dto.ProductoValoradoDto;
import esibuy.tienda.dto.ResumenValoracionDto;
import esibuy.tienda.dto.ValoracionesVendedorDto;
import esibuy.tienda.mapper.ConversorObjectId;
import esibuy.tienda.model.Producto;
import esibuy.tienda.repository.ProductoRepository;
import esibuy.tienda.repository.ValoracionResumenRepository;

/*
Valoraciones de la tienda de un vendedor (PBI 286): su nota media y los diez productos mejor y peor
valorados. Las medias se calculan en MongoDB con agregaciones, sin traer las valoraciones a memoria.
Solo cuentan los productos con alguna valoración. En los empates manda el producto con más valoraciones,
porque su media es más fiable, y después el nombre para que el orden sea siempre el mismo.
*/
@Service
public class ValoracionVendedorService {

    static final int TAMANO_RANKING = 10;

    private static final Comparator<ProductoValoradoDto> DESEMPATE =
            Comparator.comparingLong(ProductoValoradoDto::total).reversed()
                    .thenComparing(ProductoValoradoDto::nombre, String.CASE_INSENSITIVE_ORDER);

    private static final Comparator<ProductoValoradoDto> MEJOR_PRIMERO =
            Comparator.comparingDouble(ProductoValoradoDto::media).reversed().thenComparing(DESEMPATE);

    private static final Comparator<ProductoValoradoDto> PEOR_PRIMERO =
            Comparator.comparingDouble(ProductoValoradoDto::media).thenComparing(DESEMPATE);

    private final ProductoRepository productoRepository;
    private final ValoracionResumenRepository valoracionResumenRepository;

    public ValoracionVendedorService(
            ProductoRepository productoRepository,
            ValoracionResumenRepository valoracionResumenRepository) {
        this.productoRepository = productoRepository;
        this.valoracionResumenRepository = valoracionResumenRepository;
    }

    /**
     * Qué: Obtiene la nota media de un vendedor y sus productos mejor y peor valorados.
     * Para qué: Que el vendedor vea cómo valoran los clientes su tienda (PBI 286).
     * Cómo: Busca los productos del vendedor, calcula la media global de todas sus valoraciones y la media
     *     de cada producto, y devuelve los diez primeros por cada extremo. Sin productos o sin valoraciones
     *     devuelve nota media null y rankings vacíos.
     */
    public ValoracionesVendedorDto obtenerValoraciones(String idVendedor) {
        List<Producto> productos = productoRepository.findByVendedorId(ConversorObjectId.aObjectId(idVendedor));
        if (productos.isEmpty()) {
            return sinValoraciones();
        }

        List<ObjectId> idsProductos = productos.stream().map(Producto::getId).toList();
        ResumenValoracionDto global = valoracionResumenRepository.resumenGlobalDeProductos(idsProductos);
        if (global.total() == 0) {
            return sinValoraciones();
        }

        Map<ObjectId, ResumenValoracionDto> resumenes = valoracionResumenRepository.resumenDeProductos(idsProductos);
        List<ProductoValoradoDto> valorados = productos.stream()
                .filter(producto -> resumenes.containsKey(producto.getId()))
                .map(producto -> aProductoValorado(producto, resumenes.get(producto.getId())))
                .toList();

        return new ValoracionesVendedorDto(
                global.media(),
                global.total(),
                ranking(valorados, MEJOR_PRIMERO),
                ranking(valorados, PEOR_PRIMERO));
    }

    /**
     * Qué: Crea la respuesta de un vendedor sin ninguna valoración.
     * Para qué: Que la pantalla muestre un estado vacío en lugar de un error.
     * Cómo: Nota media null, total 0 y rankings vacíos.
     */
    private static ValoracionesVendedorDto sinValoraciones() {
        return new ValoracionesVendedorDto(null, 0, List.of(), List.of());
    }

    /**
     * Qué: Convierte un producto y su resumen de valoraciones en una fila de ranking.
     * Para qué: Compartir la conversión entre el ranking de mejores y el de peores.
     * Cómo: Copia id, nombre e imagen del producto y la media y el total del resumen.
     */
    private static ProductoValoradoDto aProductoValorado(Producto producto, ResumenValoracionDto resumen) {
        return new ProductoValoradoDto(
                producto.getId().toHexString(),
                producto.getNombre(),
                producto.getImagen(),
                resumen.media(),
                resumen.total());
    }

    /**
     * Qué: Selecciona los primeros productos de una lista según un orden.
     * Para qué: Obtener el Top 10 de mejores o de peores valorados.
     * Cómo: Ordena con el comparador recibido y se queda con TAMANO_RANKING elementos.
     */
    private static List<ProductoValoradoDto> ranking(List<ProductoValoradoDto> valorados, Comparator<ProductoValoradoDto> orden) {
        return valorados.stream().sorted(orden).limit(TAMANO_RANKING).toList();
    }
}