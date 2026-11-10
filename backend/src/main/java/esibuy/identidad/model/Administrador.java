package esibuy.identidad.model;

import java.time.Instant;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * Ficha propia de los administradores (colección "administradores"); los datos
 * comunes están en "usuarios".
 */
@Document(collection = "administradores")
public class Administrador {

    @Id
    private String id;

    // La colección "administradores" valida usuarioId como ObjectId (igual que
    // "sesiones"): sin esta
    // anotación se guardaba como texto, MongoDB rechazaba el alta y el borrado por
    // usuarioId no encontraba la ficha.
    @Field(targetType = FieldType.OBJECT_ID)
    private String usuarioId;

    private String sede;

    private Instant fechaIncorporacion;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getUsuarioId() {
        return usuarioId;
    }

    public void setUsuarioId(String usuarioId) {
        this.usuarioId = usuarioId;
    }

    public String getSede() {
        return sede;
    }

    public void setSede(String sede) {
        this.sede = sede;
    }

    public Instant getFechaIncorporacion() {
        return fechaIncorporacion;
    }

    public void setFechaIncorporacion(Instant fechaIncorporacion) {
        this.fechaIncorporacion = fechaIncorporacion;
    }
}