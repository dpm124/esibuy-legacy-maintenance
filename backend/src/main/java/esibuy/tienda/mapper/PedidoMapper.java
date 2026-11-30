package esibuy.tienda.mapper;

import java.util.List;
import java.util.function.Predicate;

import org.bson.types.ObjectId;

import esibuy.tienda.dto.LineaPedidoDto;
import esibuy.tienda.dto.PedidoRespuestaDto;
import esibuy.tienda.model.LineaPedido;
import esibuy.tienda.model.MetodoPagoPedido;
import esibuy.tienda.model.Pedido;

/*
Convierte un pedido y sus líneas en las respuestas que ve el cliente (HU-40, HU-41, HU-42, HU-44
y HU-45). Se separa del modelo para que Pedido no conozca el formato de la API.
*/
public final class PedidoMapper {

    private PedidoMapper() {
    }

     /**
     * Qué: Convierte un pedido en su respuesta sin logo de método de pago.
     * Para qué: Responder en el listado y en las operaciones que no necesitan el logo.
     * Cómo: Delega en aRespuestaConLogo con el logo a null.
     */
    public static PedidoRespuestaDto aRespuesta(Pedido pedido) {
        return aRespuestaConLogo(pedido, null);
    }

    /**
     * Convierte un pedido y determina si cada línea ya fue valorada por el cliente.
     */
    public static PedidoRespuestaDto aRespuesta(Pedido pedido, Predicate<ObjectId> productoValorado) {
        return aRespuestaConLogo(pedido, null, productoValorado);
    }

    /**
     * Qué: Convierte un pedido en su respuesta incluyendo el logo del método de pago.
     * Para qué: Que la pantalla de pago (HU-41) enseñe la imagen del método elegido.
     * Cómo: Copia los datos del pedido, describe el método de pago en texto y añade el logo recibido.
     */
    public static PedidoRespuestaDto aRespuestaConLogo(Pedido pedido, String logoMetodoPago) {
        return aRespuestaConLogo(pedido, logoMetodoPago, null);
    }

    /**
     * Convierte un pedido e incluye el estado de valoración cuando se recibe el comprobador.
     */
    public static PedidoRespuestaDto aRespuestaConLogo(
            Pedido pedido, String logoMetodoPago, Predicate<ObjectId> productoValorado) {
        List<LineaPedidoDto> lineas = pedido.getLineas().stream()
                .map(linea -> aLineaDto(linea, null,
                        productoValorado == null ? null : productoValorado.test(linea.getProductoId()),
                        null))
                .toList();

        return new PedidoRespuestaDto(
                pedido.getId().toHexString(),
                pedido.getEstado().name(),
                lineas,
                pedido.getTotal(),
                pedido.getDireccionEnvio(),
                describirMetodoPago(pedido.getMetodoPago()),
                pedido.getFechaCreacion(),
                pedido.getFechaFinalizacion(),
                pedido.getFechaCancelacion(),
                logoMetodoPago);
    }

     /**
     * Qué: Convierte una línea de pedido en su DTO.
     * Para qué: Compartir el formato de línea entre la cesta, el pedido y las vistas del vendedor.
     * Cómo: Copia los campos de la línea, calcula el subtotal y añade el stock solo si se indica.
     */
    public static LineaPedidoDto aLineaDto(LineaPedido linea, Integer stockDisponible) {
        return aLineaDto(linea, stockDisponible, null, null);
    }

    public static LineaPedidoDto aLineaCestaDto(
            LineaPedido linea, Integer stockDisponible, boolean bloqueadoPorPremium) {
        return aLineaDto(linea, stockDisponible, null, bloqueadoPorPremium);
    }

    private static LineaPedidoDto aLineaDto(
            LineaPedido linea, Integer stockDisponible, Boolean yaValorado, Boolean bloqueadoPorPremium) {
        return new LineaPedidoDto(
                linea.getProductoId().toHexString(),
                linea.getNombre(),
                linea.getImagen(),
                linea.getPrecioUnitario(),
                linea.getDescuentoAplicado(),
                linea.getCantidad(),
                stockDisponible,
                linea.calcularSubtotal(),
                yaValorado,
                bloqueadoPorPremium);
    }

    /**
     * Qué: Describe el método de pago del pedido en una frase.
     * Para qué: Mostrar "Visa terminada en 4242" sin exponer el resto de datos del método.
     * Cómo: Devuelve null si el pedido aún no tiene método; si no, usa su método describir().
     */
    private static String describirMetodoPago(MetodoPagoPedido metodoPago) {
        return metodoPago == null ? null : metodoPago.describir();
    }
}