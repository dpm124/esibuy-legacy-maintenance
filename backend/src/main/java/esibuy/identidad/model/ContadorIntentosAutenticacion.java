package esibuy.identidad.model;

import java.time.Instant;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Contador de intentos de autenticación asociado
 * a una cuenta o IP, un factor y una ventana temporal o bloqueo progresivo.
 */
@Document(collection = "contadores_intentos_autenticacion")
public class ContadorIntentosAutenticacion {

    @Id
    private String id;

    private int intentos;

    private Instant primerIntento;

    private Instant ultimoIntento;

    private Instant bloqueadoHasta;

    private int nivelBloqueo;

    private boolean postBloqueoPendiente;

    @Indexed(expireAfter = "0s")
    private Instant fechaEliminacion;

    public ContadorIntentosAutenticacion() {
    }

    public ContadorIntentosAutenticacion(String id, int intentos, Instant primerIntento, Instant ultimoIntento,
            Instant bloqueadoHasta, int nivelBloqueo, Instant fechaEliminacion) {
        this.id = id;
        this.intentos = intentos;
        this.primerIntento = primerIntento;
        this.ultimoIntento = ultimoIntento;
        this.bloqueadoHasta = bloqueadoHasta;
        this.nivelBloqueo = nivelBloqueo;
        this.fechaEliminacion = fechaEliminacion;
        this.postBloqueoPendiente = false;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public int getIntentos() {
        return intentos;
    }

    public void setIntentos(int intentos) {
        this.intentos = intentos;
    }

    public Instant getPrimerIntento() {
        return primerIntento;
    }

    public void setPrimerIntento(Instant primerIntento) {
        this.primerIntento = primerIntento;
    }

    public Instant getUltimoIntento() {
        return ultimoIntento;
    }

    public void setUltimoIntento(Instant ultimoIntento) {
        this.ultimoIntento = ultimoIntento;
    }

    public Instant getBloqueadoHasta() {
        return bloqueadoHasta;
    }

    public void setBloqueadoHasta(Instant bloqueadoHasta) {
        this.bloqueadoHasta = bloqueadoHasta;
    }

    public int getNivelBloqueo() {
        return nivelBloqueo;
    }

    public void setNivelBloqueo(int nivelBloqueo) {
        this.nivelBloqueo = nivelBloqueo;
    }

    public boolean isPostBloqueoPendiente() {
        return postBloqueoPendiente;
    }

    public void setPostBloqueoPendiente(boolean postBloqueoPendiente) {
        this.postBloqueoPendiente = postBloqueoPendiente;
    }

    public Instant getFechaEliminacion() {
        return fechaEliminacion;
    }

    public void setFechaEliminacion(Instant fechaEliminacion) {
        this.fechaEliminacion = fechaEliminacion;
    }

    public boolean estaBloqueado(Instant ahora) {
        return bloqueadoHasta != null && ahora.isBefore(bloqueadoHasta);
    }
}
