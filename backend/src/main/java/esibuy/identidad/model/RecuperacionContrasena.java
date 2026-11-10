
package esibuy.identidad.model;

import java.time.Instant;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Solicitud temporal de recuperación de contraseña (HU-06).
 *
 * No representa una sesión autenticada y no concede
 * permisos sobre los recursos protegidos de ESIBuy.
 *
 * El token se almacena exclusivamente mediante su hash,
 * nunca en texto claro.
 *
 * Cada solicitud caduca a los 10 minutos y solo puede
 * utilizarse una vez.
 */
@Document(collection = "recuperaciones_contrasena")
public class RecuperacionContrasena {

    @Id
    private String id;

    @Indexed
    private String usuarioId;

    @Indexed(unique = true)
    private String hashToken;

    private Instant fechaCreacion;

    @Indexed(expireAfter = "0s")
    private Instant fechaExpiracion;

    private boolean consumido;

    public RecuperacionContrasena() {
    }

    public RecuperacionContrasena(
            String usuarioId,
            String hashToken,
            Instant fechaCreacion,
            Instant fechaExpiracion) {

        this.usuarioId = usuarioId;
        this.hashToken = hashToken;
        this.fechaCreacion = fechaCreacion;
        this.fechaExpiracion = fechaExpiracion;
        this.consumido = false;
    }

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

    public String getHashToken() {
        return hashToken;
    }

    public void setHashToken(String hashToken) {
        this.hashToken = hashToken;
    }

    public Instant getFechaCreacion() {
        return fechaCreacion;
    }

    public void setFechaCreacion(Instant fechaCreacion) {
        this.fechaCreacion = fechaCreacion;
    }

    public Instant getFechaExpiracion() {
        return fechaExpiracion;
    }

    public void setFechaExpiracion(Instant fechaExpiracion) {
        this.fechaExpiracion = fechaExpiracion;
    }

    public boolean isConsumido() {
        return consumido;
    }

    public void setConsumido(boolean consumido) {
        this.consumido = consumido;
    }
}
