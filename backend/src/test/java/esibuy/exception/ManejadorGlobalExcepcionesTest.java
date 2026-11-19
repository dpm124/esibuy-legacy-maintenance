
package esibuy.exception;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import com.mongodb.MongoException;

class ManejadorGlobalExcepcionesTest {

    private final ManejadorGlobalExcepciones manejador =
            new ManejadorGlobalExcepciones();

    @Test
    void conflictoConcurrenteMongoDevuelve409() {
        MongoException mongo = new MongoException(
                112, "WriteConflict");

        mongo.addLabel("TransientTransactionError");

        DataIntegrityViolationException excepcion =
                new DataIntegrityViolationException(
                        "Error de concurrencia", mongo);

        ResponseEntity<RespuestaError> respuesta =
                manejador.manejarIntegridadDeDatos(excepcion);

        assertEquals(HttpStatus.CONFLICT,
                respuesta.getStatusCode());

        assertNotNull(respuesta.getBody());
    }

    @Test
    void errorIntegridadNormalSigueDevolviendo400() {
        DataIntegrityViolationException excepcion =
                new DataIntegrityViolationException(
                        "Datos inválidos");

        ResponseEntity<RespuestaError> respuesta =
                manejador.manejarIntegridadDeDatos(excepcion);

        assertEquals(HttpStatus.BAD_REQUEST,
                respuesta.getStatusCode());

        assertNotNull(respuesta.getBody());
    }

    @Test
    void parametroConTipoInvalidoDevuelve400Neutro() {
        MethodArgumentTypeMismatchException excepcion = new MethodArgumentTypeMismatchException(
                "abc", Integer.class, "page", null, new NumberFormatException("abc"));

        ResponseEntity<RespuestaError> respuesta = manejador.manejarTipoParametroInvalido(excepcion);

        assertEquals(HttpStatus.BAD_REQUEST, respuesta.getStatusCode());
        assertNotNull(respuesta.getBody());
        assertEquals("Los datos enviados no son válidos", respuesta.getBody().mensaje());
    }

    @Test
    void solicitudIncorrectaDevuelve400Neutro() {
        org.springframework.http.converter.HttpMessageNotReadableException excepcion =
                new org.springframework.http.converter.HttpMessageNotReadableException("JSON mal formado", (org.springframework.http.HttpInputMessage) null);

        ResponseEntity<RespuestaError> respuesta = manejador.manejarSolicitudIncorrecta(excepcion);

        assertEquals(HttpStatus.BAD_REQUEST, respuesta.getStatusCode());
        assertNotNull(respuesta.getBody());
        assertEquals("Los datos enviados no son válidos", respuesta.getBody().mensaje());
    }
}
