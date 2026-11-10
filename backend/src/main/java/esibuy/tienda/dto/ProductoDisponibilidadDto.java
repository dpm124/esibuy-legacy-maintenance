package esibuy.tienda.dto;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.fasterxml.jackson.annotation.JsonAnySetter;

import jakarta.validation.constraints.NotNull;

public record ProductoDisponibilidadDto(
        @NotNull(message = "Indica si el producto debe estar disponible") Boolean disponible) {

    /**
     * Qué: Rechaza propiedades ajenas a la disponibilidad.
     * Para qué: Impedir modificaciones de otros campos en esta petición.
     * Cómo: Jackson dirige aquí las propiedades desconocidas y se responde con error 400.
     */
    @JsonAnySetter
    public void rechazarCampoNoPermitido(String nombre, Object valor) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "El campo '" + nombre + "' no se puede modificar");
    }
}
