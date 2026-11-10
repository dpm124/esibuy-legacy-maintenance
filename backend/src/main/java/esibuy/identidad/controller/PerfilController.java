package esibuy.identidad.controller;

import java.security.Principal;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import esibuy.identidad.dto.ModificarPerfilPeticion;
import esibuy.identidad.dto.PerfilClienteDto;
import esibuy.identidad.service.PerfilService;
import jakarta.validation.Valid;

/**
 * HU-03 y HU-35: perfil del cliente autenticado. Solo hay rutas "del propio
 * usuario": el id sale de la
 * sesión (Principal), de modo que un cliente nunca puede consultar ni cambiar
 * el perfil de otra persona.
 */
@RestController
@RequestMapping("/api/perfil")
public class PerfilController {

    private final PerfilService perfilService;

    public PerfilController(PerfilService perfilService) {
        this.perfilService = perfilService;
    }

    /**
     * Qué: Endpoint GET /api/perfil: devuelve el perfil del cliente autenticado.
     * Para qué: Alimentar la página "Mi perfil" (HU-03).
     * Cómo: Exige rol CLIENTE y usa el id de la sesión (Principal), de modo que
     * nadie consulta el
     * perfil de otra persona.
     */
    @GetMapping
    @PreAuthorize("hasRole('CLIENTE')")
    public PerfilClienteDto obtenerPerfil(Principal cliente) {
        return perfilService.obtenerPerfil(cliente.getName());
    }

    /**
     * Qué: Endpoint PUT /api/perfil: modifica el perfil del cliente autenticado.
     * Para qué: Guardar los cambios de la página "Mi perfil" (HU-35).
     * Cómo: Valida el cuerpo con @Valid, exige rol CLIENTE y delega en
     * PerfilService con el id de la
     * sesión.
     */
    @PutMapping
    @PreAuthorize("hasRole('CLIENTE')")
    public PerfilClienteDto modificarPerfil(@Valid @RequestBody ModificarPerfilPeticion peticion,
            Principal cliente) {
        return perfilService.modificarPerfil(cliente.getName(), peticion);
    }
}
