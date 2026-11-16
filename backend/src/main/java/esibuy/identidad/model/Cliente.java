package esibuy.identidad.model;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "clientes")
public class Cliente {

    @Id
    private String id;

    private String usuarioId;

    private LocalDate fechaNacimiento;
    private String dni;
    private String telefono;
    private TipoCliente tipoCliente;
    private Set<String> categoriasFavoritas = new HashSet<>();


    // Constructores, getters y setters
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
    public LocalDate getFechaNacimiento() {
        return fechaNacimiento;
    }
    public void setFechaNacimiento(LocalDate fechaNacimiento) {
        this.fechaNacimiento = fechaNacimiento;
    }
    public String getDni() {
        return dni;
    }
    public void setDni(String dni) {
        this.dni = dni;
    }
    public String getTelefono() {
        return telefono;
    }
    public void setTelefono(String telefono) {
        this.telefono = telefono;
    }
    public TipoCliente getTipoCliente() {
        return tipoCliente;
    }
    public void setTipoCliente(TipoCliente tipoCliente) {
        this.tipoCliente = tipoCliente;
    }
    
    public Set<String> getCategoriasFavoritas() {
        if (categoriasFavoritas == null) {
            categoriasFavoritas = new HashSet<>();
        }
        return categoriasFavoritas;
    }

    public void setCategoriasFavoritas(Set<String> categoriasFavoritas) {
        if (categoriasFavoritas != null) {
            this.categoriasFavoritas = new HashSet<>(categoriasFavoritas);
        } else {
            this.categoriasFavoritas = new HashSet<>();
        }
    }
    
}
