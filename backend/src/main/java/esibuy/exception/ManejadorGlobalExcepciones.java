package esibuy.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

import esibuy.identidad.service.LimiteEnvioCodigoCorreoException;
import com.mongodb.MongoException;

@RestControllerAdvice
public class ManejadorGlobalExcepciones {

    private static final String MENSAJE_DATOS_NO_VALIDOS = "Los datos enviados no son válidos";

    /**
     * Qué: Traduce un conflicto de negocio a una respuesta HTTP.
     * Para qué: Informar al cliente de que la operación entra en conflicto.
     * Cómo: Devuelve el mensaje de la excepción con estado 409.
     */
    @ExceptionHandler(ConflictoException.class)
    public ResponseEntity<RespuestaError> manejarConflicto(ConflictoException excepcion) {
        return construirRespuesta(HttpStatus.CONFLICT, excepcion.getMessage());
    }

    /**
     * Qué: Informa que se ha alcanzado el límite de envíos de códigos.
     * Para qué: Dar al cliente el momento exacto en que podrá volver a solicitarlo.
     * Cómo: Devuelve HTTP 429, el límite alcanzado, la fecha disponible
     * y la cabecera Retry-After.
     */
    @ExceptionHandler(LimiteEnvioCodigoCorreoException.class)
    public ResponseEntity<RespuestaErrorLimite> manejarLimiteEnvioCodigo(
            LimiteEnvioCodigoCorreoException excepcion) {
        HttpHeaders cabeceras = new HttpHeaders();
        cabeceras.set(HttpHeaders.RETRY_AFTER,
                java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME
                        .withZone(java.time.ZoneOffset.UTC)
                        .format(excepcion.getDisponibleDesde()));

        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .headers(cabeceras)
                .body(new RespuestaErrorLimite(
                        HttpStatus.TOO_MANY_REQUESTS.value(),
                        excepcion.getMessage(),
                        excepcion.getDisponibleDesde(),
                        excepcion.getTipoLimite()));
    }

    /**
     * Qué: Gestiona un recurso inexistente.
     * Para qué: Comunicar que no se ha encontrado el recurso solicitado.
     * Cómo: Construye una respuesta 404 con el mensaje de la excepción.
     */
    @ExceptionHandler(RecursoNoEncontradoException.class)
    public ResponseEntity<RespuestaError> manejarNoEncontrado(RecursoNoEncontradoException excepcion) {
        return construirRespuesta(HttpStatus.NOT_FOUND, excepcion.getMessage());
    }

    /**
     * Qué: Gestiona una denegación de acceso de la aplicación.
     * Para qué: Comunicar que la operación no está permitida.
     * Cómo: Devuelve el mensaje de la excepción con estado 403.
     */
    @ExceptionHandler(AccesoDenegadoException.class)
    public ResponseEntity<RespuestaError> manejarAccesoDenegado(AccesoDenegadoException excepcion) {
        return construirRespuesta(HttpStatus.FORBIDDEN, excepcion.getMessage());
    }

    /**
     * Qué: Convierte una excepción con estado HTTP en una respuesta de error.
     * Para qué: Conservar el estado y presentar un mensaje uniforme al cliente.
     * Cómo: Usa el motivo de la excepción o un mensaje general si no lo hay.
     */
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<RespuestaError> manejarEstadoHttp(ResponseStatusException excepcion) {
        HttpStatusCode estado = excepcion.getStatusCode();
        String mensaje = excepcion.getReason() == null
                ? "No se ha podido completar la operación"
                : excepcion.getReason();
        return ResponseEntity.status(estado)
                .headers(excepcion.getHeaders())
                .body(new RespuestaError(estado.value(), mensaje));
    }

    /**
     * Qué: Gestiona una clave duplicada en la persistencia.
     * Para qué: Informar de un conflicto sin exponer detalles de la base de datos.
     * Cómo: Devuelve un mensaje genérico con estado 409.
     */
    @ExceptionHandler(DuplicateKeyException.class)
    public ResponseEntity<RespuestaError> manejarClaveDuplicada(DuplicateKeyException excepcion) {
        return construirRespuesta(HttpStatus.CONFLICT, "Ya existe un registro con un valor único duplicado");
    }

