
package esibuy.security.imagen;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Gestiona los errores de validación de imágenes
 * para todos los módulos de ESIBuy.
 */
@RestControllerAdvice
public class ImagenExceptionHandler {

    /**
     * Devuelve un mensaje comprensible cuando una imagen
     * no cumple los requisitos de seguridad.
     *
     * @param excepcion error de validación producido
     * @return respuesta HTTP 400 con el motivo del rechazo
     */
    @ExceptionHandler(ImagenInvalidaException.class)
    public ResponseEntity<ErrorImagenRespuesta> manejarImagenInvalida(
            ImagenInvalidaException excepcion) {

        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ErrorImagenRespuesta("IMAGEN_INVALIDA", excepcion.getMessage()));
    }

    public record ErrorImagenRespuesta(String codigo, String mensaje) {
    }
}
