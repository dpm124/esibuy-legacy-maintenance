package esibuy.tienda.model;

import java.math.BigDecimal;
import java.time.Instant;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Alerta que recibe un cliente cuando se publica un producto nuevo en una de sus categorías favoritas
 * (HDU 292). Se guarda en la colección "alertas_producto_nuevo", una por cliente y producto.
 */
@Document(collection = "alertas_producto_nuevo")
public class AlertaProductoNuevo {

    @Id
    private String id;

    /** Id del usuario cliente al que va dirigida (el mismo que identifica su sesión). */
    private String usuarioId;

    /** Id del producto nuevo, en hexadecimal. */
    private String productoId;

    private String nombreProducto;

    /** Nombre de la categoría favorita del cliente por la que se le avisa. */
    private String categoria;

    /** Tipo de alerta; los documentos antiguos sin este campo se interpretan como PRODUCTO_NUEVO. */
    private TipoAlerta tipo = TipoAlerta.PRODUCTO_NUEVO;

    private BigDecimal precioAnterior;

    private BigDecimal precioNuevo;

    private Instant fecha;

    private boolean leida;

    /** Indica si la alerta está activa en la bandeja del cliente (borrado lógico si es false). */
    private boolean activo = true;

    protected AlertaProductoNuevo() {
        // Constructor requerido por Spring Data
        this.activo = true;
    }

    public AlertaProductoNuevo(String usuarioId, String productoId, String nombreProducto, String categoria) {
        this(usuarioId, productoId, nombreProducto, TipoAlerta.PRODUCTO_NUEVO, categoria, null, null);
    }

    public AlertaProductoNuevo(String usuarioId, String productoId, String nombreProducto, TipoAlerta tipo,
            BigDecimal precioAnterior, BigDecimal precioNuevo) {
        this(usuarioId, productoId, nombreProducto, tipo, null, precioAnterior, precioNuevo);
    }

    private AlertaProductoNuevo(String usuarioId, String productoId, String nombreProducto, TipoAlerta tipo,
            String categoria, BigDecimal precioAnterior, BigDecimal precioNuevo) {
        this.usuarioId = usuarioId;
        this.productoId = productoId;
        this.nombreProducto = nombreProducto;
        this.categoria = categoria;
        this.tipo = tipo;
        this.precioAnterior = precioAnterior;
        this.precioNuevo = precioNuevo;
        this.fecha = Instant.now();
        this.leida = false;
        this.activo = true;
    }

    /**
     * Qué: Marca la alerta como leída.
     * Para qué: Que el cliente deje de verla como pendiente una vez que la ha atendido.
     * Cómo: Pone a true el indicador de lectura.
     */
    public void marcarLeida() {
        this.leida = true;
    }

    /**
     * Qué: Desactiva la alerta aplicando borrado lógico.
     * Para qué: Ocultarla de la bandeja del cliente sin eliminar el registro físico en MongoDB.
     * Cómo: Pone a false el indicador activo.
     */
    public void desactivar() {
        this.activo = false;
    }

    public boolean isActivo() {
        return activo;
    }

    public String getId() {
        return id;
    }

    public String getUsuarioId() {
        return usuarioId;
    }

    public String getProductoId() {
        return productoId;
    }

    public String getNombreProducto() {
        return nombreProducto;
    }

    public String getCategoria() {
        return categoria;
    }

    public TipoAlerta getTipo() {
        return tipo == null ? TipoAlerta.PRODUCTO_NUEVO : tipo;
    }

    public BigDecimal getPrecioAnterior() {
        return precioAnterior;
    }

    public BigDecimal getPrecioNuevo() {
        return precioNuevo;
    }

    public Instant getFecha() {
        return fecha;
    }

    public boolean isLeida() {
        return leida;
    }
}
