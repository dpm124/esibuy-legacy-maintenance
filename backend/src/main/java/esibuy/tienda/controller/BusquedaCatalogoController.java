package esibuy.tienda.controller;

import java.math.BigDecimal;
import java.security.Principal;
import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import esibuy.tienda.dto.FiltroCatalogoDto;
import esibuy.tienda.dto.ProductoCatalogoDto;
import esibuy.tienda.service.BusquedaCatalogoService;

/**
 * HU-16: endpoint para buscar y filtrar el catálogo del cliente.
 *
 * Qué: expone GET /api/productos/catalogo/buscar, que devuelve los productos
 * del catálogo que cumplen los filtros
 * recibidos como parámetros de la URL.
 * Para qué: que el frontend del cliente pueda buscar por nombre y filtrar por
 * categoría, precio, valoración,
 * disponibilidad y favoritos, combinándolos.
 * Cómo: lee los filtros (todos opcionales) de la query string, los agrupa en un
 * FiltroCatalogo y delega en
 * BusquedaCatalogoService. El cliente se identifica por el token de su sesión
 * (Principal), igual que en el
 * resto del catálogo.
 * La autorización se establece explícitamente en
 * ConfiguracionSeguridad, permitiendo únicamente el rol CLIENTE.
 */
@RestController
@RequestMapping("/api/productos")
public class BusquedaCatalogoController {

    private final BusquedaCatalogoService busquedaCatalogoService;

    /**
     * Qué: recibe el servicio de búsqueda.
     * Para qué: Spring lo inyecta al crear el controlador.
     * Cómo: lo guarda para delegar en él cada petición.
     *
     * @param busquedaCatalogoService servicio que aplica los filtros de la HU-16
     */
    public BusquedaCatalogoController(BusquedaCatalogoService busquedaCatalogoService) {
        this.busquedaCatalogoService = busquedaCatalogoService;
    }

    /**
     * Qué: busca y filtra el catálogo del cliente autenticado.
     * Para qué: resolver la HU-16 desde una única petición GET con los criterios en
     * la URL.
     * Cómo: cada parámetro es opcional; si falta, ese filtro no se aplica (así, sin
     * parámetros, devuelve el
     * catálogo completo). Construye el FiltroCatalogo y se lo pasa al servicio
     * junto con el id del cliente
     * (Principal.getName(), el id de usuario de la sesión).
     *
     * @param nombre         texto a buscar en el nombre del producto (opcional)
     * @param categoria      nombre de la categoría por la que filtrar (opcional)
     * @param precioMin      precio mínimo incluido (opcional)
     * @param precioMax      precio máximo incluido (opcional)
     * @param valoracionMin  valoración media mínima en estrellas, 1 a 5 (opcional)
     * @param disponibilidad "HOLGADO" o "POCO" según el nivel de stock (opcional)
     * @param soloFavoritos  true para mostrar solo los favoritos del cliente (por
     *                       defecto false)
     * @param cliente        usuario de la sesión, que aporta su id
     * @return los productos del catálogo que cumplen los criterios
     */
    @GetMapping("/catalogo/buscar")
    public List<ProductoCatalogoDto> buscar(
            @RequestParam(required = false) String nombre,
            @RequestParam(required = false) String categoria,
            @RequestParam(required = false) BigDecimal precioMin,
            @RequestParam(required = false) BigDecimal precioMax,
            @RequestParam(required = false) Integer valoracionMin,
            @RequestParam(required = false) String disponibilidad,
            @RequestParam(required = false, defaultValue = "false") boolean soloFavoritos,
            Principal cliente) {

        FiltroCatalogoDto filtro = new FiltroCatalogoDto(
                nombre, categoria, precioMin, precioMax, valoracionMin, disponibilidad, soloFavoritos);

        return busquedaCatalogoService.buscar(cliente.getName(), filtro);
    }
}
