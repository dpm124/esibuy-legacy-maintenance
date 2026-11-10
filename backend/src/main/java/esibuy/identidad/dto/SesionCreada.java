package esibuy.identidad.dto;

import java.time.Instant;

/** Token en claro: solo viaja una vez al navegador, en la base de datos se guarda su hash. */
public record SesionCreada(String token, Instant fechaExpiracion) {
}
