package esibuy.identidad.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

import java.time.Instant;
import java.time.Duration;

/**
 * Sesión de un usuario (colección "sesiones").
 * En "token" se guarda el HASH SHA-256 del token, nunca el token en claro: si alguien
 * robara la base de datos no podría usar las sesiones activas (RNF-12).
 */
@Document(collection = "sesiones")
public class Sesion {

    @Id
    private String id;

    @Field(targetType = FieldType.OBJECT_ID)
    private String usuarioId;

    private String token;

    private Instant fechaCreacion;

    private Instant fechaUltimaActividad;

    private Instant fechaExpiracion;

    private boolean activa;

    protected Sesion() {
        // Constructor requerido por Spring Data
    }

    public Sesion(String usuarioId, String hashToken, Instant fechaCreacion, Instant fechaExpiracion) {
        this.usuarioId = usuarioId;
        this.token = hashToken;
        this.fechaCreacion = fechaCreacion;
        this.fechaExpiracion = fechaExpiracion;
        this.activa = true;
        this.fechaUltimaActividad = fechaCreacion;
    }

    public void cerrar() {
        this.activa = false;
    }

    /** TDD · HU-07 (ciclo 1): una sesión sirve si sigue activa y todavía no ha caducado. */
    public boolean estaVigente(Instant ahora) {
        return activa && ahora.isBefore(fechaExpiracion);
    }


    /**
     * Comprueba la caducidad absoluta y por inactividad.
     */
    public boolean estaVigente(Instant ahora, Duration limiteInactividad) {
        Instant ultimaActividad = fechaUltimaActividad != null
                ? fechaUltimaActividad
                : fechaCreacion;

        return estaVigente(ahora)
                && ahora.isBefore(ultimaActividad.plus(limiteInactividad));
    }

    /**
     * Registra una actividad posterior sin retroceder la fecha.
     * El servicio debe comprobar previamente que la sesión
     * no haya caducado por inactividad.
     */
    public void registrarActividad(Instant momento) {
        if (activa
                && momento.isBefore(fechaExpiracion)
                && (fechaUltimaActividad == null
                        || momento.isAfter(fechaUltimaActividad))) {
            fechaUltimaActividad = momento;
        }
    }

    public Instant getFechaUltimaActividad() {
        return fechaUltimaActividad;
    }


    public String getId() {
        return id;
    }

    public String getUsuarioId() {
        return usuarioId;
    }

    public String getToken() {
        return token;
    }

    public Instant getFechaCreacion() {
        return fechaCreacion;
    }

    public Instant getFechaExpiracion() {
        return fechaExpiracion;
    }

    public boolean isActiva() {
        return activa;
    }
}
