package esibuy.tienda.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import java.util.ArrayList;
import java.util.List;

@Document(collection = "listas_productos")
public class ListaProductos {

    @Id
    private String id;
    
    private String usuarioId;
    
    private String nombre;
    
    private boolean esFavoritos;
    
    private List<String> productosId;

    public ListaProductos(String usuarioId, String nombre, boolean esFavoritos) {
        this.usuarioId = usuarioId;
        this.nombre = nombre;
        this.esFavoritos = esFavoritos;
        this.productosId = new ArrayList<>();
    }

    public String getId() {
        return id;
    }

    public String getUsuarioId() {
        return usuarioId;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public boolean isEsFavoritos() {
        return esFavoritos;
    }

    public List<String> getProductosId() {
        return productosId;
    }

    public void setProductosId(List<String> productosId) {
        this.productosId = productosId;
    }
    
    /**
     * Qué: Añade un producto a la lista.
     * Para qué: Mantener una única referencia por producto.
     * Cómo: Comprueba si ya existe antes de añadir su identificador.
     */
    public void anadirProducto(String productoId) {
        if (!this.productosId.contains(productoId)) {
            this.productosId.add(productoId);
        }
    }
    
    public void eliminarProducto(String productoId) {
        this.productosId.remove(productoId);
    }
}