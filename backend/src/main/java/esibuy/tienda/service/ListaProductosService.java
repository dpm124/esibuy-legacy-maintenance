
package esibuy.tienda.service;

import esibuy.tienda.model.ListaProductos;
import esibuy.tienda.repository.ListaProductosRepository;
import esibuy.tienda.repository.ProductoRepository;
import esibuy.exception.AccesoDenegadoException;
import esibuy.exception.RecursoNoEncontradoException;
import esibuy.exception.ReglaUsuarioException;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import org.bson.types.ObjectId;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ListaProductosService {

    private final ListaProductosRepository listaRepository;
    private final ProductoRepository productoRepository;

    public ListaProductosService(
            ListaProductosRepository listaRepository,
            ProductoRepository productoRepository) {
        this.listaRepository = listaRepository;
        this.productoRepository = productoRepository;
    }

    // Crear Favoritos si el cliente todavía no la tiene.
    private ListaProductos asegurarFavoritos(String usuarioId) {
        return listaRepository
                .findByUsuarioIdAndEsFavoritosTrue(usuarioId)
                .orElseGet(() -> listaRepository.save(
                        new ListaProductos(usuarioId, "Favoritos", true)
                ));
    }

    // HU-23: Obtener todas las listas del cliente.
    public List<ListaProductos> obtenerListas(String usuarioId) {
        asegurarFavoritos(usuarioId);
        return listaRepository.findByUsuarioId(usuarioId);
    }

    // Obtener la lista de Favoritos.
    public ListaProductos obtenerFavoritos(String usuarioId) {
        return asegurarFavoritos(usuarioId);
    }

    // HU-22: Crear una lista personalizada.
    public ListaProductos crearLista(String usuarioId, String nombre) {
        asegurarFavoritos(usuarioId);

        if (nombre == null || nombre.trim().isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El nombre de la lista no puede estar vacío."
            );
        }

        nombre = nombre.trim();

        if (listaRepository.existsByUsuarioIdAndNombreIgnoreCase(
                usuarioId, nombre)) {
            throw new ReglaUsuarioException(
                    "Ya existe una lista con ese nombre."
            );
        }

        ListaProductos lista = new ListaProductos(
                usuarioId, nombre, false
        );

        return listaRepository.save(lista);
    }

    // HU-24: Cambiar el nombre de una lista personalizada.
    public ListaProductos renombrarLista(
            String usuarioId, String listaId, String nuevoNombre) {

        ListaProductos lista = obtenerListaDelUsuario(usuarioId, listaId);

        if (lista.isEsFavoritos()) {
            throw new ReglaUsuarioException(
                    "La lista de Favoritos no se puede renombrar."
            );
        }

        if (nuevoNombre == null || nuevoNombre.trim().isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El nombre de la lista no puede estar vacío."
            );
        }

        final String nombreFinal = nuevoNombre;

        boolean nombreRepetido = listaRepository
                .findByUsuarioId(usuarioId)
                .stream()
                .anyMatch(otra ->
                        !otra.getId().equals(listaId)
                        && otra.getNombre().equalsIgnoreCase(nombreFinal)
                );

        if (nombreRepetido) {
            throw new ReglaUsuarioException(
                    "Ya tienes otra lista con ese nombre."
            );
        }

        lista.setNombre(nuevoNombre);
        return listaRepository.save(lista);
    }


    // Añadir un producto a una lista o a Favoritos.
    public ListaProductos anadirProducto(
            String usuarioId, String listaId, String productoId) {

        ListaProductos lista = obtenerListaDelUsuario(usuarioId, listaId);
        comprobarProducto(productoId);

        lista.anadirProducto(productoId);
        return listaRepository.save(lista);
    }

    // Quitar un producto de una lista o de Favoritos.
    public ListaProductos eliminarProducto(
            String usuarioId, String listaId, String productoId) {

        ListaProductos lista = obtenerListaDelUsuario(usuarioId, listaId);

        lista.eliminarProducto(productoId);
        return listaRepository.save(lista);
    }

    // Buscar una lista y comprobar que pertenece al cliente autenticado.
    private ListaProductos obtenerListaDelUsuario(
            String usuarioId, String listaId) {

        ListaProductos lista = listaRepository.findById(listaId)
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "La lista no existe."
                ));

        if (!lista.getUsuarioId().equals(usuarioId)) {
            throw new AccesoDenegadoException();
        }

        return lista;
    }

    // Comprobar que el identificador corresponde a un producto existente.
    private void comprobarProducto(String productoId) {

        if (productoId == null || !ObjectId.isValid(productoId)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El identificador del producto no es válido."
            );
        }

        productoRepository.findById(new ObjectId(productoId))
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "El producto no existe."
                ));
    }


    // HU-30 (TDD): eliminar una lista del cliente.
    public void eliminarLista(String usuarioId, String listaId) {

        // Buscar la lista y comprobar que pertenece al cliente autenticado.
        ListaProductos lista = obtenerListaDelUsuario(usuarioId, listaId);

        // Si la lista es de Favoritos, no se puede eliminar.
        if (lista.isEsFavoritos()) {
            throw new ReglaUsuarioException(
                    "La lista de Favoritos no se puede eliminar."
            );
        }

        listaRepository.delete(lista);
    }
}
