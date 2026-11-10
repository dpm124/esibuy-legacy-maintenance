package esibuy.tienda.mapper;

import java.util.List;

import org.bson.Document;

import esibuy.tienda.dto.LineaPedidoDto;
import esibuy.tienda.dto.PedidoVendedorDto;
import esibuy.tienda.model.Pedido;

/*
Convierte un pedido en la vista que ve el vendedor, tanto en los pedidos por tramitar (HU-46) como
en su historial (HU-43). Es una vista aparte de la del cliente para no darle datos que no necesita.
*/
public final class PedidoVendedorMapper {

    private static final String CAMPO_DESCRIPCION = "descripcion";

    private PedidoVendedorMapper() {
    }

    /**
     * Qué: Convierte un pedido en la vista del vendedor.
     * Para qué: Que prepare el envío viendo productos, total y dirección, pero no el método de pago del cliente.
     * Cómo: Copia productos, total y fechas, y reduce la dirección a su descripción en texto.
     */
    public static PedidoVendedorDto aVistaDelVendedor(Pedido pedido) {
        List<LineaPedidoDto> lineas = pedido.getLineas().stream()
                .map(linea -> PedidoMapper.aLineaDto(linea, null))
                .toList();

        return new PedidoVendedorDto(
                pedido.getId().toHexString(),
                pedido.getFechaPago(),
                pedido.getFechaFinalizacion(),
                lineas,
                pedido.getTotal(),
                describirDireccion(pedido.getDireccionEnvio()));
    }

     /**
     * Qué: Obtiene el texto de la dirección de envío.
     * Para qué: Mostrar al vendedor una sola línea legible en lugar del documento completo.
     * Cómo: Lee el campo "descripcion" que se copió al pedido al confirmarlo; null si no hay dirección.
     */
    private static String describirDireccion(Document direccion) {
        return direccion == null ? null : direccion.getString(CAMPO_DESCRIPCION);
    }
}