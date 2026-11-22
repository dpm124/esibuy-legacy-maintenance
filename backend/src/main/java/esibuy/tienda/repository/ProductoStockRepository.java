package esibuy.tienda.repository;

import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.AggregationUpdate;
import org.springframework.data.mongodb.core.aggregation.ArithmeticOperators;
import org.springframework.data.mongodb.core.aggregation.ComparisonOperators;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

import esibuy.tienda.model.Producto;

/*
Descuenta y repone el stock con operaciones atómicas de MongoDB. Se hace así, y no leyendo el
producto y guardándolo después, para que dos pagos simultáneos no vendan la misma unidad dos veces.
Al agotarlo, el descuento también marca el producto como no disponible en esa misma operación.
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
     * Cómo: Un updateFirst atómico que solo actúa si el producto está disponible y tiene stock suficiente.
     *     Descuenta y recalcula disponible en el mismo pipeline, para desactivarlo al llegar a cero.
     *     Devuelve false si no pudo descontar.
     */
    public boolean descontar(ObjectId productoId, int cantidad) {
        Query consulta = Query.query(Criteria.where(CAMPO_ID).is(productoId)
                .and(CAMPO_STOCK).gte(cantidad)
                .and(CAMPO_DISPONIBLE).is(true));
        AggregationUpdate cambio = AggregationUpdate.update()
                .set(CAMPO_STOCK).toValue(ArithmeticOperators.valueOf(CAMPO_STOCK).subtract(cantidad))
                .set(CAMPO_DISPONIBLE).toValue(
                        ComparisonOperators.valueOf(CAMPO_STOCK).greaterThanValue(0));

        return mongoTemplate.updateFirst(consulta, cambio, Producto.class).getModifiedCount() > 0;
    }

    /**
     * Qué: Revierte una reserva de stock al fallar el pago de una de las líneas del pedido.
     * Para qué: Recuperar tanto las unidades como la disponibilidad que tenía el producto antes
     *     de iniciar el pago.
     * Cómo: Incrementa stock y restaura disponible en una única actualización atómica.
     */
    public void revertirDescuento(ObjectId productoId, int cantidad) {
        Query consulta = Query.query(Criteria.where(CAMPO_ID).is(productoId));
        Update cambio = new Update()
                .inc(CAMPO_STOCK, cantidad)
                .set(CAMPO_DISPONIBLE, true);

        mongoTemplate.updateFirst(consulta, cambio, Producto.class);
    }

    /**
     * Qué: Devuelve unidades al stock de un producto.
     * Para qué: Recuperar el stock cuando se cancela un pedido ya pagado (HU-44).
     * Cómo: Un updateFirst que incrementa el stock con $inc.
     */
    public void reponer(ObjectId productoId, int cantidad) {
        Query consulta = Query.query(Criteria.where(CAMPO_ID).is(productoId));

        mongoTemplate.updateFirst(consulta, new Update().inc(CAMPO_STOCK, cantidad), Producto.class);
    }
}