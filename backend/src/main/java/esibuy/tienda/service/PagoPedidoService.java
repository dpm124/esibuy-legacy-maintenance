package esibuy.tienda.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import esibuy.exception.RecursoNoEncontradoException;
import esibuy.tienda.dto.PedidoRespuestaDto;
import esibuy.tienda.mapper.ConversorObjectId;
import esibuy.tienda.mapper.PedidoMapper;
import esibuy.tienda.model.EstadoPedido;
import esibuy.tienda.model.LineaPedido;
import esibuy.tienda.model.Pedido;
import esibuy.tienda.repository.PedidoRepository;
import esibuy.tienda.repository.ProductoStockRepository;

/*
Pago de pedidos (HU-41). El pago es simulado y siempre se aprueba. Al pagar se reserva el stock de
cada producto con una operación atómica: si falta stock de alguno, se devuelve lo ya reservado y el
pedido sigue sin pagar.
*/
@Service
public class PagoPedidoService {

    private static final String MENSAJE_PEDIDO_NO_ENCONTRADO = "El pedido no existe";
    private static final String MENSAJE_PEDIDO_NO_PAGABLE = "El pedido ya no admite pago";
    private static final String MENSAJE_PEDIDO_SIN_PRODUCTOS = "El pedido no tiene productos";
    private static final String MENSAJE_SIN_DATOS_ENTREGA = "Confirma antes la dirección y el método de pago";
    private static final String MENSAJE_STOCK_INSUFICIENTE = "Ya no queda stock suficiente de: ";

    private final PedidoRepository pedidoRepository;
    private final ProductoStockRepository productoStockRepository;

    /**
     * Qué: Paga un pedido del cliente.
     * Para qué: Completar la compra y dejar el pedido pendiente de tramitar por el vendedor (HU-41).
     * Cómo: Valida que se puede pagar, reserva el stock, lo marca como PAGADO y lo guarda. El pago es
     *     simulado y siempre se aprueba, así que solo falla si ya no queda stock.
     */
    public PagoPedidoService(PedidoRepository pedidoRepository, ProductoStockRepository productoStockRepository) {
        this.pedidoRepository = pedidoRepository;
        this.productoStockRepository = productoStockRepository;
    }

    /**
     * Qué: Busca el pedido del cliente y comprueba que se puede pagar.
     * Para qué: No pagar pedidos ajenos, inexistentes o en un estado que no lo permite.
     * Cómo: Lo busca por id y cliente y delega la comprobación del estado en validarPagable.
     */
    public PedidoRespuestaDto pagarPedido(String idCliente, String idPedido) {
        Pedido pedido = buscarPedidoPagable(idCliente, idPedido);

        reservarStock(pedido.getLineas());
        pedido.marcarComoPagado();

        return PedidoMapper.aRespuesta(pedidoRepository.save(pedido));
    }

    /**
     * Qué: Comprueba las condiciones para pagar un pedido.
     * Para qué: Evitar pagos dobles, pedidos vacíos y pedidos sin dirección ni método de pago.
     * Cómo: Lanza un conflicto 409 si no está EN_PROCESO, si no tiene líneas o si faltan los datos de entrega.
     */
    private Pedido buscarPedidoPagable(String idCliente, String idPedido) {
        Pedido pedido = pedidoRepository
                .findByIdAndClienteId(ConversorObjectId.aObjectId(idPedido), ConversorObjectId.aObjectId(idCliente))
                .orElseThrow(() -> new RecursoNoEncontradoException(MENSAJE_PEDIDO_NO_ENCONTRADO));

        validarPagable(pedido);

        return pedido;
    }

    /**
     * Qué: Comprueba que el pedido todavía se puede pagar.
     * Para qué: Dar un mensaje claro cuando el pedido ya no admite pago.
     * Cómo: Comprueba que el estado es EN_PROCESO, que tiene líneas y que tiene dirección y método de pago.
     *     Lanza un conflicto 409 con un mensaje distinto para cada caso.
     */
    private void validarPagable(Pedido pedido) {
        if (pedido.getEstado() != EstadoPedido.EN_PROCESO) {
            throw crearConflicto(MENSAJE_PEDIDO_NO_PAGABLE);
        }

        if (pedido.getLineas().isEmpty()) {
            throw crearConflicto(MENSAJE_PEDIDO_SIN_PRODUCTOS);
        }

        if (!pedido.tieneDatosDeEntrega()) {
            throw crearConflicto(MENSAJE_SIN_DATOS_ENTREGA);
        }
    }

    /**
     * Qué: Reserva el stock de cada línea del pedido.
     * Para qué: Que el pedido quede pagado y los productos no puedan comprarse por otros clientes.
     * Cómo: Descuenta la cantidad de cada línea con ProductoStockRepository. 
     * Si falta stock de alguna, repone lo ya reservado y lanza un conflicto 409 con el nombre del producto.
     */
    private void reservarStock(List<LineaPedido> lineas) {
        List<LineaPedido> reservadas = new ArrayList<>();

        for (LineaPedido linea : lineas) {
            if (!productoStockRepository.descontar(linea.getProductoId(), linea.getCantidad())) {
                reponerStock(reservadas);
                throw crearConflicto(MENSAJE_STOCK_INSUFICIENTE + linea.getNombre());
            }
            reservadas.add(linea);
        }
    }

    /**
     * Qué: Devuelve al stock las unidades que ya se habían reservado.
     * Para qué: Deshacer una reserva parcial cuando falta stock de otro producto del pedido.
     * Cómo: Revierte stock y disponibilidad de cada línea con ProductoStockRepository.
     */
    private void reponerStock(List<LineaPedido> lineas) {
        lineas.forEach(linea ->
                productoStockRepository.revertirDescuento(linea.getProductoId(), linea.getCantidad()));
    }

    /**
     * Qué: Crea la excepción de conflicto con un mensaje.
     * Para qué: Responder 409 de forma uniforme cuando el pedido no se puede pagar.
     * Cómo: Devuelve un ResponseStatusException con HttpStatus.CONFLICT.
     */
    private ResponseStatusException crearConflicto(String mensaje) {
        return new ResponseStatusException(HttpStatus.CONFLICT, mensaje);
    }
}