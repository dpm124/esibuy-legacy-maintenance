package esibuy.tienda.controller;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import esibuy.tienda.dto.EstadisticaProductoDto;
import esibuy.tienda.dto.ProductoValoradoDto;
import esibuy.tienda.dto.VendedorValoradoDto;
import esibuy.tienda.service.EstadisticasService;

@RestController
@RequestMapping("/api/admin/estadisticas")
@PreAuthorize("hasRole('ADMIN')")
public class EstadisticasAdminController {

    private final EstadisticasService estadisticasService;

    public EstadisticasAdminController(EstadisticasService estadisticasService) {
        this.estadisticasService = estadisticasService;
    }

    /**
     * Qué: Devuelve el ranking global de productos más vendidos.
     * Para qué: Permitir al equipo administrador consultar los diez primeros productos (HDU 45.1).
     * Cómo: Spring Security limita el endpoint al rol ADMIN y el servicio agrega las ventas de la plataforma.
     */
    @GetMapping("/productos/mas-vendidos")
    public List<EstadisticaProductoDto> obtenerMasVendidosGlobales() {
        return estadisticasService.obtenerMasVendidosGlobales();
    }

    /**
     * Qué: Devuelve el ranking global de productos mejor valorados.
     * Para qué: Permitir al equipo administrador consultar los diez productos con mayor nota media (HU 45.2).
     * Cómo: Spring Security limita el endpoint al rol ADMIN y el servicio agrega las valoraciones de la plataforma.
     */
    @GetMapping("/productos/mejor-valorados")
    public List<ProductoValoradoDto> obtenerMejorValoradosGlobales() {
        return estadisticasService.obtenerMejorValoradosGlobales();
    }

    /**
     * Qué: Devuelve el ranking global de vendedores mejor valorados.
     * Para qué: Permitir al equipo administrador consultar los diez comercios con mayor nota media (HU 45.3).
     * Cómo: Spring Security limita el endpoint al rol ADMIN y el servicio agrega las valoraciones de sus productos.
     */
    @GetMapping("/vendedores/mejor-valorados")
    public List<VendedorValoradoDto> obtenerVendedoresMejorValoradosGlobales() {
        return estadisticasService.obtenerVendedoresMejorValoradosGlobales();
    }
}
