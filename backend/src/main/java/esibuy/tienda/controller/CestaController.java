package esibuy.tienda.controller;

import java.security.Principal;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import esibuy.tienda.dto.AnadirProductoDto;
import esibuy.tienda.dto.CantidadPeticionDto;
import esibuy.tienda.dto.CestaRespuestaDto;
import esibuy.tienda.service.CestaService;
import jakarta.validation.Valid;

/*
Controlador de la cesta del cliente (HU-39). La cesta es el pedido EN_PROCESO del cliente en cada
tienda, así que el cliente puede tener varias, una por vendedor. El cliente se identifica por su
sesión igual que el vendedor en ProductoController.
*/
@RestController
@RequestMapping("/api/cesta")
@PreAuthorize("hasRole('CLIENTE')")
public class CestaController {

    private final CestaService cestaService;

    public CestaController(CestaService cestaService) {
        this.cestaService = cestaService;
    }

    /**
     * Qué: Devuelve las cestas abiertas del cliente, una por tienda.
     * Para qué: Pintar la pantalla de la cesta y el contador de la cabecera (HU-39).
     * Cómo: Obtiene el id de la sesión y delega en CestaService.
     */
    @GetMapping
    public CestaRespuestaDto obtenerCesta(Principal cliente) {
        return cestaService.obtenerCesta(cliente.getName());
    }

    /**
     * Qué: Añade un producto a la cesta de su tienda.
     * Para qué: Permitir comprar desde el catálogo (HU-39).
     * Cómo: Valida la petición con @Valid y delega en CestaService, que crea la cesta si no existe.
     */
    @PostMapping("/lineas")
    public CestaRespuestaDto anadirProducto(@Valid @RequestBody AnadirProductoDto peticion, Principal cliente) {
        return cestaService.anadirProducto(cliente.getName(), peticion);
    }

    /**
     * Qué: Cambia la cantidad de un producto que ya está en la cesta.
     * Para qué: Ajustar la compra con los botones + y − (HU-39).
     * Cómo: Valida la cantidad con @Valid y delega en CestaService, que comprueba el stock.
     */
    @PutMapping("/lineas/{productoId}")
    public CestaRespuestaDto modificarCantidad(
            @PathVariable String productoId,
            @Valid @RequestBody CantidadPeticionDto peticion,
            Principal cliente) {
        return cestaService.modificarCantidad(cliente.getName(), productoId, peticion.cantidad());
    }

    /**
     * Qué: Quita un producto de la cesta.
     * Para qué: Permitir que el cliente descarte lo que ya no quiere (HU-39).
     * Cómo: Delega en CestaService, que borra la cesta entera si se queda sin productos.
     */
    @DeleteMapping("/lineas/{productoId}")
    public CestaRespuestaDto eliminarProducto(@PathVariable String productoId, Principal cliente) {
        return cestaService.eliminarProducto(cliente.getName(), productoId);
    }
}