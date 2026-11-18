package esibuy.tienda.controller;

import java.security.Principal;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import esibuy.tienda.dto.ValoracionesVendedorDto;
import esibuy.tienda.service.ValoracionVendedorService;

/*
Valoraciones de los productos del vendedor autenticado (PBI 286): su nota media y los diez productos
mejor y peor valorados. El vendedor se identifica por su sesión, igual que en PedidoVendedorController,
y solo ve las valoraciones de su propia tienda.
*/
@RestController
@RequestMapping("/api/vendedor/valoraciones")
@PreAuthorize("hasRole('VENDEDOR')")
public class ValoracionVendedorController {

    private final ValoracionVendedorService valoracionVendedorService;

    public ValoracionVendedorController(ValoracionVendedorService valoracionVendedorService) {
        this.valoracionVendedorService = valoracionVendedorService;
    }

    /**
     * Qué: Consulta las valoraciones de la tienda del vendedor.
     * Para qué: Mostrarle su nota media y sus productos mejor y peor valorados (PBI 286).
     * Cómo: Obtiene el id de la sesión y delega en ValoracionVendedorService.
     */
    @GetMapping
    public ValoracionesVendedorDto consultarValoraciones(Principal vendedor) {
        return valoracionVendedorService.obtenerValoraciones(vendedor.getName());
    }
}