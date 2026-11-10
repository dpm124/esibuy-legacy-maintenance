package esibuy.tienda.model;

import org.bson.types.ObjectId;

public class MetodoPagoPedido {

    private static final String SUFIJO_DIGITOS = " terminada en ";

    private ObjectId metodoPagoId;

    private String tipo;

    private String ultimosDigitos;

    protected MetodoPagoPedido() {
        // Constructor requerido por Spring Data
    }

    public MetodoPagoPedido(ObjectId metodoPagoId, String tipo, String ultimosDigitos) {
        this.metodoPagoId = metodoPagoId;
        this.tipo = tipo;
        this.ultimosDigitos = ultimosDigitos;
    }

    /**
     * Qué: Genera una descripción del método de pago.
     * Para qué: Identificarlo de forma legible sin mostrar el número completo.
     * Cómo: Combina el tipo con los últimos dígitos cuando están disponibles.
     */
    public String describir() {
        return ultimosDigitos == null ? tipo : tipo + SUFIJO_DIGITOS + ultimosDigitos;
    }

    public ObjectId getMetodoPagoId() {
        return metodoPagoId;
    }

    public String getTipo() {
        return tipo;
    }

    public String getUltimosDigitos() {
        return ultimosDigitos;
    }
}