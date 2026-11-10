package esibuy.tienda.service;

import org.bson.types.ObjectId;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import esibuy.exception.RecursoNoEncontradoException;
import esibuy.tienda.dto.PedidoRespuestaDto;
import esibuy.tienda.mapper.ConversorObjectId;
import esibuy.tienda.mapper.PedidoMapper;
import esibuy.tienda.model.EstadoPedido;
import esibuy.tienda.model.Pedido;
import esibuy.tienda.repository.PedidoEstadoRepository;
import esibuy.tienda.repository.PedidoRepository;

/*
Confirmación de recepción de un pedido por parte del cliente (HU-45). Solo se puede confirmar un
pedido TRAMITADO, y el cambio a FINALIZADO es atómico para que no se pueda confirmar dos veces.
Un pedido finalizado entra en el historial del cliente (HU-42) y del vendedor (HU-43).
*/
@Service
public class RecepcionPedidoService {

    private static final String MENSAJE_PEDIDO_NO_ENCONTRADO = "El pedido no existe";
    private static final String MENSAJE_AUN_NO_TRAMITADO = "El vendedor todavía no ha tramitado el pedido";
    private static final String MENSAJE_YA_FINALIZADO = "La recepción de este pedido ya está confirmada";
    private static final String MENSAJE_NO_CONFIRMABLE = "El pedido ya no admite confirmar la recepción";

    private final PedidoRepository pedidoRepository;
    private final PedidoEstadoRepository pedidoEstadoRepository;

    public RecepcionPedidoService(PedidoRepository pedidoRepository, PedidoEstadoRepository pedidoEstadoRepository) {
        this.pedidoRepository = pedidoRepository;
        this.pedidoEstadoRepository = pedidoEstadoRepository;
    }

    /**
     * Qué: Confirma que el cliente ha recibido su pedido.
     * Para qué: Cerrar la compra pasando el pedido de TRAMITADO a FINALIZADO (HU-45).
     * Cómo: Comprueba que el pedido es suyo y está tramitado, lo finaliza de forma atómica y devuelve
     *     el pedido actualizado; si cambió de estado justo antes, lanza un conflicto 409.
     */
    public PedidoRespuestaDto confirmarRecepcion(String idCliente, String idPedido) {
        ObjectId pedidoId = ConversorObjectId.aObjectId(idPedido);
        ObjectId clienteId = ConversorObjectId.aObjectId(idCliente);

        validarConfirmable(buscarPedidoDelCliente(pedidoId, clienteId));
        if (!pedidoEstadoRepository.finalizarSiEstaTramitado(pedidoId, clienteId)) {
            throw crearConflicto(MENSAJE_NO_CONFIRMABLE);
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
     * Qué: Comprueba que el pedido está tramitado.
     * Para qué: Impedir confirmar la recepción de un pedido que aún no ha salido o que ya está cerrado.
     * Cómo: Si no está TRAMITADO, lanza un conflicto 409 con el motivo adecuado a su estado.
     */
    private void validarConfirmable(Pedido pedido) {
        if (pedido.getEstado() != EstadoPedido.TRAMITADO) {
            throw crearConflicto(motivoDeRechazo(pedido.getEstado()));
        }
    }

    /**
     * Qué: Elige el mensaje de rechazo según el estado del pedido.
     * Para qué: Explicar al cliente por qué no puede confirmar la recepción.
     * Cómo: Un switch sobre el estado: ya finalizado, aún sin tramitar o cualquier otro.
     */
    private String motivoDeRechazo(EstadoPedido estado) {
        return switch (estado) {
            case FINALIZADO -> MENSAJE_YA_FINALIZADO;
            case EN_PROCESO, PAGADO -> MENSAJE_AUN_NO_TRAMITADO;
            default -> MENSAJE_NO_CONFIRMABLE;
        };
    }

     /**
     * Qué: Crea la excepción de conflicto con un mensaje.
     * Para qué: Responder 409 de forma uniforme cuando el pedido no admite la operación.
     * Cómo: Devuelve un ResponseStatusException con HttpStatus.CONFLICT.
     */
    private ResponseStatusException crearConflicto(String mensaje) {
        return new ResponseStatusException(HttpStatus.CONFLICT, mensaje);
    }
}