package esibuy.identidad.model;

import java.time.Instant;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Registro de un evento de bloqueo para revisión administrativa.
 *
 * Conforme a la política de seguridad, no incluye contraseñas,
 * códigos ni datos personales en claro.
 */
@Document(collection = "registros_bloqueos")
public class RegistroBloqueo {

    @Id
    private String id;

    @Indexed
    private String factor;

    @Indexed
    private String identificadorAnonimizado;

    private int nivelBloqueo;

    private long duracionSegundos;

    @Indexed
    private Instant fechaBloqueo;

    private Instant bloqueadoHasta;

    private String tipoBloqueo;

    public RegistroBloqueo() {
    }

    public RegistroBloqueo(
            String factor,
            String identificadorAnonimizado,
            int nivelBloqueo,
            long duracionSegundos,
            Instant fechaBloqueo,
            Instant bloqueadoHasta,
            String tipoBloqueo) {
        this.factor = factor;
        this.identificadorAnonimizado = identificadorAnonimizado;
        this.nivelBloqueo = nivelBloqueo;
        this.duracionSegundos = duracionSegundos;
        this.fechaBloqueo = fechaBloqueo;
        this.bloqueadoHasta = bloqueadoHasta;
        this.tipoBloqueo = tipoBloqueo;
    }

    public String getId() {
        return id;
    }

    public String getFactor() {
        return factor;
    }

    public void setFactor(String factor) {
        this.factor = factor;
    }

    public String getIdentificadorAnonimizado() {
        return identificadorAnonimizado;
    }

    public void setIdentificadorAnonimizado(String identificadorAnonimizado) {
        this.identificadorAnonimizado = identificadorAnonimizado;
    }

    public int getNivelBloqueo() {
        return nivelBloqueo;
    }

    public void setNivelBloqueo(int nivelBloqueo) {
        this.nivelBloqueo = nivelBloqueo;
    }

    public long getDuracionSegundos() {
        return duracionSegundos;
    }

    public void setDuracionSegundos(long duracionSegundos) {
        this.duracionSegundos = duracionSegundos;
    }

    public Instant getFechaBloqueo() {
        return fechaBloqueo;
    }

    public void setFechaBloqueo(Instant fechaBloqueo) {
        this.fechaBloqueo = fechaBloqueo;
    }

    public Instant getBloqueadoHasta() {
        return bloqueadoHasta;
    }

    public void setBloqueadoHasta(Instant bloqueadoHasta) {
        this.bloqueadoHasta = bloqueadoHasta;
    }

    public String getTipoBloqueo() {
        return tipoBloqueo;
    }

    public void setTipoBloqueo(String tipoBloqueo) {
        this.tipoBloqueo = tipoBloqueo;
    }
}
