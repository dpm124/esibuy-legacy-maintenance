
package esibuy.tienda.controller;

import esibuy.tienda.model.ListaProductos;
import esibuy.tienda.service.ListaProductosService;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/listas")
public class ListaProductosController {

    private final ListaProductosService listaService;

    public ListaProductosController(ListaProductosService listaService) {
        this.listaService = listaService;
    }

    // HU-23: Obtener todas las listas del cliente.
    @GetMapping
    public List<ListaProductos> obtenerListas(
            Authentication autenticacion) {

        String usuarioId = autenticacion.getName(); //obtiene el id del usuario autenticado mediante el filtro de sesión

        return listaService.obtenerListas(usuarioId);
    }

    // Obtener la lista de Favoritos.
    @GetMapping("/favoritos")
    public ListaProductos obtenerFavoritos(
            Authentication autenticacion) {

        String usuarioId = autenticacion.getName();

        return listaService.obtenerFavoritos(usuarioId);
    }

    // HU-22: Crear una lista personalizada.
    @PostMapping
    public ListaProductos crearLista(
            @RequestBody CrearListaDTO datos,
            Authentication autenticacion) {

        String usuarioId = autenticacion.getName();

        return listaService.crearLista(
                usuarioId, datos.getNombre()
        );
    }

    // HU-24: Renombrar una lista personalizada.
    @PutMapping("/{listaId}")
    public ListaProductos renombrarLista(
            @PathVariable String listaId,
            @RequestBody CrearListaDTO datos,
            Authentication autenticacion) {

        String usuarioId = autenticacion.getName();

        return listaService.renombrarLista(
                usuarioId, listaId, datos.getNombre()
        );
    }



    // Añadir un producto a una lista o a Favoritos.
    @PostMapping("/{listaId}/productos/{productoId}")
    public ListaProductos anadirProducto(
            @PathVariable String listaId,
            @PathVariable String productoId,
            Authentication autenticacion) {

        String usuarioId = autenticacion.getName();

        return listaService.anadirProducto(
                usuarioId, listaId, productoId
        );
    }

    // Quitar un producto de una lista o de Favoritos.
    @DeleteMapping("/{listaId}/productos/{productoId}")
    public ListaProductos eliminarProducto(
            @PathVariable String listaId,
            @PathVariable String productoId,
            Authentication autenticacion) {

        String usuarioId = autenticacion.getName();

        return listaService.eliminarProducto(
                usuarioId, listaId, productoId
        );
    }

    // HU-30: Eliminar una lista personalizada del cliente autenticado.
    @DeleteMapping("/{listaId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminarLista(
            @PathVariable String listaId,
            Authentication autenticacion) {

        String usuarioId = autenticacion.getName();
        listaService.eliminarLista(usuarioId, listaId);
    }

    // DTO para recibir el nombre de una lista.
    public static class CrearListaDTO {

        private String nombre;

        public CrearListaDTO() {
             // Constructor vacío necesario para que Jackson cree el objeto al leer el JSON de la petición
        }

        public String getNombre() {
            return nombre;
        }

        public void setNombre(String nombre) {
            this.nombre = nombre;
        }
    }
}
