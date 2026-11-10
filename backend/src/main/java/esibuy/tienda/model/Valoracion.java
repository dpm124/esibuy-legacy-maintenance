package esibuy.tienda.model;

import java.time.Instant;

import org.bson.types.ObjectId;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/*
Valoración con estrellas que un cliente da a un producto que ha comprado (HU-19). Una vez publicada no
se puede modificar ni eliminar, por eso la clase no tiene setters: solo se crea con el constructor.
El índice único (clienteId, productoId) de la colección "valoraciones" garantiza una sola valoración por
cliente y producto, incluso si llegan dos peticiones a la vez.
*/
@Document(collection = "valoraciones")
public class Valoracion {

    @Id
    private ObjectId id;

    private ObjectId productoId;

    private ObjectId clienteId;

    private int puntuacion;

    private Instant fecha;

    /**
     * Qué: Constructor vacío de la valoración.
     * Para qué: Que Spring Data pueda crearla al leerla de MongoDB.
     * Cómo: Es protegido para que el resto del código use el constructor con datos.
     */
    protected Valoracion() {
    }

    /**
     * Qué: Crea una valoración nueva.
     * Para qué: Registrar la puntuación que un cliente da a un producto (HU-19).
     * Cómo: Asigna los datos recibidos y guarda la fecha actual.
     */
    public Valoracion(ObjectId productoId, ObjectId clienteId, int puntuacion) {
        this.productoId = productoId;
        this.clienteId = clienteId;
        this.puntuacion = puntuacion;
        this.fecha = Instant.now();
    }

    public ObjectId getId() {
        return id;
    }

    public ObjectId getProductoId() {
        return productoId;
    }

    public ObjectId getClienteId() {
        return clienteId;
    }

    public int getPuntuacion() {
        return puntuacion;
    }

    public Instant getFecha() {
        return fecha;
    }
}
