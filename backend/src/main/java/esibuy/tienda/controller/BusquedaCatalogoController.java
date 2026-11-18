package esibuy.tienda.controller;

import java.math.BigDecimal;
import java.security.Principal;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import esibuy.tienda.dto.FiltroCatalogoDto;
import esibuy.tienda.dto.ProductoCatalogoDto;
import esibuy.tienda.service.BusquedaCatalogoService;
import esibuy.tienda.service.ProductoService;

/**
 * HU-16: endpoint paginado para buscar y filtrar el catálogo del cliente.
 *
 * Qué: expone GET /api/productos/catalogo/buscar, que devuelve una página de productos
 * del catálogo que cumplen los filtros recibidos como parámetros de la URL.
 * Para qué: que el frontend del cliente pueda buscar por nombre y filtrar por
 * categoría, precio, valoración, disponibilidad y favoritos de forma escalable.
 * Cómo: lee los filtros (todos opcionales) y la paginación (page, size, sort) de la query string,
 * construye FiltroCatalogoDto y delega en BusquedaCatalogoService.
 * La autorización se establece explícitamente en ConfiguracionSeguridad, permitiendo únicamente el rol CLIENTE.
 */
@RestController
@RequestMapping("/api/productos")
public class BusquedaCatalogoController {

    private final BusquedaCatalogoService busquedaCatalogoService;

    public BusquedaCatalogoController(BusquedaCatalogoService busquedaCatalogoService) {
        this.busquedaCatalogoService = busquedaCatalogoService;
    }

    /**
     * Qué: busca y filtra el catálogo del cliente autenticado de forma paginada.
     *
     * @param nombre         texto a buscar en el nombre del producto (opcional)
     * @param categoria      nombre de la categoría por la que filtrar (opcional)
     * @param precioMin      precio mínimo incluido (opcional)
     * @param precioMax      precio máximo incluido (opcional)
     * @param valoracionMin  valoración media mínima en estrellas, 1 a 5 (opcional)
     * @param disponibilidad "HOLGADO" o "POCO" según el nivel de stock (opcional)
     * @param soloFavoritos  true para mostrar solo los favoritos del cliente (por defecto false)
     * @param pageable       parámetros de paginación (page, size, sort)
     * @param cliente        usuario de la sesión, que aporta su id
     * @return página de productos del catálogo que cumplen los criterios
     */
    @GetMapping("/catalogo/buscar")
    public Page<ProductoCatalogoDto> buscar(
            @RequestParam(required = false) String nombre,
            @RequestParam(required = false) String categoria,
            @RequestParam(required = false) BigDecimal precioMin,
            @RequestParam(required = false) BigDecimal precioMax,
            @RequestParam(required = false) Integer valoracionMin,
            @RequestParam(required = false) String disponibilidad,
            @RequestParam(required = false, defaultValue = "false") boolean soloFavoritos,
            @PageableDefault(size = ProductoService.TAMANO_PAGINA_DEFECTO) Pageable pageable,
            Principal cliente) {

        FiltroCatalogoDto filtro = new FiltroCatalogoDto(
                nombre, categoria, precioMin, precioMax, valoracionMin, disponibilidad, soloFavoritos);

        return busquedaCatalogoService.buscar(cliente.getName(), filtro, pageable);
    }
}
