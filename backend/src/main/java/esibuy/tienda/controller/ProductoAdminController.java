
package esibuy.tienda.controller;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import esibuy.tienda.dto.ProductoAdminResumenDto;
import esibuy.tienda.service.ProductoAdminService;
import esibuy.tienda.service.ProductoService;

@RestController
@RequestMapping("/api/admin/productos")
@PreAuthorize("hasRole('ADMIN')")
public class ProductoAdminController {

    private final ProductoAdminService productoAdminService;

    public ProductoAdminController(ProductoAdminService productoAdminService) {
        this.productoAdminService = productoAdminService;
    }

    /**
     * Qué: Consulta productos para el panel de administración.
     * Para qué: Permitir la revisión del catálogo con filtros opcionales.
     * Cómo: Spring Security verifica el rol ADMIN autenticado.
     *      No se aceptan cabeceras del cliente para determinar permisos.
     */
    @GetMapping
    public Page<ProductoAdminResumenDto> obtenerProductos(
            @RequestParam(required = false) Boolean disponible,
            @RequestParam(required = false) String estadoVendedor,
            @RequestParam(required = false) String nombreVendedor,
            @RequestParam(required = false) String busqueda,
            @PageableDefault(size = ProductoService.TAMANO_PAGINA_DEFECTO) Pageable pageable) {
        return productoAdminService.obtenerProductos(
                disponible,
                estadoVendedor,
                nombreVendedor,
                busqueda,
                pageable);
    }
}
