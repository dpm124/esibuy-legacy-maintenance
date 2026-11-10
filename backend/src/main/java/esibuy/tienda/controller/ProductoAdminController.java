
package esibuy.tienda.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import esibuy.tienda.dto.ProductoAdminResumenDto;
import esibuy.tienda.service.ProductoAdminService;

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
    public ResponseEntity<List<ProductoAdminResumenDto>> obtenerProductos(
            @RequestParam(required = false) Boolean disponible,
            @RequestParam(required = false) String estadoVendedor,
            @RequestParam(required = false) String nombreVendedor) {

        return ResponseEntity.ok(productoAdminService.obtenerProductos(
                disponible,
                estadoVendedor,
                nombreVendedor));
    }
}
