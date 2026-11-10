package esibuy.tienda.mapper;

import org.bson.types.ObjectId;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
/*
Convierte el identificador en texto que llega desde el frontend (24 caracteres hexadecimales)
en el ObjectId con el que MongoDB guarda los ids.

Se ha dejado como clase compartida, y no como método privado en cada servicio, para no repetir
la misma validación en CestaService, ProductoService y los siguientes servicios, ya que Sonar
penaliza el código duplicado. Si el identificador no es válido responde 400 en lugar de un 500.
Lo usan todas las HU de pedidos (HU-39 a HU-46).
*/
public final class ConversorObjectId {

    private static final String MENSAJE_IDENTIFICADOR_NO_VALIDO = "El identificador indicado no es válido";

    private ConversorObjectId() {
    }

    /**
     * Qué: Convierte un identificador en texto a ObjectId.
     * Para qué: Que un id mal escrito en la URL dé un error 400 claro y no un fallo interno.
     * Cómo: Comprueba con ObjectId.isValid y lanza ResponseStatusException BAD_REQUEST si no es válido.
     */
    public static ObjectId aObjectId(String identificador) {
        if (identificador == null || !ObjectId.isValid(identificador)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, MENSAJE_IDENTIFICADOR_NO_VALIDO);
        }

        return new ObjectId(identificador);
    }
}