    /**
     * Qué: Gestiona una infracción de integridad de los datos.
     * Para qué: Comunicar que la base de datos ha rechazado los valores recibidos.
     * Cómo: Devuelve un mensaje genérico con estado 400.
     */

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<RespuestaError> manejarIntegridadDeDatos(
            DataIntegrityViolationException excepcion) {

        if (esConflictoConcurrencia(excepcion)) {
            return construirRespuesta(
                    HttpStatus.CONFLICT,
                    "La operación no pudo completarse por una modificación simultánea. Inténtalo de nuevo");
        }

        return construirRespuesta(
                HttpStatus.BAD_REQUEST,
                "Los datos no cumplen el formato de la base de datos");
    }

    private boolean esConflictoConcurrencia(Throwable excepcion) {
        Throwable causa = excepcion;

        while (causa != null) {
            if (causa instanceof MongoException mongo
                    && mongo.getCode() == 112
                    && mongo.hasErrorLabel("TransientTransactionError")) {
                return true;
            }

            causa = causa.getCause();
        }

        return false;
    }



    /**
     * Qué: Gestiona los errores de validación de los parámetros.
     * Para qué: Explicar al cliente por qué la petición no es válida.
     * Cómo: Devuelve el primer mensaje de campo o uno general con estado 400.
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<RespuestaError> manejarDatosNoValidos(MethodArgumentNotValidException excepcion) {
        String mensaje = excepcion.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(FieldError::getDefaultMessage)
                .orElse(MENSAJE_DATOS_NO_VALIDOS);
        return construirRespuesta(HttpStatus.BAD_REQUEST, mensaje);
    }

    /**
     * Qué: Gestiona parámetros de URL con formato incorrecto sin exponer tipos internos ni trazas.
     * Para qué: Devolver 400 con un mensaje neutro ante consultas mal formadas (por ejemplo page o precioMin no numéricos).
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<RespuestaError> manejarTipoParametroInvalido(
            MethodArgumentTypeMismatchException excepcion) {
        return construirRespuesta(HttpStatus.BAD_REQUEST, MENSAJE_DATOS_NO_VALIDOS);
    }

    /**
     * Qué: Intercepta denegaciones de acceso de Spring Security (RBAC).
     * Para qué: Garantizar que cuando un vendedor o admin intente acceder a endpoints de CLIENTE,
     *           se devuelva un 403 Forbidden neutro y seguro.
     */
    @ExceptionHandler(org.springframework.security.access.AccessDeniedException.class)
    public ResponseEntity<RespuestaError> manejarAccesoDenegadoSeguridad(
            org.springframework.security.access.AccessDeniedException excepcion) {
        return construirRespuesta(HttpStatus.FORBIDDEN, "Acceso denegado: se requieren permisos de cliente");
    }

    @ExceptionHandler({
            org.springframework.http.converter.HttpMessageNotReadableException.class,
            org.springframework.web.multipart.support.MissingServletRequestPartException.class
    })
    public ResponseEntity<RespuestaError> manejarSolicitudIncorrecta(Exception excepcion) {
        return construirRespuesta(HttpStatus.BAD_REQUEST, MENSAJE_DATOS_NO_VALIDOS);
    }

    /**
     * Qué: Intercepta cualquier excepción no controlada del sistema o de la base de datos (Anti-fugas).
     * Para qué: Evitar exponer al exterior trazas internas de MongoDB, nombres de colecciones o datos del servidor.
     * Cómo: Devuelve un estado 500 con un mensaje neutro y controlado.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<RespuestaError> manejarErrorInesperado(Exception excepcion) {
        return construirRespuesta(HttpStatus.INTERNAL_SERVER_ERROR,
                "Ha ocurrido un error interno al procesar la solicitud");
    }

    /**
     * Qué: Construye la respuesta común de error.
     * Para qué: Mantener coherentes el estado HTTP y el cuerpo de la API.
     * Cómo: Inserta el código numérico y el mensaje en un objeto RespuestaError.
     */
    private ResponseEntity<RespuestaError> construirRespuesta(HttpStatusCode estado, String mensaje) {
        return ResponseEntity.status(estado).body(new RespuestaError(estado.value(), mensaje));
    }
}
