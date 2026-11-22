/*

Modelo que representa un producto almacenado en la colección "productos"
de MongoDB.


Se ha creado para que Spring Data MongoDB pueda convertir automáticamente
los documentos de MongoDB en objetos Producto de Java y viceversa.


De esta forma podemos trabajar en el backend utilizando objetos Java
en lugar de acceder directamente a los documentos de MongoDB.
*/

package esibuy.tienda.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.bson.types.ObjectId;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

@Document(collection = "productos")
public class Producto {

    @Id
    private ObjectId id;

    private String nombre;

    private String descripcion;

    @Field(targetType = FieldType.DOUBLE)
    private BigDecimal precio;

    @Field(targetType = FieldType.DOUBLE)
    private BigDecimal descuento;

    @Field(targetType = FieldType.DOUBLE)
    private BigDecimal descuentoPremium;

    private int stock;

    private boolean disponible;

    private boolean soloPremium;

    private String imagen;

    private ObjectId vendedorId;

    private List<ObjectId> categorias;

    private Instant fechaCreacion;

    public ObjectId getId() {
        return id;
    }

    public void setId(ObjectId id) {
        this.id = id;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion;
    }

    public BigDecimal getPrecio() {
        return precio;
    }

    public void setPrecio(BigDecimal precio) {
        this.precio = precio;
    }

    public BigDecimal getDescuento() {
        return descuento;
    }

    public void setDescuento(BigDecimal descuento) {
        this.descuento = descuento;
    }

    public BigDecimal getDescuentoPremium() {
        return descuentoPremium;
    }

    public void setDescuentoPremium(BigDecimal descuentoPremium) {
        this.descuentoPremium = descuentoPremium;
    }

    public int getStock() {
        return stock;
    }

    /**
     * Qué: Actualiza el stock del producto.
     * Para qué: Mantener su disponibilidad coherente cuando se agotan las existencias.
     * Cómo: Asigna el stock y desactiva el producto si no es positivo.
     */
    public void setStock(int stock) {
        this.stock = stock;
        actualizarDisponibilidadSegunStock();
    }

    public boolean isDisponible() {
        return disponible;
    }

    /**
     * Qué: Actualiza la disponibilidad del producto.
     * Para qué: Evitar que quede disponible sin existencias.
     * Cómo: Solo establece disponibilidad verdadera si se solicita y el stock es positivo.
     */
    public void setDisponible(boolean disponible) {
        this.disponible = disponible;
        actualizarDisponibilidadSegunStock();
    }

    /**
     * Qué: Desactiva el producto cuando no tiene unidades disponibles.
     * Para qué: Mantener la disponibilidad coherente con el stock antes de persistirlo.
     * Cómo: Fuerza disponible a false si el stock es cero o negativo.
     */
    public void actualizarDisponibilidadSegunStock() {
        if (stock <= 0) {
            disponible = false;
        }
    }

    /**
     * Qué: Indica si el producto está reservado a clientes Premium.
     * Para qué: Permitir que el catálogo controle el acceso según el tipo de cliente.
     * Cómo: Devuelve el valor almacenado en la propiedad soloPremium.
     */
    public boolean isSoloPremium() {
        return soloPremium;
    }

    /**
     * Qué: Actualiza la marca de exclusividad Premium del producto.
     * Para qué: Persistir si el producto solo debe aparecer para clientes Premium.
     * Cómo: Asigna el valor recibido a la propiedad soloPremium.
     */
    public void setSoloPremium(boolean soloPremium) {
        this.soloPremium = soloPremium;
    }

    public String getImagen() {
        return imagen;
    }

    public void setImagen(String imagen) {
        this.imagen = imagen;
    }

    public ObjectId getVendedorId() {
        return vendedorId;
    }

    public void setVendedorId(ObjectId vendedorId) {
        this.vendedorId = vendedorId;
    }

    public List<ObjectId> getCategorias() {
        return categorias;
    }

    public void setCategorias(List<ObjectId> categorias) {
        this.categorias = categorias;
    }

    public Instant getFechaCreacion() {
        return fechaCreacion;
    }

    public void setFechaCreacion(Instant fechaCreacion) {
        this.fechaCreacion = fechaCreacion;
    }
}