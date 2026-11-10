package esibuy.identidad.controller;

import java.security.Principal;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import esibuy.identidad.service.BajaClienteService;

/**
 * HU-36: baja de la cuenta del cliente autenticado. Como el resto de rutas de /api/perfil, el id sale de
 * la sesión (Principal), de modo que un cliente solo puede dar de baja su propia cuenta. La regla
 * "/api/perfil/**" de ConfiguracionSeguridad ya exige el rol CLIENTE.
 */
@RestController
@RequestMapping("/api/perfil")
public class BajaClienteController {

    private final BajaClienteService bajaClienteService;

    public BajaClienteController(BajaClienteService bajaClienteService) {
        this.bajaClienteService = bajaClienteService;
    }

    /**
     * Qué: Endpoint DELETE /api/perfil: da de baja la cuenta del cliente autenticado.
     * Para qué: Permitir que un cliente elimine su cuenta y sus datos (HU-36).
     * Cómo: Exige rol CLIENTE y delega en BajaClienteService con el id de la sesión. Responde 204 si
     *     la baja se completa, 409 si tiene pedidos en curso y 404 si el usuario ya no existe.
     */
    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('CLIENTE')")
    public void darDeBaja(Principal cliente) {
        bajaClienteService.darDeBaja(cliente.getName());
    }
}
