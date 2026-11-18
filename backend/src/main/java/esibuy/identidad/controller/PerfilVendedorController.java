package esibuy.identidad.controller;

import java.security.Principal;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import esibuy.identidad.dto.ModificarPerfilVendedorPeticion;
import esibuy.identidad.dto.PerfilVendedorDto;
import esibuy.identidad.service.PerfilVendedorService;
import jakarta.validation.Valid;

/**
 * Controlador del perfil del vendedor (HDU 332).
 *
 * Permite al vendedor autenticado consultar y editar sus propios datos desde "Mi cuenta".
 */
@RestController
@RequestMapping("/api/vendedores/mi-cuenta")
@PreAuthorize("hasRole('VENDEDOR')")
public class PerfilVendedorController {

    private final PerfilVendedorService perfilVendedorService;

    public PerfilVendedorController(PerfilVendedorService perfilVendedorService) {
        this.perfilVendedorService = perfilVendedorService;
    }

    /**
     * Qué: Devuelve el perfil del vendedor autenticado.
     * Para qué: Rellenar el formulario de "Mi cuenta" (HDU 332).
     * Cómo: Toma el id de la sesión (Principal) y delega en el servicio.
     */
    @GetMapping
    public PerfilVendedorDto obtenerPerfil(Principal vendedor) {
        return perfilVendedorService.obtenerPerfil(vendedor.getName());
    }

    /**
     * Qué: Guarda los datos editados del perfil del vendedor autenticado.
     * Para qué: Permitir que el vendedor modifique su perfil (HDU 332).
     * Cómo: Valida la petición con Bean Validation, toma el id de la sesión y delega en el servicio.
     */
    @PutMapping
    public PerfilVendedorDto modificarPerfil(
            @Valid @RequestBody ModificarPerfilVendedorPeticion peticion, Principal vendedor) {
        return perfilVendedorService.modificarPerfil(vendedor.getName(), peticion);
    }
}
