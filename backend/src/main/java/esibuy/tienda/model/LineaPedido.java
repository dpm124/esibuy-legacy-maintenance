package esibuy.tienda.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/*
Línea de un pedido o de una cesta (HU-39 a HU-46): un producto, su cantidad y el precio con el que se
vendió. Guarda una copia del nombre, la imagen y el precio del momento, para que el pedido no cambie
si el vendedor modifica o borra el producto después.
*/
public class LineaPedido {

    private static final BigDecimal CIEN = BigDecimal.valueOf(100);
    private static final int ESCALA_IMPORTE = 2;

    private ObjectId productoId;

    private ObjectId vendedorId;

    private String nombre;

    private String imagen;

    @Field(targetType = FieldType.DOUBLE)
    private BigDecimal precioUnitario;

    @Field(targetType = FieldType.DOUBLE)
    private BigDecimal descuentoAplicado;

    private int cantidad;

    /**
     * Qué: Constructor vacío de la línea.
     * Para qué: Que Spring Data pueda crear la línea al leerla de MongoDB.
     * Cómo: Es protegido para que el código de la aplicación use el constructor con datos.
     */
    protected LineaPedido() {
    }

    /**
     * Qué: Crea una línea con todos sus datos.
     * Para qué: Congelar en el pedido el producto, su vendedor y el precio con descuento del momento.
     * Cómo: Asigna cada valor recibido a su campo.
     */
    public LineaPedido(ObjectId productoId, ObjectId vendedorId, String nombre, String imagen,
            BigDecimal precioUnitario, BigDecimal descuentoAplicado, int cantidad) {
        this.productoId = productoId;
        this.vendedorId = vendedorId;
        this.nombre = nombre;
        this.imagen = imagen;
        this.precioUnitario = precioUnitario;
        this.descuentoAplicado = descuentoAplicado;
        this.cantidad = cantidad;
    }

    /**
     * Qué: Calcula el importe de la línea con su descuento.
     * Para qué: Obtener el subtotal que se muestra al cliente y con el que se suma el total del pedido.
     * Cómo: Precio por la fracción que se paga (100 menos el descuento, entre 100) por la cantidad,
     *     redondeado a dos decimales.
     */
    public BigDecimal calcularSubtotal() {
        BigDecimal factorAPagar = CIEN.subtract(descuentoAplicado).divide(CIEN);

        return precioUnitario.multiply(factorAPagar)
                .multiply(BigDecimal.valueOf(cantidad))
                .setScale(ESCALA_IMPORTE, RoundingMode.HALF_UP);
    }

    public ObjectId getProductoId() {
        return productoId;
    }

    public ObjectId getVendedorId() {
        return vendedorId;
    }

    public String getNombre() {
        return nombre;
    }

    public String getImagen() {
        return imagen;
    }

    public BigDecimal getPrecioUnitario() {
        return precioUnitario;
    }

    public BigDecimal getDescuentoAplicado() {
        return descuentoAplicado;
    }

    public int getCantidad() {
        return cantidad;
    }
}