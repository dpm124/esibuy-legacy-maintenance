package esibuy.identidad.repository;

import java.util.List;
import java.util.Objects;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

/**
 * HU-08 y HU-09: lee de la colección "pedidos" las direcciones de envío de los pedidos de un cliente que están
 * pagados pero todavía no han finalizado. Esas direcciones no se pueden modificar ni eliminar.
 *
 * Qué: devuelve la copia de la dirección de envío ("direccionEnvio") de cada pedido PAGADO o TRAMITADO
 * (tramitado = enviado) del cliente.
 * Para qué: DireccionService compara esas copias con las direcciones guardadas del cliente y no deja cambiar
 * ni borrar las que coinciden. Un pedido EN_PROCESO (aún no pagado), FINALIZADO o CANCELADO no bloquea nada.
 * Cómo: con MongoTemplate y los nombres de la colección y de los campos como constantes, igual que hace
 * DatosClienteRepository (HU-40/41) con las direcciones. Así esta parte no depende de las clases Pedido o
 * EstadoPedido, que son de otra HU: si cambian sus nombres, solo hay que tocar las constantes de aquí.
 *
 * Cada pedido guarda una COPIA de la dirección elegida al confirmarlo (sin su id), por eso la comparación se
 * hace por sus datos y su fecha de creación, que la copia conserva (ver DireccionService.estaEnPedido).
 */
@Repository
public class DireccionEnPedidoRepository {

    private static final String COLECCION_PEDIDOS = "pedidos";
    private static final String CAMPO_CLIENTE_ID = "clienteId";
    private static final String CAMPO_ESTADO = "estado";
    private static final String CAMPO_DIRECCION_ENVIO = "direccionEnvio";
    /** Pedido pagado que todavía no ha llegado al cliente: PAGADO y TRAMITADO (enviado). */
    private static final List<String> ESTADOS_SIN_FINALIZAR = List.of("PAGADO", "TRAMITADO");

    private final MongoTemplate mongoTemplate;

    /**
     * Spring llama a este constructor y le pasa el MongoTemplate (inyección de dependencias).
     *
     * @param mongoTemplate acceso genérico a MongoDB
     */
    public DireccionEnPedidoRepository(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    /**
     * Devuelve las direcciones de envío de los pedidos pagados y sin finalizar del cliente.
     *
     * @param usuarioId id del usuario cliente (el de la sesión)
     * @return las copias de esas direcciones (lista vacía si no tiene ningún pedido así)
     */
    public List<Document> direccionesDePedidosSinFinalizar(String usuarioId) {
        Query consulta = Query.query(Criteria.where(CAMPO_CLIENTE_ID).in(idsDelCliente(usuarioId))
                .and(CAMPO_ESTADO).in(ESTADOS_SIN_FINALIZAR));
        return mongoTemplate.find(consulta, Document.class, COLECCION_PEDIDOS).stream()
                .map(pedido -> pedido.get(CAMPO_DIRECCION_ENVIO, Document.class))
                .filter(Objects::nonNull)
                .toList();
    }

    /**
     * Qué: el id del cliente en las dos formas en que puede estar guardado.
     * Por qué: los pedidos guardan el cliente como ObjectId y otras colecciones como texto; buscar por las dos
     * evita depender de cómo se guardó (DatosClienteRepository hace lo mismo).
     *
     * @param usuarioId id del usuario en texto
     * @return el id como ObjectId (si es válido) y como texto
     */
    private static List<Object> idsDelCliente(String usuarioId) {
        return ObjectId.isValid(usuarioId) ? List.of(new ObjectId(usuarioId), usuarioId) : List.of(usuarioId);
    }
}
