
package esibuy.identidad.controller;

import java.security.Principal;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import esibuy.identidad.service.BajaVendedorService;

/**
 * Controlador de baja de vendedores (HU-37).
 *
 * Permite eliminar la cuenta del vendedor autenticado,
 * sus datos personales y sus productos, siempre que
 * no tenga pedidos pendientes de gestionar.
 */
@RestController
@RequestMapping("/api/vendedores")
public class BajaVendedorController {

    private final BajaVendedorService bajaVendedorService;

    public BajaVendedorController(
            BajaVendedorService bajaVendedorService) {
        this.bajaVendedorService = bajaVendedorService;
    }

    /**
     * Qué: Solicita la baja definitiva del vendedor autenticado.
     * Para qué: Permitir que un vendedor elimine su cuenta (HU-37).
     * Cómo: Comprueba el rol, obtiene el identificador desde la
     * sesión autenticada y delega la operación al servicio.
     *
     * @param vendedor identidad del vendedor autenticado
     */
    @DeleteMapping("/mi-cuenta")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('VENDEDOR')")
    public void darDeBaja(Principal vendedor) {
        bajaVendedorService.darDeBaja(vendedor.getName());
    }
}
