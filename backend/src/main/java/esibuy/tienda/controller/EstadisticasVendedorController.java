package esibuy.tienda.controller;

import java.security.Principal;
import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import esibuy.tienda.dto.EstadisticaProductoDto;
import esibuy.tienda.service.EstadisticasService;

@RestController
@RequestMapping("/api/vendedor/estadisticas/productos")
@PreAuthorize("hasRole('VENDEDOR')")
public class EstadisticasVendedorController {

    private final EstadisticasService estadisticasService;

    public EstadisticasVendedorController(EstadisticasService estadisticasService) {
        this.estadisticasService = estadisticasService;
    }

    /**
     * Qué: Devuelve los productos más vendidos del vendedor autenticado.
     * Para qué: Permitir consultar hasta diez productos ordenados por unidades vendidas (HDU 22.1).
     * Cómo: Obtiene la identidad de la sesión y delega el cálculo en EstadisticasService.
     */
    @GetMapping("/mas-vendidos")
    public List<EstadisticaProductoDto> obtenerMasVendidos(Principal vendedor) {
        return estadisticasService.obtenerMasVendidos(vendedor.getName());
    }

    /**
     * Qué: Devuelve los productos menos vendidos del vendedor autenticado.
     * Para qué: Permitir consultar hasta diez productos, incluidos los que no han vendido unidades (HDU 22.1).
     * Cómo: Obtiene la identidad de la sesión y delega el cálculo en EstadisticasService.
     */
    @GetMapping("/menos-vendidos")
    public List<EstadisticaProductoDto> obtenerMenosVendidos(Principal vendedor) {
        return estadisticasService.obtenerMenosVendidos(vendedor.getName());
    }
}
