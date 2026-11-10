package esibuy.tienda.service;

import java.util.List;

import org.bson.types.ObjectId;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import esibuy.exception.RecursoNoEncontradoException;
import esibuy.tienda.dto.PedidoVendedorDto;
import esibuy.tienda.mapper.ConversorObjectId;
import esibuy.tienda.mapper.PedidoVendedorMapper;
import esibuy.tienda.model.EstadoPedido;
import esibuy.tienda.model.Pedido;
import esibuy.tienda.repository.PedidoEstadoRepository;
import esibuy.tienda.repository.PedidoRepository;

/*
Pedidos del vendedor: listado de los pagados pendientes de tramitar y su tramitación (HU-46), e
historial de los finalizados (HU-43). Un vendedor solo ve y tramita los pedidos de su tienda, y la
tramitación es atómica para no pisar una cancelación del cliente.
*/
@Service
public class PedidoVendedorService {

    private static final String MENSAJE_PEDIDO_NO_ENCONTRADO = "El pedido no existe";
    private static final String MENSAJE_NO_TRAMITABLE =
            "El pedido ya no está pendiente de tramitar; puede que el cliente lo haya cancelado";

    private final PedidoRepository pedidoRepository;
    private final PedidoEstadoRepository pedidoEstadoRepository;

    public PedidoVendedorService(PedidoRepository pedidoRepository, PedidoEstadoRepository pedidoEstadoRepository) {
        this.pedidoRepository = pedidoRepository;
        this.pedidoEstadoRepository = pedidoEstadoRepository;
    }

    /**
     * Qué: Lista los pedidos pagados de la tienda que faltan por tramitar.
     * Para qué: Mostrar al vendedor su trabajo pendiente, atendiendo antes a los pagados hace más tiempo (HU-46).
     * Cómo: Busca los pedidos PAGADO del vendedor ordenados por fecha de pago y los convierte a su vista.
     */
    public List<PedidoVendedorDto> listarPedidosPendientes(String idVendedor) {
        return aVistas(pedidoRepository.findByVendedorIdAndEstadoOrderByFechaPagoAsc(
                ConversorObjectId.aObjectId(idVendedor), EstadoPedido.PAGADO));
    }

    /**
     * Qué: Lista los pedidos pagados de la tienda que faltan por tramitar.
     * Para qué: Mostrar al vendedor su trabajo pendiente, atendiendo antes a los pagados hace más tiempo (HU-46).
     * Cómo: Busca los pedidos PAGADO del vendedor ordenados por fecha de pago y los convierte a su vista.
     */
    public List<PedidoVendedorDto> listarHistorial(String idVendedor) {
        return aVistas(pedidoRepository.findByVendedorIdAndEstadoOrderByFechaFinalizacionDesc(
                ConversorObjectId.aObjectId(idVendedor), EstadoPedido.FINALIZADO));
    }

    /**
     * Qué: Tramita un pedido pagado de la tienda.
     * Para qué: Avisar de que el pedido sale hacia el cliente, que desde entonces no podrá cancelarlo (HU-46).
     * Cómo: Comprueba que el pedido es del vendedor y lo pasa a TRAMITADO de forma atómica; si ya no
     *     estaba pagado lanza un conflicto 409.
     */
    public void tramitarPedido(String idVendedor, String idPedido) {
        ObjectId vendedorId = ConversorObjectId.aObjectId(idVendedor);
        ObjectId pedidoId = ConversorObjectId.aObjectId(idPedido);

        validarQueElPedidoEsDelVendedor(pedidoId, vendedorId);
        if (!pedidoEstadoRepository.tramitarSiEstaPagado(pedidoId, vendedorId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, MENSAJE_NO_TRAMITABLE);
        }
    }

    /**
     * Qué: Convierte una lista de pedidos a la vista del vendedor.
     * Para qué: Compartir la conversión entre el listado de pendientes y el historial.
     * Cómo: Aplica PedidoVendedorMapper a cada pedido.
     */
    private List<PedidoVendedorDto> aVistas(List<Pedido> pedidos) {
        return pedidos.stream()
                .map(PedidoVendedorMapper::aVistaDelVendedor)
                .toList();
    }

    /**
     * Qué: Comprueba que el pedido pertenece a la tienda del vendedor.
     * Para qué: Que un vendedor no pueda tramitar ni descubrir pedidos de otra tienda.
     * Cómo: Un pedido ajeno o inexistente se trata igual y lanza RecursoNoEncontradoException.
     */
    private void validarQueElPedidoEsDelVendedor(ObjectId pedidoId, ObjectId vendedorId) {
        boolean esDelVendedor = pedidoRepository.findById(pedidoId)
                .map(pedido -> vendedorId.equals(pedido.getVendedorId()))
                .orElse(false);

        if (!esDelVendedor) {
            throw new RecursoNoEncontradoException(MENSAJE_PEDIDO_NO_ENCONTRADO);
        }
    }
}