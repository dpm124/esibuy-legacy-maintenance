package esibuy.identidad.model;

import java.time.Instant;
import java.util.Objects;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * Proceso temporal de autenticación multifactor.
 *
 * No representa una sesión autenticada y no concede permisos
 * sobre los recursos protegidos de ESIBuy.
 *
 * El token del proceso se almacena exclusivamente mediante
 * su hash, nunca en claro.
 */
@Document(collection = "autenticaciones_pendientes")
public class AutenticacionPendiente {

    @Id
    private String id;

    @Field(targetType = FieldType.OBJECT_ID)
    private String usuarioId;

    @Indexed(unique = true)
    private String hashTokenProceso;

    private EstadoAutenticacion estado;

    private Instant fechaCreacion;
    private Instant fechaExpiracion;

    private int intentosFallidos;

    private String verificadorCodigoCorreo;
    private Instant fechaExpiracionCodigoCorreo;
    private boolean codigoCorreoConsumido;

    /** Número máximo de verificaciones fallidas por proceso. */
    public static final int MAX_INTENTOS_FALLIDOS = 5;

    protected AutenticacionPendiente() {
        // Constructor requerido por Spring Data MongoDB.
    }

    /**
     * Crea un proceso temporal para un usuario.
     *
     * @param usuarioId identificador del usuario
     * @param hashTokenProceso hash del token temporal
     * @param estado estado inicial del proceso
     * @param fechaCreacion instante de creación
     * @param fechaExpiracion instante máximo de validez
     */
    public AutenticacionPendiente(
            String usuarioId,
            String hashTokenProceso,
            EstadoAutenticacion estado,
            Instant fechaCreacion,
            Instant fechaExpiracion) {

        this.usuarioId = Objects.requireNonNull(usuarioId);
        this.hashTokenProceso = Objects.requireNonNull(hashTokenProceso);
        this.estado = Objects.requireNonNull(estado);
        this.fechaCreacion = Objects.requireNonNull(fechaCreacion);
        this.fechaExpiracion = Objects.requireNonNull(fechaExpiracion);

        this.intentosFallidos = 0;
        this.codigoCorreoConsumido = false;
    }

    
    /**
     * Comprueba que el proceso no esté consumido, no haya caducado
     * y no haya agotado sus intentos de verificación.
     *
     * @param ahora instante utilizado para comprobar la caducidad
     * @return true si el proceso puede continuar
     */
    public boolean estaVigente(Instant ahora) {
        return estado != EstadoAutenticacion.CONSUMIDA
                && intentosFallidos < MAX_INTENTOS_FALLIDOS
                && ahora.isBefore(fechaExpiracion);
    }


    public String getId() {
        return id;
    }

    public String getUsuarioId() {
        return usuarioId;
    }

    public String getHashTokenProceso() {
        return hashTokenProceso;
    }

    public EstadoAutenticacion getEstado() {
        return estado;
    }

    public Instant getFechaCreacion() {
        return fechaCreacion;
    }

    public Instant getFechaExpiracion() {
        return fechaExpiracion;
    }

    public int getIntentosFallidos() {
        return intentosFallidos;
    }

    public String getVerificadorCodigoCorreo() {
        return verificadorCodigoCorreo;
    }

    public Instant getFechaExpiracionCodigoCorreo() {
        return fechaExpiracionCodigoCorreo;
    }

    public boolean isCodigoCorreoConsumido() {
        return codigoCorreoConsumido;
    }
}