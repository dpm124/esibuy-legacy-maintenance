
package esibuy.security.imagen;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

/**
 * Gestiona los errores de validación de imágenes
 * para todos los módulos de ESIBuy.
 *
 * <p>Tiene la máxima prioridad entre los manejadores globales:
 * sin ella, el manejador genérico de errores inesperados
 * (ManejadorGlobalExcepciones) se queda con estas excepciones y
 * el cliente recibe un 500 en lugar del 400 con su código.</p>
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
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

    /**
     * Devuelve un 413 claro cuando el archivo supera el límite
     * de subida que aplica el servidor antes de llegar al servicio.
     *
     * @param excepcion error de tamaño de la subida (no se expone al cliente)
     * @return respuesta HTTP 413 con un mensaje genérico
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorImagenRespuesta> manejarArchivoDemasiadoGrande(
            MaxUploadSizeExceededException excepcion) {

        return ResponseEntity.status(HttpStatus.CONTENT_TOO_LARGE)
                .body(new ErrorImagenRespuesta(
                        "ARCHIVO_DEMASIADO_GRANDE",
                        "El archivo supera el tamaño máximo permitido de 2 MB"));
    }

    public record ErrorImagenRespuesta(String codigo, String mensaje) {
    }
}
