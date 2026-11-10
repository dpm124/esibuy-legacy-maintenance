package esibuy.tienda.model;

import java.time.Instant;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Categoría de productos de ESIBuy (HU-26). Solo los administradores pueden gestionarlas.
 * Los nombres repetidos sin distinguir mayúsculas ("Hogar", "hogar", "HOGAR") los bloquea
 * CategoriaService; el índice único de la colección "categorias" impide los nombres idénticos.
 */
@Document(collection = "categorias")
public class Categoria {

    @Id
    private String id;

    private String nombre;

    private String descripcion;

    private Instant fechaCreacion;

    private Instant fechaModificacion;

    protected Categoria() {
        // Constructor requerido por Spring Data
    }

    public Categoria(String nombre, String descripcion) {
        this.nombre = nombre;
        this.descripcion = descripcion;
        this.fechaCreacion = Instant.now();
    }

    /**
     * Qué: Actualiza los datos editables de la categoría.
     * Para qué: Reflejar la modificación y cuándo se produjo.
     * Cómo: Asigna nombre y descripción y registra el instante actual.
     */
    public void actualizar(String nuevoNombre, String nuevaDescripcion) {
        this.nombre = nuevoNombre;
        this.descripcion = nuevaDescripcion;
        this.fechaModificacion = Instant.now();
    }

    public String getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public Instant getFechaCreacion() {
        return fechaCreacion;
    }

    public Instant getFechaModificacion() {
        return fechaModificacion;
    }
}