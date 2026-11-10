package esibuy.tienda.controller;

import java.security.Principal;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import esibuy.tienda.dto.ValoracionPeticionDto;
import esibuy.tienda.dto.ValoracionProductoDto;
import esibuy.tienda.dto.ValoracionRespuestaDto;
import esibuy.tienda.service.ValoracionService;
import jakarta.validation.Valid;

/*
Valoración de productos desde su detalle del catálogo (HU-19). Solo los clientes pueden usarla; el
cliente se identifica por su sesión (Principal), nunca por un dato enviado en la petición.
*/
@RestController
@RequestMapping("/api/productos/catalogo/{idProducto}/valoracion")
@PreAuthorize("hasRole('CLIENTE')")
public class ValoracionController {

    private final ValoracionService valoracionService;

    public ValoracionController(ValoracionService valoracionService) {
        this.valoracionService = valoracionService;
    }

    /**
     * Qué: Devuelve la media de valoraciones del producto y si el cliente puede valorarlo.
     * Para qué: Que el detalle pinte las estrellas y el widget correcto (valorar, ya valorado, no disponible).
     * Cómo: Obtiene el id del cliente de la sesión y delega en ValoracionService.
     */
    @GetMapping
    public ValoracionProductoDto consultarValoracion(@PathVariable String idProducto, Principal cliente) {
        return valoracionService.consultarValoracion(cliente.getName(), idProducto);
    }

    /**
     * Qué: Registra la valoración del cliente a un producto que ha recibido.
     * Para qué: Compartir su opinión con otros clientes (HU-19).
     * Cómo: Valida la puntuación (1 a 5), delega en ValoracionService y responde 201 con la valoración.
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ValoracionRespuestaDto valorarProducto(@PathVariable String idProducto,
            @Valid @RequestBody ValoracionPeticionDto peticion, Principal cliente) {
        return valoracionService.valorarProducto(cliente.getName(), idProducto, peticion.puntuacion());
    }
}
