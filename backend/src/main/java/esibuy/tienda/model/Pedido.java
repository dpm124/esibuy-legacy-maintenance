package esibuy.tienda.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/*
Pedido de un cliente a una única tienda (HU-39 a HU-46). Mientras está EN_PROCESO sin dirección ni
método de pago es la cesta de ese cliente en esa tienda; después pasa por PAGADO, TRAMITADO y
FINALIZADO, o por CANCELADO. Solo se puede modificar mientras está EN_PROCESO y solo admite
productos de su vendedor. Los cambios de estado posteriores los hace PedidoEstadoRepository.
*/
// La anotación va con su ruta completa porque su nombre choca con org.bson.Document
@org.springframework.data.mongodb.core.mapping.Document(collection = "pedidos")
public class Pedido {

    private static final int ESCALA_IMPORTE = 2;
    private static final int SIN_POSICION = -1;
    private static final String MENSAJE_NO_MODIFICABLE = "El pedido ya no se puede modificar";
    private static final String MENSAJE_OTRO_VENDEDOR = "Un pedido solo puede contener productos de un mismo vendedor";

    @Id
    private ObjectId id;

    private ObjectId clienteId;

    private ObjectId vendedorId;

    private EstadoPedido estado;

    private List<LineaPedido> lineas = new ArrayList<>();

    @Field(targetType = FieldType.DOUBLE)
    private BigDecimal total = BigDecimal.ZERO;

    private Instant fechaCreacion;

    private Instant fechaPago;

    private Instant fechaTramitacion;

    private Instant fechaCancelacion;

    private Document direccionEnvio;

    private MetodoPagoPedido metodoPago;

    private Instant fechaFinalizacion;

    /**
     * Qué: Constructor vacío del pedido.
     * Para qué: Que Spring Data pueda crear el pedido al leerlo de MongoDB.
     * Cómo: Es protegido para obligar al resto del código a crearlo con nuevaCesta.
     */
    protected Pedido() {
    }

    /**
     * Qué: Crea una cesta nueva para un cliente en una tienda.
     * Para qué: Empezar a comprar en esa tienda al añadir el primer producto (HU-39).
     * Cómo: Crea un pedido EN_PROCESO sin líneas, con la fecha actual y el total a cero.
     */
    public static Pedido nuevaCesta(ObjectId clienteId, ObjectId vendedorId) {
        Pedido cesta = new Pedido();
        cesta.clienteId = clienteId;
        cesta.vendedorId = vendedorId;
        cesta.estado = EstadoPedido.EN_PROCESO;
        cesta.fechaCreacion = Instant.now();
        cesta.recalcularTotal();

        return cesta;
    }

    /**
     * Qué: Busca la línea de un producto en el pedido.
     * Para qué: Saber cuántas unidades de ese producto lleva ya la cesta (HU-39).
     * Cómo: Recorre las líneas y devuelve la que tenga ese productoId, si existe.
     */
    public Optional<LineaPedido> buscarLinea(ObjectId productoId) {
        return lineas.stream()
                .filter(linea -> linea.getProductoId().equals(productoId))
                .findFirst();
    }

    /**
     * Qué: Añade una línea o sustituye la que ya existe del mismo producto.
     * Para qué: Cambiar la cantidad de un producto sin duplicarlo en la cesta (HU-39).
     * Cómo: Valida que el pedido esté en proceso y que la línea sea de su vendedor, la coloca y
     *     recalcula el total.
     */
    public void establecerLinea(LineaPedido nuevaLinea) {
        validarEnProceso();
        validarDelVendedor(nuevaLinea);
        int posicion = buscarPosicion(nuevaLinea.getProductoId());

        if (posicion == SIN_POSICION) {
            lineas.add(nuevaLinea);
        } else {
            lineas.set(posicion, nuevaLinea);
        }
        recalcularTotal();
    }

    /**
     * Qué: Quita el producto indicado del pedido.
     * Para qué: Permitir que el cliente descarte un producto de su cesta (HU-39).
     * Cómo: Valida que el pedido esté en proceso, elimina la línea y recalcula el total.
     */
    public void eliminarLinea(ObjectId productoId) {
        validarEnProceso();
        lineas.removeIf(linea -> linea.getProductoId().equals(productoId));
        recalcularTotal();
    }

    /**
     * Qué: Sustituye todas las líneas del pedido por unas nuevas.
     * Para qué: Actualizar los precios y descuentos al confirmar el pedido (HU-40).
     * Cómo: Valida estado y vendedor de cada línea, guarda una copia de la lista y recalcula el total.
     */
    public void reemplazarLineas(List<LineaPedido> nuevasLineas) {
        validarEnProceso();
        nuevasLineas.forEach(this::validarDelVendedor);
        lineas = new ArrayList<>(nuevasLineas);
        recalcularTotal();
    }

