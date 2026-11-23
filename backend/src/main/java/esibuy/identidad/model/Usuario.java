package esibuy.identidad.model;

import java.time.Instant;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "usuarios")
public class Usuario {

    @Id
    private String id;

    @Indexed(unique = true)
    private String email;

    private String passwordHash;

    private RolUsuario rol;
    private EstadoUsuario estado;

    /**
     * Indica si el usuario solicita un segundo factor
     * de autenticación mediante TOTP.
     *
     * Voluntario para clientes; administradores y otros roles
     * pueden estar sujetos a políticas estrictas.
     */
    private boolean segundoFactorTotpHabilitado;

    /**
     * Indica si el usuario solicita un tercer factor
     * de autenticación mediante código por correo.
     *
     * No permite desactivar la obligación de los
     * administradores.
     */
    private boolean tercerFactorCorreoHabilitado;

    // Datos que usa el panel de administración de usuarios (pueden venir vacíos).
    private String nombre;
    private String apellidos;
    private String imagen;
    private Instant fechaRegistro;

    public Usuario() {
    }

    public Usuario(String id, String nombre, String apellidos, String email,
            RolUsuario rol, EstadoUsuario estado, Instant fechaRegistro) {
        this.id = id;
        this.nombre = nombre;
        this.apellidos = apellidos;
        this.email = email;
        this.rol = rol;
        this.estado = estado;
        this.fechaRegistro = fechaRegistro;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }

    public RolUsuario getRol() { return rol; }
    public void setRol(RolUsuario rol) { this.rol = rol; }

    public EstadoUsuario getEstado() { return estado; }
    public void setEstado(EstadoUsuario estado) { this.estado = estado; }

    public boolean estaActivo() {
        return estado == EstadoUsuario.ACTIVO;
    }

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }

    public String getApellidos() { return apellidos; }
    public void setApellidos(String apellidos) { this.apellidos = apellidos; }

    public String getImagen() { return imagen; }
    public void setImagen(String imagen) { this.imagen = imagen; }

    public Instant getFechaRegistro() { return fechaRegistro; }
    public void setFechaRegistro(Instant fechaRegistro) { this.fechaRegistro = fechaRegistro; }

    public boolean isSegundoFactorTotpHabilitado() {
        return segundoFactorTotpHabilitado;
    }

    public void setSegundoFactorTotpHabilitado(boolean segundoFactorTotpHabilitado) {
        this.segundoFactorTotpHabilitado = segundoFactorTotpHabilitado;
    }

    public boolean isSegundoFactorHabilitado() {
        return isSegundoFactorTotpHabilitado();
    }

    public void setSegundoFactorHabilitado(boolean habilitado) {
        setSegundoFactorTotpHabilitado(habilitado);
    }

    public boolean isTercerFactorCorreoHabilitado() {
        return tercerFactorCorreoHabilitado;
    }

    public void setTercerFactorCorreoHabilitado(
            boolean tercerFactorCorreoHabilitado) {
        this.tercerFactorCorreoHabilitado =
                tercerFactorCorreoHabilitado;
    }

    public boolean isTercerFactorHabilitado() {
        return isTercerFactorCorreoHabilitado();
    }

    public void setTercerFactorHabilitado(boolean habilitado) {
        setTercerFactorCorreoHabilitado(habilitado);
    }
}