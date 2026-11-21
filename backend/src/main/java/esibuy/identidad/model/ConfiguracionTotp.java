
package esibuy.identidad.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * Configuración del segundo factor TOTP de un usuario.
 *
 * El secreto TOTP debe almacenarse cifrado, nunca en texto plano.
 * La configuración solo se activa después de verificar un código
 * generado por el autenticador vinculado.
 */
@Document(collection = "configuraciones_totp")
public class ConfiguracionTotp {

    @Id
    private String id;

    /**
     * Identifica el proceso temporal autorizado para configurar
     * este autenticador.
     *
     * Se almacena el hash del token, nunca el token original.
     */
    private String hashTokenProcesoConfiguracion;

    @Indexed(unique = true)
    @Field(targetType = FieldType.OBJECT_ID)
    private String usuarioId;

    private String secretoCifrado;
    private String vectorInicializacion;

    private Instant fechaCreacion;
    private Instant fechaExpiracionConfiguracion;
    private Instant fechaActivacion;

    private Long ultimoPeriodoAceptado;

    /** Códigos de respaldo almacenados como hashes. */
    private List<String> codigosRespaldo = new ArrayList<>();

    protected ConfiguracionTotp() {
        // Constructor requerido por Spring Data MongoDB.
    }

    /**
     * Crea una configuración pendiente de activación.
     *
     * El secreto y el vector de inicialización deben proceder
     * del servicio de cifrado, nunca de datos proporcionados
     * directamente por el cliente.
     */
    public ConfiguracionTotp(
            String usuarioId,
            String secretoCifrado,
            String vectorInicializacion,
            Instant fechaCreacion,
            Instant fechaExpiracionConfiguracion,
            String hashTokenProcesoConfiguracion) {

        this.usuarioId = Objects.requireNonNull(usuarioId);
        this.secretoCifrado = Objects.requireNonNull(secretoCifrado);
        this.vectorInicializacion = Objects.requireNonNull(vectorInicializacion);
        this.fechaCreacion = Objects.requireNonNull(fechaCreacion);
        this.fechaExpiracionConfiguracion =
                Objects.requireNonNull(fechaExpiracionConfiguracion);
        this.hashTokenProcesoConfiguracion = Objects.requireNonNull(hashTokenProcesoConfiguracion);

        if (!fechaExpiracionConfiguracion.isAfter(fechaCreacion)) {
            throw new IllegalArgumentException(
                    "La expiración debe ser posterior a la creación");
        }
    }

    /** Indica si el autenticador está vinculado y activado. */
    public boolean estaActiva() {
        return fechaActivacion != null;
    }

    /** Indica si la configuración inicial puede completarse. */
    public boolean estaPendiente(Instant ahora) {
        return !estaActiva()
                && ahora.isBefore(fechaExpiracionConfiguracion);
    }

    public String getHashTokenProcesoConfiguracion() {
        return hashTokenProcesoConfiguracion;
    }

    public String getId() {
        return id;
    }

    public String getUsuarioId() {
        return usuarioId;
    }

    public String getSecretoCifrado() {
        return secretoCifrado;
    }

    public String getVectorInicializacion() {
        return vectorInicializacion;
    }

    public Instant getFechaCreacion() {
        return fechaCreacion;
    }

    public Instant getFechaExpiracionConfiguracion() {
        return fechaExpiracionConfiguracion;
    }

    public Instant getFechaActivacion() {
        return fechaActivacion;
    }

    public Long getUltimoPeriodoAceptado() {
        return ultimoPeriodoAceptado;
    }

    public List<String> getCodigosRespaldo() {
        return codigosRespaldo != null ? codigosRespaldo : List.of();
    }

    public void setCodigosRespaldo(List<String> codigosRespaldo) {
        this.codigosRespaldo = codigosRespaldo != null ? new ArrayList<>(codigosRespaldo) : new ArrayList<>();
    }
}
