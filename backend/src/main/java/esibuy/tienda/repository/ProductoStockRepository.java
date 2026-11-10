package esibuy.tienda.repository;

import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

import esibuy.tienda.model.Producto;

/*
Descuenta y repone el stock con una única operación atómica de MongoDB. Se hace así, y no leyendo
el producto y guardándolo después, para que dos pagos simultáneos no vendan la misma unidad dos veces.
Lo usan el pago (HU-41), que descuenta, y la cancelación (HU-44), que repone.
*/
@Repository
public class ProductoStockRepository {

    private static final String CAMPO_ID = "_id";
    private static final String CAMPO_STOCK = "stock";
    private static final String CAMPO_DISPONIBLE = "disponible";

    private final MongoTemplate mongoTemplate;

    public ProductoStockRepository(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    /**
     * Qué: Descuenta unidades del stock de un producto.
     * Para qué: Reservar lo que compra el cliente al pagar sin vender dos veces la misma unidad (HU-41).
     * Cómo: Un updateFirst atómico que solo actúa si el producto está disponible y tiene stock suficiente;
     *     devuelve false si no pudo descontar.
     */
    public boolean descontar(ObjectId productoId, int cantidad) {
        Query consulta = Query.query(Criteria.where(CAMPO_ID).is(productoId)
                .and(CAMPO_STOCK).gte(cantidad)
                .and(CAMPO_DISPONIBLE).is(true));
        Update cambio = new Update().inc(CAMPO_STOCK, -cantidad);

        return mongoTemplate.updateFirst(consulta, cambio, Producto.class).getModifiedCount() > 0;
    }

    /**
     * Qué: Devuelve unidades al stock de un producto.
     * Para qué: Recuperar el stock cuando se cancela un pedido ya pagado (HU-44) o falla una reserva (HU-41).
     * Cómo: Un updateFirst que incrementa el stock con $inc.
     */
    public void reponer(ObjectId productoId, int cantidad) {
        Query consulta = Query.query(Criteria.where(CAMPO_ID).is(productoId));

        mongoTemplate.updateFirst(consulta, new Update().inc(CAMPO_STOCK, cantidad), Producto.class);
    }
}