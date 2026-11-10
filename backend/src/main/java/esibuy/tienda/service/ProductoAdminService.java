package esibuy.tienda.service;

import java.util.List;
import java.util.Locale;

import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.UsuarioRepository;
import esibuy.tienda.dto.ProductoAdminResumenDto;
import esibuy.tienda.model.Producto;
import esibuy.tienda.repository.ProductoRepository;

import org.springframework.security.access.prepost.PreAuthorize;

@Service
public class ProductoAdminService {

    private static final String COLECCION_VENDEDORES = "vendedores";

    private final ProductoRepository productoRepository;
    private final UsuarioRepository usuarioRepository;
    private final MongoTemplate mongoTemplate;

    public ProductoAdminService(
            ProductoRepository productoRepository,
            UsuarioRepository usuarioRepository,
            MongoTemplate mongoTemplate) {
        this.productoRepository = productoRepository;
        this.usuarioRepository = usuarioRepository;
        this.mongoTemplate = mongoTemplate;
    }

    /**
     * Qué: Obtiene productos resumidos para administración.
     * Para qué: Consultar el catálogo con filtros de disponibilidad y vendedor.
     * Cómo: Exige ROLE_ADMIN mediante Spring Security y aplica los filtros.
     */
    @PreAuthorize("hasRole('ADMIN')")
    public List<ProductoAdminResumenDto> obtenerProductos(
            Boolean disponible,
            String estadoVendedor,
            String nombreVendedor) {

        return productoRepository.findAll().stream()
                .map(this::aResumenAdmin)
                .filter(producto -> disponible == null
                        || producto.disponible() == disponible)
                .filter(producto -> coincideEstadoVendedor(
                        producto, estadoVendedor))
                .filter(producto -> coincideNombreVendedor(
                        producto, nombreVendedor))
                .toList();
    }

    /**
     * Qué: Construye el resumen administrativo de un producto.
     * Para qué: Mostrar sus datos junto a la información de su vendedor.
     * Cómo: Consulta usuario y ficha del vendedor y combina sus datos con los del producto.
     */
    private ProductoAdminResumenDto aResumenAdmin(Producto producto) {
        String vendedorId = producto.getVendedorId() == null ? "" : producto.getVendedorId().toHexString();
        Usuario usuarioVendedor = vendedorId.isBlank()
                ? null
                : usuarioRepository.findById(vendedorId).orElse(null);
        // En la BBDD actual vendedores.usuarioId es texto; se acepta también ObjectId por datos antiguos
        Document datosVendedor = producto.getVendedorId() == null
                ? null
                : mongoTemplate.findOne(
                        Query.query(Criteria.where("usuarioId").in(vendedorId, producto.getVendedorId())),
                        Document.class,
                        COLECCION_VENDEDORES);

        return new ProductoAdminResumenDto(
                producto.getId() == null ? "" : producto.getId().toHexString(),
                producto.getNombre(),
                producto.getPrecio(),
                producto.getStock(),
                producto.isDisponible() && producto.getStock() > 0,
                producto.getImagen(),
                vendedorId,
                obtenerNombreVendedor(usuarioVendedor, datosVendedor),
                usuarioVendedor == null ? "" : usuarioVendedor.getEmail(),
                usuarioVendedor == null || usuarioVendedor.getEstado() == null
                        ? "DESCONOCIDO"
                        : usuarioVendedor.getEstado().name());
    }

    /**
     * Qué: Determina el nombre que se muestra para un vendedor.
     * Para qué: Identificarlo incluso si faltan algunos datos.
     * Cómo: Prioriza el nombre comercial, después el nombre personal o el correo,
     * y usa un texto indicativo si no existe el usuario.
     */
    private String obtenerNombreVendedor(Usuario usuario, Document datosVendedor) {
        if (datosVendedor != null && datosVendedor.getString("nombreComercial") != null) {
            return datosVendedor.getString("nombreComercial");
        }

        if (usuario == null) {
            return "Vendedor no encontrado";
        }

        if (usuario.getNombre() == null || usuario.getNombre().isBlank()) {
            return usuario.getEmail();
        }

        return (usuario.getNombre() + " " + (usuario.getApellidos() == null ? "" : usuario.getApellidos())).trim();
    }

    /**
     * Qué: Comprueba el filtro de estado del vendedor.
     * Para qué: Incluir solo los productos del estado solicitado.
     * Cómo: Acepta filtros vacíos o compara el estado sin distinguir mayúsculas.
     */
    private boolean coincideEstadoVendedor(ProductoAdminResumenDto producto, String estadoVendedor) {
        return estadoVendedor == null || estadoVendedor.isBlank()
                || estadoVendedor.equalsIgnoreCase(producto.estadoVendedor());
    }

    /**
     * Qué: Comprueba el filtro de nombre del vendedor.
     * Para qué: Localizar productos por una parte del nombre.
     * Cómo: Acepta filtros vacíos o compara textos normalizados en minúsculas.
     */
    private boolean coincideNombreVendedor(ProductoAdminResumenDto producto, String nombreVendedor) {
        return nombreVendedor == null || nombreVendedor.isBlank()
                || producto.nombreVendedor().toLowerCase(Locale.ROOT)
                        .contains(nombreVendedor.trim().toLowerCase(Locale.ROOT));
    }
}