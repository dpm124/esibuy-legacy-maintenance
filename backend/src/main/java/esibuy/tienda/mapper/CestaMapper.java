package esibuy.tienda.mapper;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.bson.types.ObjectId;

import esibuy.tienda.dto.CestaRespuestaDto;
import esibuy.tienda.dto.CestaTiendaDto;
import esibuy.tienda.dto.LineaPedidoDto;
import esibuy.tienda.model.Pedido;

/*
Convierte las cestas del cliente (pedidos EN_PROCESO) en la respuesta que ve el frontend (HU-39).
Se separa del servicio para que CestaService solo decida qué datos buscar y el formato viva aquí.
*/
public final class CestaMapper {

    private static final int SIN_STOCK = 0;
    private static final String TIENDA_DESCONOCIDA = "Tienda desconocida";

    private CestaMapper() {
    }

    /**
     * Qué: Convierte las cestas abiertas del cliente en una respuesta agrupada por tienda.
     * Para qué: Que la pantalla de la cesta muestre un bloque por tienda y el total de artículos.
     * Cómo: Convierte cada cesta con aTienda y suma los artículos de todas ellas.
     */
    public static CestaRespuestaDto aRespuesta(
            List<Pedido> cestas,
            Map<ObjectId, String> nombresTiendas,
            Map<ObjectId, Integer> stockPorProducto,
            Set<ObjectId> productosBloqueadosPorPremium) {
        List<CestaTiendaDto> tiendas = cestas.stream()
                .map(cesta -> aTienda(cesta, nombresTiendas, stockPorProducto, productosBloqueadosPorPremium))
                .toList();
        int numeroArticulos = tiendas.stream().mapToInt(CestaTiendaDto::numeroArticulos).sum();

        return new CestaRespuestaDto(tiendas, numeroArticulos);
    }

    /**
     * Qué: Crea la respuesta de una cesta sin productos.
     * Para qué: Evitar devolver null cuando el cliente no tiene ninguna cesta abierta.
     * Cómo: Lista de tiendas vacía y cero artículos.
     */
    public static CestaRespuestaDto cestaVacia() {
        return new CestaRespuestaDto(List.of(), 0);
    }

    /**
     * Qué: Convierte una cesta en el bloque de una tienda.
     * Para qué: Mostrar el nombre comercial, las líneas con su stock actual y el total de esa tienda.
     * Cómo: Busca el nombre y el stock en los mapas recibidos y usa valores por defecto si faltan.
     */
    private static CestaTiendaDto aTienda(
            Pedido cesta,
            Map<ObjectId, String> nombresTiendas,
            Map<ObjectId, Integer> stockPorProducto,
            Set<ObjectId> productosBloqueadosPorPremium) {
        List<LineaPedidoDto> lineas = cesta.getLineas().stream()
                .map(linea -> PedidoMapper.aLineaCestaDto(
                        linea,
                        stockPorProducto.getOrDefault(linea.getProductoId(), SIN_STOCK),
                        productosBloqueadosPorPremium.contains(linea.getProductoId())))
                .toList();

        return new CestaTiendaDto(
                cesta.getId().toHexString(),
                cesta.getVendedorId().toHexString(),
                nombresTiendas.getOrDefault(cesta.getVendedorId(), TIENDA_DESCONOCIDA),
                lineas,
                cesta.getTotal(),
                lineas.stream().mapToInt(LineaPedidoDto::cantidad).sum());
    }
}