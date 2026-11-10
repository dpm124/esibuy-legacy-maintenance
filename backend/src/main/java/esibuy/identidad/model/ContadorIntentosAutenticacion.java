
package esibuy.identidad.model;

import java.time.Instant;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Contador de intentos de autenticación asociado
 * a una cuenta, un factor y una ventana temporal.
 */
@Document(collection = "contadores_intentos_autenticacion")
public class ContadorIntentosAutenticacion {

    @Id
    private String id;

    private int intentos;

    @Indexed(expireAfter = "0s")
    private Instant fechaEliminacion;

    public String getId() {
        return id;
    }

    public int getIntentos() {
        return intentos;
    }

    public Instant getFechaEliminacion() {
        return fechaEliminacion;
    }
}
