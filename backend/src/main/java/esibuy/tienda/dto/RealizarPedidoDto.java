package esibuy.tienda.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * Qué: Petición para confirmar el pedido de una tienda (HU-40).
 * Para qué: Recibir la dirección y el método de pago elegidos, validados antes de llegar al servicio.
 * Cómo: Record con dos ids obligatorios de 24 caracteres hexadecimales.
 */
public record RealizarPedidoDto(
        @NotBlank(message = "Debes elegir una dirección de envío")
        @Pattern(regexp = "^[a-fA-F0-9]{24}$", message = "La dirección indicada no es válida")
        String direccionId,

        @NotBlank(message = "Debes elegir un método de pago")
        @Pattern(regexp = "^[a-fA-F0-9]{24}$", message = "El método de pago indicado no es válido")
        String metodoPagoId) {
}