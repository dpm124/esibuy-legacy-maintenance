/*
Controlador de los productos del vendedor.

GET /api/productos/mis-productos (HU-29: panel "Mis productos") devuelve los productos del
vendedor que ha iniciado sesión.
POST /api/productos (HU-12: alta de productos) crea un producto asociado al vendedor que ha
iniciado sesión y responde 201 con el nombre del producto creado.

El vendedor se identifica por su sesión (cabecera "Authorization: Bearer <token>"): el filtro
FiltroAutenticacionSesion pone como nombre de la autenticación el id del usuario y su rol,
y @PreAuthorize solo deja pasar a los usuarios con rol VENDEDOR.
*/

package esibuy.tienda.controller;

import java.security.Principal;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import esibuy.tienda.dto.ProductoCrearDto;
import esibuy.tienda.dto.ProductoCatalogoDto;
import esibuy.tienda.dto.ProductoDetalleDto;
import esibuy.tienda.dto.ProductoDisponibilidadDto;
import esibuy.tienda.dto.ProductoModificarDto;
import esibuy.tienda.dto.ProductoRespuestaDto;
import esibuy.tienda.dto.ProductoResumenDto;
import esibuy.tienda.dto.ProductoVendedorDetalleDto;
import esibuy.tienda.service.ProductoService;
import jakarta.validation.Valid;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/productos")
public class ProductoController {

    private final ProductoService productoService;

    public ProductoController(ProductoService productoService) {
        this.productoService = productoService;
    }

    /**
     * Qué: Devuelve el catálogo paginado visible para el cliente autenticado.
     * Para qué: Permitir explorar los productos accesibles desde la tienda sin cargar toda la colección en memoria.
     * Cómo: Obtiene el identificador de la sesión y la paginación solicitada y delega en el servicio.
     */
    @GetMapping("/catalogo")
    @PreAuthorize("hasRole('CLIENTE')")
    public Page<ProductoCatalogoDto> obtenerCatalogo(
            @PageableDefault(size = ProductoService.TAMANO_PAGINA_DEFECTO) Pageable pageable,
            Principal cliente) {
        return productoService.obtenerCatalogo(cliente.getName(), pageable);
    }

    /**
     * Qué: Devuelve el detalle de un producto visible en el catálogo.
     * Para qué: Permitir al cliente consultar la información del producto antes de comprarlo.
     * Cómo: Obtiene el identificador de sesión y delega al servicio la búsqueda y autorización.
     */
    @GetMapping("/catalogo/{id}")
    @PreAuthorize("hasRole('CLIENTE')")
    public ProductoDetalleDto obtenerDetalleCatalogo(@PathVariable String id, Principal cliente) {
        return productoService.obtenerDetalleCatalogo(cliente.getName(), id);
    }

    /**
     * Qué: Devuelve el detalle de un producto propiedad del vendedor autenticado.
     * Para qué: Permitir consultar stock y estado sin exponer productos de otros vendedores.
     * Cómo: Obtiene el id de la sesión y delega la búsqueda restringida al servicio.
     */
    @GetMapping("/mis-productos/{id}")
    @PreAuthorize("hasRole('VENDEDOR')")
    public ProductoVendedorDetalleDto obtenerDetalleVendedor(@PathVariable String id, Principal vendedor) {
        return productoService.obtenerDetalleVendedor(vendedor.getName(), id);
    }

    /**
     * Qué: Modifica un producto del vendedor autenticado.
     * Para qué: Permitir actualizar sus datos sin acceder a productos de otros vendedores.
     * Cómo: Exige el rol VENDEDOR y obtiene el propietario desde la sesión antes de delegar al servicio.
     */
    @PutMapping("/mis-productos/{id}")
    @PreAuthorize("hasRole('VENDEDOR')")
    public ProductoVendedorDetalleDto modificarProducto(@PathVariable String id,
            @Valid @RequestBody ProductoModificarDto dto, Principal vendedor) {
        return productoService.modificarProducto(dto, vendedor.getName(), id);
    }

    /**
     * Qué: Activa o desactiva un producto del vendedor autenticado (HU-48).
     * Para qué: Permitir retirar un producto de la venta sin borrarlo, y volver a ponerlo a la venta.
     * Cómo: Exige el rol VENDEDOR y delega en el servicio, que comprueba que el producto es suyo;
     *     responde 204 sin cuerpo.
     */
    @PatchMapping("/mis-productos/{id}/disponibilidad")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('VENDEDOR')")
    public void cambiarDisponibilidad(@PathVariable String id,
            @Valid @RequestBody ProductoDisponibilidadDto dto, Principal vendedor) {
        productoService.cambiarDisponibilidad(vendedor.getName(), id, dto.disponible());
    }

    /**
     * Qué: Obtiene los productos del vendedor autenticado.
     * Para qué: Mostrar su catálogo de gestión.
     * Cómo: Exige el rol de vendedor y consulta el servicio con el identificador de su sesión.
     */
    @GetMapping("/mis-productos")
    @PreAuthorize("hasRole('VENDEDOR')")
    public List<ProductoResumenDto> obtenerMisProductos(Principal vendedor) {
        return productoService.obtenerProductosPorVendedor(vendedor.getName());
    }

    /**
     * Qué: Recibe una petición de creación de producto.
     * Para qué: Permitir al vendedor incorporar productos a su catálogo.
     * Cómo: Valida la petición, delega el alta con la identidad de la sesión y responde con estado 201.
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('VENDEDOR')")
    public ProductoRespuestaDto crearProducto(
            @Valid @RequestPart("datos") ProductoCrearDto dto,
            @RequestPart("imagen") MultipartFile imagen,
            Principal vendedor) {

        return productoService.crearProducto(
                dto, vendedor.getName(), imagen);
    }

    /**
     * Sustituye la imagen de un producto del vendedor autenticado.
     * La imagen se valida y procesa antes de almacenarse.
     */
    @PostMapping(
            value = "/mis-productos/{id}/imagen",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    @PreAuthorize("hasRole('VENDEDOR')")
    public ProductoVendedorDetalleDto cambiarImagenProducto(
            @PathVariable String id,
            @RequestPart("imagen") MultipartFile imagen,
            Principal vendedor) {

        return productoService.cambiarImagenProducto(
                vendedor.getName(), id, imagen);
    }

}
