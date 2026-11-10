package esibuy.tienda.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CategoriaPeticion(
        @NotBlank(message = "El nombre de la categoría es obligatorio")
        @Size(min = CategoriaPeticion.NOMBRE_MINIMO, max = CategoriaPeticion.NOMBRE_MAXIMO,
                message = "El nombre debe tener entre 2 y 50 caracteres")
        String nombre,

        @NotBlank(message = "La descripción de la categoría es obligatoria")
        @Size(max = CategoriaPeticion.DESCRIPCION_MAXIMA,
                message = "La descripción no puede superar los 255 caracteres")
        String descripcion) {

    public static final int NOMBRE_MINIMO = 2;
    public static final int NOMBRE_MAXIMO = 50;
    public static final int DESCRIPCION_MAXIMA = 255;
}
