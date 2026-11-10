package esibuy.tienda.mapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class ConversorObjectIdTest {

    @Test
    void unIdentificadorValidoSeConvierteEnObjectId() {
        ObjectId esperado = new ObjectId();

        assertEquals(esperado, ConversorObjectId.aObjectId(esperado.toHexString()));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "abc", "zzzzzzzzzzzzzzzzzzzzzzzz", "12345"})
    void unIdentificadorNoValidoLanzaBadRequest(String identificador) {
        ResponseStatusException excepcion = assertThrows(ResponseStatusException.class,
                () -> ConversorObjectId.aObjectId(identificador));

        assertEquals(HttpStatus.BAD_REQUEST, excepcion.getStatusCode());
    }
}