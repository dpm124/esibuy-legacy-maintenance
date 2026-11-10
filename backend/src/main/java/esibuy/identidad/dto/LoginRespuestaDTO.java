package esibuy.identidad.dto;

public record LoginRespuestaDTO(
    String tokenAcceso,
    String rol,
    String email,
    String nombre,
    String imagen
) {

}