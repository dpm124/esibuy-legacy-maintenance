package esibuy.tienda.repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

import esibuy.tienda.model.EstadoPedido;
import esibuy.tienda.model.LineaPedido;
import esibuy.tienda.model.Pedido;

/*
Cambia el estado de un pedido con una única operación atómica de MongoDB que comprueba a la vez
el estado de origen. Se hace así, y no leyendo el pedido y guardándolo después, para que una
cancelación del cliente y una tramitación del vendedor simultáneas no se pisen.
Lo usan la cancelación (HU-44), la tramitación (HU-46) y la confirmación de recepción (HU-45).
*/
@Repository
public class PedidoEstadoRepository {

    private static final String CAMPO_ID = "_id";
    private static final String CAMPO_CLIENTE_ID = "clienteId";
    private static final String CAMPO_VENDEDOR_ID = "vendedorId";
    private static final String CAMPO_ESTADO = "estado";
    private static final String CAMPO_FECHA_TRAMITACION = "fechaTramitacion";
    private static final String CAMPO_FECHA_CANCELACION = "fechaCancelacion";
    private static final String CAMPO_FECHA_FINALIZACION = "fechaFinalizacion";

    private final MongoTemplate mongoTemplate;

    public PedidoEstadoRepository(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    /**
     * Reclama el pago de un pedido solo si continúa pendiente y pertenece al cliente autenticado.
     * La comprobación, el cambio a PAGADO y la actualización final de líneas y total ocurren en una única operación atómica.
     */
    public Optional<Pedido> marcarComoPagadoSiEstaEnProceso(
            ObjectId pedidoId, ObjectId clienteId, List<LineaPedido> lineas, BigDecimal total) {
        Query consulta = Query.query(Criteria.where(CAMPO_ID).is(pedidoId)
                .and(CAMPO_CLIENTE_ID).is(clienteId)
                .and(CAMPO_ESTADO).is(EstadoPedido.EN_PROCESO.name()));
        Update cambio = new Update()
                .set(CAMPO_ESTADO, EstadoPedido.PAGADO.name())
                .set("fechaPago", Instant.now())
                .set("lineas", lineas)
                .set("total", total);

        return Optional.ofNullable(mongoTemplate.findAndModify(
                consulta, cambio, FindAndModifyOptions.options().returnNew(true), Pedido.class));
    }

    /**
     * Libera la reclamación del pago cuando no se pudo reservar todo el inventario.
     */
    public boolean devolverAProcesoSiSiguePagado(ObjectId pedidoId, ObjectId clienteId) {
        Query consulta = Query.query(Criteria.where(CAMPO_ID).is(pedidoId)
                .and(CAMPO_CLIENTE_ID).is(clienteId)
                .and(CAMPO_ESTADO).is(EstadoPedido.PAGADO.name()));
        Update cambio = new Update()
                .set(CAMPO_ESTADO, EstadoPedido.EN_PROCESO.name())
                .unset("fechaPago");

        return mongoTemplate.updateFirst(consulta, cambio, Pedido.class).getModifiedCount() > 0;
    }

    /**
     * Qué: Cancela el pedido de un cliente si está PAGADO.
     * Para qué: Que una cancelación y una tramitación simultáneas no se pisen (HU-44).
     * Cómo: Un findAndModify atómico que filtra por pedido, cliente y estado y devuelve el pedido tal
     *     y como estaba antes del cambio, o vacío si ya no se podía cancelar.
     */
    public Optional<Pedido> cancelarSiEsCancelable(ObjectId pedidoId, ObjectId clienteId) {
        Query consulta = Query.query(Criteria.where(CAMPO_ID).is(pedidoId)
                .and(CAMPO_CLIENTE_ID).is(clienteId)
                .and(CAMPO_ESTADO).is(EstadoPedido.PAGADO.name()));
        Update cambio = new Update()
                .set(CAMPO_ESTADO, EstadoPedido.CANCELADO.name())
                .set(CAMPO_FECHA_CANCELACION, Instant.now());

        return Optional.ofNullable(mongoTemplate.findAndModify(
                consulta, cambio, FindAndModifyOptions.options().returnNew(false), Pedido.class));
    }

    /**
     * Qué: Pasa un pedido de PAGADO a TRAMITADO si es de ese vendedor.
     * Para qué: Que el vendedor tramite un pedido sin pisar una cancelación del cliente (HU-46).
     * Cómo: Un updateFirst atómico que filtra por pedido, vendedor y estado; devuelve false si no
     *     modificó nada, por ejemplo porque el cliente lo canceló antes.
     */
    public boolean tramitarSiEstaPagado(ObjectId pedidoId, ObjectId vendedorId) {
        Query consulta = Query.query(Criteria.where(CAMPO_ID).is(pedidoId)
                .and(CAMPO_VENDEDOR_ID).is(vendedorId)
                .and(CAMPO_ESTADO).is(EstadoPedido.PAGADO.name()));
        Update cambio = new Update()
                .set(CAMPO_ESTADO, EstadoPedido.TRAMITADO.name())
                .set(CAMPO_FECHA_TRAMITACION, Instant.now());

        return mongoTemplate.updateFirst(consulta, cambio, Pedido.class).getModifiedCount() > 0;
    }

        /**
     * Qué: Pasa un pedido de TRAMITADO a FINALIZADO si es del cliente.
     * Para qué: Que el cliente confirme la recepción una sola vez y el pedido entre en el historial (HU-45).
     * Cómo: Un updateFirst atómico que filtra por pedido, cliente y estado; devuelve false si ya no
     *     estaba tramitado, por ejemplo porque la recepción ya estaba confirmada.
     */
        public boolean finalizarSiEstaTramitado(ObjectId pedidoId, ObjectId clienteId) {
                Query consulta = Query.query(Criteria.where(CAMPO_ID).is(pedidoId)
                        .and(CAMPO_CLIENTE_ID).is(clienteId)
                        .and(CAMPO_ESTADO).is(EstadoPedido.TRAMITADO.name()));
                Update cambio = new Update()
                        .set(CAMPO_ESTADO, EstadoPedido.FINALIZADO.name())
                        .set(CAMPO_FECHA_FINALIZACION, Instant.now());

                return mongoTemplate.updateFirst(consulta, cambio, Pedido.class).getModifiedCount() > 0;
        }
}