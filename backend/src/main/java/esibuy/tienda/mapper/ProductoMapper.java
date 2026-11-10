package esibuy.tienda.mapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.bson.types.ObjectId;

import esibuy.tienda.dto.ProductoCrearDto;
import esibuy.tienda.dto.ProductoCatalogoDto;
import esibuy.tienda.dto.ProductoDetalleDto;
import esibuy.tienda.dto.ProductoModificarDto;
import esibuy.tienda.dto.ProductoRespuestaDto;
import esibuy.tienda.dto.ProductoVendedorDetalleDto;
import esibuy.tienda.dto.ResumenValoracionDto;
import esibuy.tienda.model.Producto;

public final class ProductoMapper {

    private static final int STOCK_INICIAL_POR_DEFECTO = 0;
    private static final boolean DISPONIBLE_POR_DEFECTO = true;

    private ProductoMapper() {
    }

    /**
     * Qué: Convierte una petición de creación a un producto.
     * Para qué: Preparar el documento que se va a guardar.
     * Cómo: Normaliza campos, convierte categorías y precios y asigna vendedor y
     * fecha de creación.
     */
    public static Producto aDocumento(ProductoCrearDto dto, ObjectId vendedorId) {
        Producto producto = new Producto();
        producto.setNombre(dto.nombre().trim());
        producto.setDescripcion(normalizarOpcional(dto.descripcion()));
        producto.setPrecio(BigDecimal.valueOf(dto.precio()));
        producto.setDescuento(aBigDecimal(dto.descuento()));
        producto.setDescuentoPremium(aBigDecimal(dto.descuentoPremium()));
        producto.setStock(obtenerStock(dto));
        producto.setDisponible(obtenerDisponible(dto));
        producto.setSoloPremium(Boolean.TRUE.equals(dto.soloPremium()));
        producto.setVendedorId(vendedorId);
        producto.setCategorias(dto.categorias().stream().distinct().map(ObjectId::new).toList());
        producto.setFechaCreacion(Instant.now());

        return producto;
    }

    /**
     * Qué: Aplica los datos editables de la petición a un producto existente.
     * Para qué: Actualizar el producto sin cambiar su identificador, propietario ni
     * fecha de creación.
     * Cómo: Copia los campos del formulario y conserva el stock actual si no se
     * envía uno nuevo.
     */
    public static Producto actualizarDocumento(ProductoCrearDto dto, Producto producto) {
        producto.setNombre(dto.nombre().trim());
        producto.setDescripcion(normalizarOpcional(dto.descripcion()));
        producto.setPrecio(BigDecimal.valueOf(dto.precio()));
        producto.setDescuento(aBigDecimal(dto.descuento()));
        producto.setDescuentoPremium(aBigDecimal(dto.descuentoPremium()));
        if (dto.stock() != null) {
            producto.setStock(dto.stock());
        }
        producto.setDisponible(Boolean.TRUE.equals(dto.disponible()));
        producto.setSoloPremium(Boolean.TRUE.equals(dto.soloPremium()));
        producto.setCategorias(dto.categorias().stream().distinct().map(ObjectId::new).toList());
        return producto;
    }

    /**
     * Qué: Construye la respuesta de creación del producto.
     * Para qué: Devolver el dato requerido por el cliente.
     * Cómo: Copia el nombre al DTO de respuesta.
     */
    public static ProductoRespuestaDto aRespuesta(Producto producto) {
        return new ProductoRespuestaDto(producto.getNombre());
    }

    /**
     * Qué: Convierte un producto en el objeto público de catálogo.
     * Para qué: Enviar solo los datos que necesita la tienda y ocultar el stock
     * exacto.
     * Cómo: Copia los datos públicos, añade categorías y la media de valoraciones y
     * marca si quedan menos de cinco unidades.
     */
    public static ProductoCatalogoDto aCatalogo(
            Producto producto, List<String> categorias, boolean requierePremium,
            ResumenValoracionDto valoraciones) {
        Double media = valoraciones == null ? null : valoraciones.media();

        return new ProductoCatalogoDto(
                producto.getId().toHexString(),
                producto.getNombre(),
                producto.getPrecio(),
                producto.getImagen(),
                categorias,
                producto.getStock() < 5,
                requierePremium,
                media);
    }

