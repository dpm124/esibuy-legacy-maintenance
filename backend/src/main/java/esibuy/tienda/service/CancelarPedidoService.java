package esibuy.tienda.service;

import java.util.List;

import org.bson.types.ObjectId;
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
import esibuy.tienda.repository.PedidoEstadoRepository;
import esibuy.tienda.repository.PedidoRepository;
import esibuy.tienda.repository.ProductoStockRepository;

/*
Cancelación de pedidos por parte del cliente (HU-44). Solo se puede cancelar mientras el vendedor no
lo haya tramitado. El cambio de estado es atómico, y el stock solo se repone si el pedido ya estaba
pagado, porque el stock se descuenta en el pago. Un pedido cancelado pasa al historial (HU-42).
*/
@Service
public class CancelarPedidoService {

    private static final String MENSAJE_PEDIDO_NO_ENCONTRADO = "El pedido no existe";
    private static final String MENSAJE_PEDIDO_TRAMITADO =
            "El pedido ya ha sido tramitado por el vendedor y no se puede cancelar";
    private static final String MENSAJE_NO_CANCELABLE = "El pedido ya no se puede cancelar";
    private static final String MENSAJE_CESTA_NO_CANCELABLE =
        "No se puede cancelar una cesta abierta como si fuera un pedido";

    private final PedidoRepository pedidoRepository;
    private final PedidoEstadoRepository pedidoEstadoRepository;
    private final ProductoStockRepository productoStockRepository;

    public CancelarPedidoService(
            PedidoRepository pedidoRepository,
            PedidoEstadoRepository pedidoEstadoRepository,
            ProductoStockRepository productoStockRepository) {
        this.pedidoRepository = pedidoRepository;
        this.pedidoEstadoRepository = pedidoEstadoRepository;
        this.productoStockRepository = productoStockRepository;
    }

    /**
     * Qué: Cancela un pedido del cliente.
     * Para qué: Permitir que el cliente se arrepienta antes de que el vendedor lo tramite (HU-44).
     * Cómo: Comprueba que el pedido es suyo y cancelable, lo cancela de forma atómica, repone el stock
     *     si ya estaba pagado y devuelve el pedido actualizado.
     */
    public PedidoRespuestaDto cancelarPedido(String idCliente, String idPedido) {
        ObjectId pedidoId = ConversorObjectId.aObjectId(idPedido);
        ObjectId clienteId = ConversorObjectId.aObjectId(idCliente);

        validarCancelable(buscarPedidoDelCliente(pedidoId, clienteId));
        Pedido pedidoAnterior = pedidoEstadoRepository.cancelarSiEsCancelable(pedidoId, clienteId)
                .orElseThrow(() -> crearConflicto(MENSAJE_NO_CANCELABLE));

        // El stock solo se descuenta al pagar, así que solo se repone si el pedido ya estaba pagado
        if (pedidoAnterior.getEstado() == EstadoPedido.PAGADO) {
            reponerStock(pedidoAnterior.getLineas());
        }

        return PedidoMapper.aRespuesta(buscarPedidoDelCliente(pedidoId, clienteId));
    }

    /**
     * Qué: Busca un pedido comprobando que es del cliente.
     * Para qué: Tratar los pedidos ajenos como inexistentes y no revelar su existencia.
     * Cómo: Consulta por id y cliente y lanza RecursoNoEncontradoException si no hay resultado.
     */
    private Pedido buscarPedidoDelCliente(ObjectId pedidoId, ObjectId clienteId) {
        return pedidoRepository.findByIdAndClienteId(pedidoId, clienteId)
                .orElseThrow(() -> new RecursoNoEncontradoException(MENSAJE_PEDIDO_NO_ENCONTRADO));
    }

    /**
     * Qué: Comprueba que el pedido todavía se puede cancelar.
     * Para qué: Dar un mensaje claro cuando el vendedor ya lo ha tramitado o ya no admite cancelación.
     * Cómo: Si no es cancelable, lanza un conflicto 409 con un mensaje distinto para TRAMITADO.
     */
    private void validarCancelable(Pedido pedido) {

        if (pedido.esCesta()) {
            throw crearConflicto(MENSAJE_CESTA_NO_CANCELABLE);
        }

        if (!pedido.esCancelable()) {
            throw crearConflicto(pedido.getEstado() == EstadoPedido.TRAMITADO
                    ? MENSAJE_PEDIDO_TRAMITADO
                    : MENSAJE_NO_CANCELABLE);
        }
    }

    /**
     * Qué: Devuelve al stock las unidades de un pedido cancelado.
     * Para qué: Que los productos vuelvan a poder comprarse por otros clientes.
     * Cómo: Repone la cantidad de cada línea con ProductoStockRepository.
     */
    private void reponerStock(List<LineaPedido> lineas) {
        lineas.forEach(linea -> productoStockRepository.reponer(linea.getProductoId(), linea.getCantidad()));
    }

     /**
     * Qué: Crea la excepción de conflicto con un mensaje.
     * Para qué: Responder 409 de forma uniforme cuando el estado del pedido no permite la operación.
     * Cómo: Devuelve un ResponseStatusException con HttpStatus.CONFLICT.
     */
    private ResponseStatusException crearConflicto(String mensaje) {
        return new ResponseStatusException(HttpStatus.CONFLICT, mensaje);
    }
}