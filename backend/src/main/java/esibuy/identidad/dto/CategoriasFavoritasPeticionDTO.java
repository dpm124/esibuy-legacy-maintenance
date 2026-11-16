package esibuy.identidad.dto;

import java.util.Collections;
import java.util.Set;

import com.fasterxml.jackson.annotation.JsonAlias;

import jakarta.validation.constraints.NotNull;

/**
 * Petición para actualizar las categorías favoritas del cliente autenticado (HDU 48.1).
 */
public record CategoriasFavoritasPeticionDTO(
        @JsonAlias("categorias")
        @NotNull(message = "El conjunto de categorías favoritas no puede ser nulo")
        Set<String> categoriasFavoritas
) {
    public CategoriasFavoritasPeticionDTO {
        if (categoriasFavoritas == null) {
            categoriasFavoritas = Collections.emptySet();
        }
    }
}