    /**
     * Qué: Convierte un producto y sus categorías a la respuesta de detalle.
     * Para qué: Proporcionar la información de producto sin revelar las unidades
     * exactas en stock.
     * Cómo: Copia los datos públicos y calcula pocoStock a partir del umbral de
     * cinco unidades.
     */
    public static ProductoDetalleDto aDetalle(
            Producto producto, List<String> categorias, boolean requierePremium) {
        return new ProductoDetalleDto(
                producto.getId().toHexString(),
                producto.getNombre(),
                producto.getDescripcion(),
                producto.getPrecio(),
                producto.getImagen(),
                categorias,
                producto.getStock() < 5,
                requierePremium);
    }

    /**
     * Qué: Convierte un producto en la respuesta de detalle para su vendedor.
     * Para qué: Mostrar los datos de gestión, incluido el stock exacto y el estado
     * de visibilidad.
     * Cómo: Copia los campos del producto y las categorías resueltas al DTO de
     * vendedor.
     */
    public static ProductoVendedorDetalleDto aDetalleVendedor(Producto producto, List<String> categorias) {
        return new ProductoVendedorDetalleDto(
                producto.getId().toHexString(),
                producto.getNombre(),
                producto.getDescripcion(),
                producto.getPrecio(),
                producto.getImagen(),
                categorias,
                producto.getCategorias() == null
                        ? List.of()
                        : producto.getCategorias().stream().map(ObjectId::toHexString).toList(),
                producto.getStock(),
                producto.isDisponible() && producto.getStock() > 0,
                producto.isSoloPremium(),
                producto.getDescuento(),
                producto.getDescuentoPremium(),
                producto.getFechaCreacion());
    }

    /**
     * Qué: Aplica los datos validados de modificación a un producto existente.
     * Para qué: Actualizar únicamente los campos editables y conservar su identidad
     * y fecha de creación.
     * Cómo: Copia nombre, descripción, precio, descuentos, stock, visibilidad,
     * imagen, categorías y exclusividad.
     */
    public static Producto actualizarDocumento(ProductoModificarDto dto, Producto producto) {
        producto.setNombre(dto.nombre().trim());
        producto.setDescripcion(normalizarOpcional(dto.descripcion()));
        producto.setPrecio(BigDecimal.valueOf(dto.precio()));
        producto.setDescuento(aBigDecimal(dto.descuento()));
        producto.setDescuentoPremium(aBigDecimal(dto.descuentoPremium()));
        producto.setStock(dto.stock());
        producto.setDisponible(dto.disponible());
        producto.setSoloPremium(dto.soloPremium());
        producto.setCategorias(dto.categoriasComoObjectIds());
        return producto;
    }

    /**
     * Qué: Convierte un importe opcional a BigDecimal.
     * Para qué: Preparar los descuentos del documento de producto.
     * Cómo: Conserva null o transforma el valor numérico.
     */
    private static BigDecimal aBigDecimal(Double valor) {
        return valor == null ? null : BigDecimal.valueOf(valor);
    }

    /**
     * Qué: Normaliza un texto opcional del producto.
     * Para qué: Evitar almacenar textos vacíos como datos significativos.
     * Cómo: Devuelve null si está ausente o en blanco y elimina espacios exteriores
     * en otro caso.
     */
    private static String normalizarOpcional(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }

    /**
     * Qué: Determina el stock inicial del producto.
     * Para qué: Asignar un valor cuando no se envía en la creación.
     * Cómo: Usa el stock de la petición o el valor predeterminado.
     */
    private static int obtenerStock(ProductoCrearDto dto) {
        return dto.stock() != null ? dto.stock() : STOCK_INICIAL_POR_DEFECTO;
    }

    /**
     * Qué: Determina la disponibilidad inicial del producto.
     * Para qué: Asignar un valor cuando no se envía en la creación.
     * Cómo: Usa el valor de la petición o el predeterminado.
     */
    private static boolean obtenerDisponible(ProductoCrearDto dto) {
        return dto.disponible() != null ? dto.disponible() : DISPONIBLE_POR_DEFECTO;
    }
}