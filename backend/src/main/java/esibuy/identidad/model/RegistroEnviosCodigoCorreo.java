package esibuy.identidad.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Registro de los envíos de códigos de correo de un usuario.
 */
@Document(collection = "envios_codigo_correo")
public class RegistroEnviosCodigoCorreo {

    @Id
    private String usuarioId;

    private List<Instant> fechasEnvio;

    private long revision;

    protected RegistroEnviosCodigoCorreo() {
    }

    public RegistroEnviosCodigoCorreo(
            String usuarioId,
            List<Instant> fechasEnvio,
            long revision) {
        this.usuarioId = usuarioId;
        this.fechasEnvio = new ArrayList<>(fechasEnvio);
        this.revision = revision;
    }

    public String getUsuarioId() {
        return usuarioId;
    }

    public List<Instant> getFechasEnvio() {
        return fechasEnvio;
    }

    public long getRevision() {
        return revision;
    }
}
