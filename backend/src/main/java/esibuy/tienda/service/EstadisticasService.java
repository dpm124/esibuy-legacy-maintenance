package esibuy.tienda.service;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.bson.types.ObjectId;
import org.springframework.stereotype.Service;

import esibuy.tienda.dto.EstadisticaProductoDto;
import esibuy.tienda.mapper.ConversorObjectId;
import esibuy.tienda.model.EstadoPedido;
import esibuy.tienda.model.LineaPedido;
import esibuy.tienda.model.Producto;
import esibuy.tienda.repository.PedidoRepository;
import esibuy.tienda.repository.ProductoRepository;

@Service
public class EstadisticasService {

    private static final int LIMITE_PRODUCTOS = 10;
    private static final Comparator<ResumenProducto> ORDEN_NOMBRE = Comparator
            .comparing(ResumenProducto::getNombre, String.CASE_INSENSITIVE_ORDER)
            .thenComparing(ResumenProducto::getNombre);
    private static final Comparator<ResumenProducto> ORDEN_MAS_VENDIDOS = Comparator
            .comparingInt(ResumenProducto::getUnidadesVendidas)
            .reversed()
            .thenComparing(ORDEN_NOMBRE);
    private static final Comparator<ResumenProducto> ORDEN_MENOS_VENDIDOS = Comparator
            .comparingInt(ResumenProducto::getUnidadesVendidas)
            .thenComparing(ORDEN_NOMBRE);

    private final PedidoRepository pedidoRepository;
    private final ProductoRepository productoRepository;

    public EstadisticasService(PedidoRepository pedidoRepository, ProductoRepository productoRepository) {
        this.pedidoRepository = pedidoRepository;
        this.productoRepository = productoRepository;
    }

    /**
     * Qué: Obtiene los diez productos más vendidos del vendedor.
     * Para qué: Mostrar su catálogo ordenado por unidades vendidas (HDU 22.1).
     * Cómo: Agrega las ventas de pedidos pagados, tramitados y finalizados y desempata por nombre.
     */
    public List<EstadisticaProductoDto> obtenerMasVendidos(String idVendedor) {
        return obtenerRanking(idVendedor, ORDEN_MAS_VENDIDOS);
    }

    /**
     * Qué: Obtiene los diez productos menos vendidos del vendedor.
     * Para qué: Mostrar también los productos de su catálogo que todavía no han vendido unidades (HDU 22.1).
     * Cómo: Incluye primero todos los productos del catálogo y agrega las ventas de pedidos pagados,
     * tramitados y finalizados.
     */
    public List<EstadisticaProductoDto> obtenerMenosVendidos(String idVendedor) {
        return obtenerRanking(idVendedor, ORDEN_MENOS_VENDIDOS);
    }

    private List<EstadisticaProductoDto> obtenerRanking(
            String idVendedor, Comparator<ResumenProducto> criterioOrden) {
        ObjectId vendedorId = ConversorObjectId.aObjectId(idVendedor);
        Map<ObjectId, ResumenProducto> resumenPorProducto = new HashMap<>();

        productoRepository.findByVendedorId(vendedorId).forEach(producto ->
                resumenPorProducto.put(producto.getId(), new ResumenProducto(producto)));

        pedidoRepository.findByVendedorIdAndEstadoIn(vendedorId,
                List.of(EstadoPedido.PAGADO, EstadoPedido.TRAMITADO, EstadoPedido.FINALIZADO))
                .forEach(pedido -> pedido.getLineas().forEach(linea -> {
                    ResumenProducto resumen = resumenPorProducto.get(linea.getProductoId());
                    if (resumen != null) {
                        resumen.agregarVenta(linea);
                    }
                }));

        return resumenPorProducto.values().stream()
                .sorted(criterioOrden)
                .limit(LIMITE_PRODUCTOS)
                .map(ResumenProducto::aDto)
                .toList();
    }

    private static final class ResumenProducto {

        private final Producto producto;
        private int unidadesVendidas;
        private long importeTotalCentimos;

        private ResumenProducto(Producto producto) {
            this.producto = producto;
        }

        private void agregarVenta(LineaPedido linea) {
            unidadesVendidas = Math.addExact(unidadesVendidas, linea.getCantidad());
            long importeLineaCentimos = linea.calcularSubtotal()
                    .movePointRight(2)
                    .longValueExact();
            importeTotalCentimos = Math.addExact(importeTotalCentimos, importeLineaCentimos);
        }

        private String getNombre() {
            return producto.getNombre();
        }

        private int getUnidadesVendidas() {
            return unidadesVendidas;
        }

        private EstadisticaProductoDto aDto() {
            return new EstadisticaProductoDto(
                    producto.getId().toHexString(),
                    producto.getNombre(),
                    producto.getImagen(),
                    unidadesVendidas,
                    importeTotalCentimos);
        }
    }
}
