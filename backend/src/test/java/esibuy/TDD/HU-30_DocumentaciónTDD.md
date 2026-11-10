# HU-30 — Documentación TDD

> **HU-30 · Eliminar lista personalizada.** Como cliente, quiero eliminar una lista personalizada para dejar de
> utilizar aquellas que ya no necesito. Dependencias: HU-22.

## Índice

1. [Parte 1: Inventario de pruebas](#parte-1-inventario-de-pruebas)
2. [Parte 2 RED: Tests ejecutables](#parte-2-red-tests-ejecutables)
3. [Parte 3 GREEN: Implementación mínima](#parte-3-green-implementacion-minima)
4. [Parte 4 REFACTOR: Mejora del código](#parte-4-refactor-mejora-del-codigo)

## Parte 1 Inventario de pruebas

```java
// Servicio (ListaProductosService.eliminarLista)
// eliminarLista_listaPropia_laElimina: el cliente elimina su lista personalizada; se borra la lista una vez
//     y no se toca el repositorio de productos (los productos del catálogo y los pedidos no se ven afectados).
// eliminarLista_listaInexistente_lanzaExcepcion: informa de que la lista no existe (404) y no borra nada.
// eliminarLista_listaFavoritos_lanzaExcepcion: la lista «Favoritos» no se puede eliminar (409) y no se borra.
// eliminarLista_listaDeOtroUsuario_lanzaExcepcion: un cliente no puede eliminar la lista de otro (403)
//     y no se borra.
```

## Parte 2 RED: Tests ejecutables

```java
package esibuy.TDD;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import esibuy.exception.AccesoDenegadoException;
import esibuy.exception.RecursoNoEncontradoException;
import esibuy.exception.ReglaUsuarioException;
import esibuy.tienda.model.ListaProductos;
import esibuy.tienda.repository.ListaProductosRepository;
import esibuy.tienda.repository.ProductoRepository;
import esibuy.tienda.service.ListaProductosService;

public class HU30CodigoTDD {

    private ListaProductosRepository listaRepository;
    private ProductoRepository productoRepository;
    private ListaProductosService listaService;

    @BeforeEach
    void configurar() {
        listaRepository = mock(ListaProductosRepository.class);
        productoRepository = mock(ProductoRepository.class);

        listaService = new ListaProductosService(
                listaRepository, productoRepository
        );
    }

    // Ciclo 1
    @Test
    @DisplayName("Un cliente puede eliminar su lista personalizada")
    void eliminarLista_listaPropia_laElimina() {
        String usuarioId = "usuario123";
        String listaId = "lista123";

        ListaProductos lista = new ListaProductos(
                usuarioId, "Mis juegos", false
        );

        when(listaRepository.findById(listaId))
                .thenReturn(Optional.of(lista));

        listaService.eliminarLista(usuarioId, listaId);

        verify(listaRepository).delete(lista);
        verifyNoInteractions(productoRepository);
    }

    // Ciclo 2
    @Test
    @DisplayName("No se puede eliminar una lista que no existe")
    void eliminarLista_listaInexistente_lanzaExcepcion() {
        String usuarioId = "usuario123";
        String listaId = "listaInexistente";

        when(listaRepository.findById(listaId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() ->
                listaService.eliminarLista(usuarioId, listaId)
        ).isInstanceOf(RecursoNoEncontradoException.class);

        verify(listaRepository, never()).delete(any(ListaProductos.class));
        verifyNoInteractions(productoRepository);
    }

    // Ciclo 3
    @Test
    @DisplayName("La lista de Favoritos no se puede eliminar")
    void eliminarLista_listaFavoritos_lanzaExcepcion() {
        String usuarioId = "usuario123";
        String listaId = "listaFavoritos";

        ListaProductos favoritos = new ListaProductos(
                usuarioId, "Favoritos", true
        );

        when(listaRepository.findById(listaId))
                .thenReturn(Optional.of(favoritos));

        assertThatThrownBy(() ->
                listaService.eliminarLista(usuarioId, listaId)
        ).isInstanceOf(ReglaUsuarioException.class);

        verify(listaRepository, never()).delete(any(ListaProductos.class));
        verifyNoInteractions(productoRepository);
    }

    // Ciclo 4: la lista es personalizada (false) para que la regla de Favoritos no interfiera
    @Test
    @DisplayName("Un cliente no puede eliminar la lista de otro cliente")
    void eliminarLista_listaDeOtroUsuario_lanzaExcepcion() {
        String usuarioId = "usuario123";
        String otroUsuarioId = "usuario456";
        String listaId = "listaAjena";

        ListaProductos listaAjena = new ListaProductos(
                otroUsuarioId, "Sus juegos", false
        );

        when(listaRepository.findById(listaId))
                .thenReturn(Optional.of(listaAjena));

        assertThatThrownBy(() ->
                listaService.eliminarLista(usuarioId, listaId)
        ).isInstanceOf(AccesoDenegadoException.class);

        verify(listaRepository, never()).delete(any(ListaProductos.class));
        verifyNoInteractions(productoRepository);
    }
}
```

## Parte 3 GREEN: Implementacion minima


```java
// backend/src/main/java/esibuy/tienda/service/ListaProductosService.java

// Ciclos 1 y 2 (GREEN): buscar la lista (404 si no existe) y borrarla. Nada más.
// Resultado: Tests run: 2, Failures: 0
public void eliminarLista(String usuarioId, String listaId) {
    ListaProductos lista = listaRepository.findById(listaId)
            .orElseThrow(() -> new RecursoNoEncontradoException(
                    "La lista no existe."
            ));

    listaRepository.delete(lista);
}

// Ciclo 3 (GREEN): se añade únicamente la regla de Favoritos.
// Resultado: Tests run: 3, Failures: 0
public void eliminarLista(String usuarioId, String listaId) {
    ListaProductos lista = listaRepository.findById(listaId)
            .orElseThrow(() -> new RecursoNoEncontradoException(
                    "La lista no existe."
            ));

    // Si la lista es de Favoritos, no se puede eliminar.
    if (lista.isEsFavoritos()) {
        throw new ReglaUsuarioException(
                "La lista de Favoritos no se puede eliminar."
        );
    }

    listaRepository.delete(lista);
}

// Ciclo 4 (GREEN): se añade únicamente la comprobación del propietario.
// Resultado: Tests run: 4, Failures: 0
public void eliminarLista(String usuarioId, String listaId) {
    ListaProductos lista = listaRepository.findById(listaId)
            .orElseThrow(() -> new RecursoNoEncontradoException(
                    "La lista no existe."
            ));

    // Si la lista no pertenece al cliente autenticado, no se puede eliminar.
    if (!lista.getUsuarioId().equals(usuarioId)) {
        throw new AccesoDenegadoException();
    }

    // Si la lista es de Favoritos, no se puede eliminar.
    if (lista.isEsFavoritos()) {
        throw new ReglaUsuarioException(
                "La lista de Favoritos no se puede eliminar."
        );
    }

    listaRepository.delete(lista);
}
```

## Parte 4 REFACTOR: Mejora del codigo
Sustituimos las dos llamadas (para comprobar la lista y el usuario por separado) por una llamada a `obtenerListaDelUsuario`:


`Tests run: 4, Failures: 0, Errors: 0`.

Antes (GREEN del ciclo 4):

```java
ListaProductos lista = listaRepository.findById(listaId)
        .orElseThrow(() -> new RecursoNoEncontradoException(
                "La lista no existe."
        ));

if (!lista.getUsuarioId().equals(usuarioId)) {
    throw new AccesoDenegadoException();
}
```

Después:

```java
ListaProductos lista = obtenerListaDelUsuario(usuarioId, listaId);
```

Código final:

```java
// backend/src/main/java/esibuy/tienda/service/ListaProductosService.java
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

// Método reutilizado (ya existente)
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
```
