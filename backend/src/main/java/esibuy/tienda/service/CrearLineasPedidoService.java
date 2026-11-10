package esibuy.tienda.service;

import java.math.BigDecimal;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import esibuy.tienda.model.LineaPedido;
import esibuy.tienda.model.Producto;

/*
Crea las líneas de pedido y aplica los descuentos en un único sitio, para que la cesta (HU-39)
y la realización del pedido (HU-40) calculen siempre el mismo precio sin repetir la lógica.
*/
@Service
public class CrearLineasPedidoService {

    private static final BigDecimal DESCUENTO_MAXIMO = BigDecimal.valueOf(100);
    private static final String MENSAJE_NO_DISPONIBLE = "Producto no disponible: ";
    private static final String MENSAJE_STOCK_INSUFICIENTE = "Stock insuficiente de: ";

    /**
     * Qué: Crea la línea de pedido de un producto para un cliente.
     * Para qué: Congelar el precio y el descuento que le corresponden a ese cliente (HU-39 y HU-40).
     * Cómo: Copia los datos del producto y calcula el descuento según sea cliente Premium o no.
     */
    public LineaPedido crear(Producto producto, int cantidad, boolean clientePremium) {
        return new LineaPedido(
                producto.getId(),
                producto.getVendedorId(),
                producto.getNombre(),
                producto.getImagen(),
                producto.getPrecio(),
                calcularDescuentoAplicado(producto, clientePremium),
                cantidad);
    }

    /**
     * Qué: Comprueba que un producto sigue disponible y con stock para la cantidad pedida.
     * Para qué: Evitar confirmar un pedido con productos retirados o agotados (HU-40).
     * Cómo: Lanza un conflicto 409 si el producto no está disponible o la cantidad supera el stock.
     */
    public void validarDisponibilidad(Producto producto, int cantidad) {
        if (!producto.isDisponible()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, MENSAJE_NO_DISPONIBLE + producto.getNombre());
        }

        if (cantidad > producto.getStock()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, MENSAJE_STOCK_INSUFICIENTE + producto.getNombre());
        }
    }

    /**
     * Qué: Calcula el descuento que se aplica a un producto.
     * Para qué: Cumplir la regla de la HU-39: el descuento Premium se suma al del producto sin pasar del 100 %.
     * Cómo: Parte del descuento normal, le suma el Premium solo si el cliente lo es y limita el resultado al 100.
     */
    private BigDecimal calcularDescuentoAplicado(Producto producto, boolean clientePremium) {
        BigDecimal descuento = valorOCero(producto.getDescuento());

        if (clientePremium) {
            descuento = descuento.add(valorOCero(producto.getDescuentoPremium()));
        }

        return descuento.min(DESCUENTO_MAXIMO);
    }

    /**
     * Qué: Trata un descuento sin definir como cero.
     * Para qué: Evitar errores con productos cuyo descuento es null.
     * Cómo: Devuelve BigDecimal.ZERO si el valor es null.
     */
    private BigDecimal valorOCero(BigDecimal valor) {
        return valor == null ? BigDecimal.ZERO : valor;
    }
}