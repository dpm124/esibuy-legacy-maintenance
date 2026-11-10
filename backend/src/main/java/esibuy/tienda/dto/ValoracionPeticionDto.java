package esibuy.tienda.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record ValoracionPeticionDto(
        @NotNull(message = "La puntuación es obligatoria")
        @Min(value = 1, message = "La puntuación debe estar entre 1 y 5")
        @Max(value = 5, message = "La puntuación debe estar entre 1 y 5")
        Integer puntuacion) {
}