     /**
     * Qué: Guarda la dirección de envío y el método de pago del pedido.
     * Para qué: Dejar el pedido listo para pagar al confirmarlo (HU-40).
     * Cómo: Valida que esté en proceso y copia ambos datos tal y como estaban en ese momento.
     */
    public void establecerDatosEntrega(Document direccionEnvio, MetodoPagoPedido metodoPago) {
        validarEnProceso();
        this.direccionEnvio = direccionEnvio;
        this.metodoPago = metodoPago;
    }

    /**
     * Qué: Marca el pedido como pagado.
     * Para qué: Registrar que el cliente ha completado el pago (HU-41).
     * Cómo: Valida que esté en proceso, cambia el estado a PAGADO y guarda la fecha de pago.
     */
    public void marcarComoPagado() {
        validarEnProceso();
        estado = EstadoPedido.PAGADO;
        fechaPago = Instant.now();
    }

    /**
     * Qué: Indica si el cliente ya eligió dirección y método de pago.
     * Para qué: Impedir pagar un pedido sin haber confirmado antes sus datos de entrega (HU-41).
     * Cómo: Comprueba que ninguno de los dos sea null.
     */
    public boolean tieneDatosDeEntrega() {
        return direccionEnvio != null && metodoPago != null;
    }

     /**
     * Qué: Indica si el cliente todavía puede cancelar el pedido.
     * Para qué: Permitir cancelar solo antes de que el vendedor lo tramite (HU-44).
     * Cómo: Devuelve true únicamente en los estados EN_PROCESO y PAGADO.
     */
    public boolean esCancelable() {
        return estado == EstadoPedido.EN_PROCESO || estado == EstadoPedido.PAGADO;
    }

    /**
     * Qué: Indica si el pedido es una cesta abierta y no una compra completada/pagada.
     * Para qué: Excluir las cestas abiertas del listado "Mis pedidos" (HU-42, HDU 79).
     * Cómo: Es una cesta mientras su estado siga siendo EN_PROCESO, incluso si ya tiene datos de entrega.
     */
    public boolean esCesta() {
        return estado == EstadoPedido.EN_PROCESO;
    }

    /**
     * Qué: Comprueba que el pedido sigue en proceso.
     * Para qué: Evitar que un pedido pagado, tramitado o cerrado se modifique por error.
     * Cómo: Lanza IllegalStateException si el estado no es EN_PROCESO.
     */
    private void validarEnProceso() {
        if (estado != EstadoPedido.EN_PROCESO) {
            throw new IllegalStateException(MENSAJE_NO_MODIFICABLE);
        }
    }

    /**
     * Qué: Comprueba que la línea pertenece al vendedor del pedido.
     * Para qué: Garantizar que un pedido solo lleva productos de una tienda (HU-39).
     * Cómo: Compara el vendedor de la línea con el del pedido y lanza IllegalArgumentException si difieren.
     */
    private void validarDelVendedor(LineaPedido linea) {
        if (!linea.getVendedorId().equals(vendedorId)) {
            throw new IllegalArgumentException(MENSAJE_OTRO_VENDEDOR);
        }
    }

    /**
     * Qué: Busca en qué posición está la línea de un producto.
     * Para qué: Poder sustituir la línea existente en lugar de duplicarla.
     * Cómo: Recorre la lista y devuelve el índice, o SIN_POSICION si el producto no está.
     */
    private int buscarPosicion(ObjectId productoId) {
        for (int posicion = 0; posicion < lineas.size(); posicion++) {
            if (lineas.get(posicion).getProductoId().equals(productoId)) {
                return posicion;
            }
        }

        return SIN_POSICION;
    }

     /**
     * Qué: Recalcula el total del pedido.
     * Para qué: Mantener el importe coherente cada vez que cambian las líneas.
     * Cómo: Suma el subtotal de cada línea y lo redondea a dos decimales.
     */
    private void recalcularTotal() {
        total = lineas.stream()
                .map(LineaPedido::calcularSubtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(ESCALA_IMPORTE, RoundingMode.HALF_UP);
    }

    public ObjectId getId() {
        return id;
    }

    public ObjectId getClienteId() {
        return clienteId;
    }

    public ObjectId getVendedorId() {
        return vendedorId;
    }

    public EstadoPedido getEstado() {
        return estado;
    }

    public List<LineaPedido> getLineas() {
        return Collections.unmodifiableList(lineas);
    }

    public BigDecimal getTotal() {
        return total;
    }

    public Instant getFechaCreacion() {
        return fechaCreacion;
    }

    public Instant getFechaPago() {
        return fechaPago;
    }

    public Instant getFechaTramitacion() {
        return fechaTramitacion;
    }

    public Instant getFechaCancelacion() {
        return fechaCancelacion;
    }

    public Document getDireccionEnvio() {
        return direccionEnvio;
    }

    public MetodoPagoPedido getMetodoPago() {
        return metodoPago;
    }

    public Instant getFechaFinalizacion() {
        return fechaFinalizacion;
    }
}