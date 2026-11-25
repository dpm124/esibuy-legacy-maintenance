/*

Capa de servicio encargada de gestionar la lógica relacionada con los productos.


Se ha creado para separar la lógica de negocio del Controller y del Repository.


El Controller se encarga de recibir las peticiones HTTP y devolver las respuestas,
mientras que el Repository se encarga de acceder a MongoDB.


El Service se encuentra entre ambos y decide qué operaciones realizar,
valida los datos recibidos y transforma los objetos cuando es necesario.
*/

package esibuy.tienda.service;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.math.BigDecimal;

import org.bson.types.ObjectId;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import esibuy.exception.RecursoNoEncontradoException;
import esibuy.identidad.model.Cliente;
import esibuy.identidad.model.TipoCliente;
import esibuy.identidad.repository.ClienteRepository;
import esibuy.tienda.dto.ProductoCatalogoDto;
import esibuy.tienda.dto.ProductoDetalleDto;
import esibuy.tienda.dto.ProductoCrearDto;
import esibuy.tienda.dto.ProductoModificarDto;
import esibuy.tienda.dto.ProductoRespuestaDto;
import esibuy.tienda.dto.ProductoResumenDto;
import esibuy.tienda.dto.ProductoVendedorDetalleDto;
import esibuy.tienda.dto.ResumenValoracionDto;
import esibuy.tienda.mapper.ProductoMapper;
import esibuy.tienda.model.Categoria;
import esibuy.tienda.model.Producto;
import esibuy.tienda.model.TipoAlerta;
import esibuy.tienda.repository.CategoriaRepository;
import esibuy.tienda.repository.ProductoRepository;
import esibuy.tienda.repository.ValoracionResumenRepository;

import java.io.IOException;
import org.springframework.web.multipart.MultipartFile;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
public class ProductoService {

    public static final int TAMANO_PAGINA_DEFECTO = 12;
    public static final int TAMANO_PAGINA_MAXIMO = 100;

    private static final double DESCUENTO_MAXIMO = 100.0;
    private static final String MENSAJE_DESCUENTO_EXCESIVO = "La suma del descuento estándar y el Premium no puede superar el 100 %";
    private static final String PRODUCTO_NO_ENCONTRADO = "No se encontró el producto";
    private static final String CAMPO_DISPONIBLE = "disponible";
    private static final String CAMPO_STOCK = "stock";
    private static final String CAMPO_ID = "_id";
    private static final Set<String> CAMPOS_ORDEN_PERMITIDOS = Set.of("nombre", "precio", "fechaCreacion", CAMPO_ID);

    private static final Logger LOGGER = LoggerFactory.getLogger(ProductoService.class);

    private final ProductoRepository productoRepository;
    private final ClienteRepository clienteRepository;
    private final CategoriaRepository categoriaRepository;

    private final ImagenProductoService imagenProductoService;

    private final ValoracionResumenRepository valoracionResumenRepository;
    private final MongoTemplate mongoTemplate;

    private final AlertaProductoNuevoService alertaProductoNuevoService;
    
    public ProductoService(
            ProductoRepository productoRepository,
            ClienteRepository clienteRepository,
            CategoriaRepository categoriaRepository,
            ImagenProductoService imagenProductoService,
            ValoracionResumenRepository valoracionResumenRepository,
            AlertaProductoNuevoService alertaProductoNuevoService,
            MongoTemplate mongoTemplate) {
        this.productoRepository = productoRepository;
        this.clienteRepository = clienteRepository;
        this.categoriaRepository = categoriaRepository;
        this.imagenProductoService = imagenProductoService;
        this.valoracionResumenRepository = valoracionResumenRepository;
        this.alertaProductoNuevoService = alertaProductoNuevoService;
        this.mongoTemplate = mongoTemplate;
    }

    /**
     * Qué: Obtiene una página de productos visibles del catálogo de un cliente directamente desde MongoDB.
     * Para qué: Evitar cargar todo el catálogo en memoria RAM y aplicar paginación real (count, skip y limit)
     *     respetando la regla de negocio base (disponible == true y stock > 0).
     * Cómo: Valida el perfil del cliente, normaliza la paginación, ejecuta count() y find() con skip/limit
     *     mediante MongoTemplate y resuelve categorías y valoraciones únicamente para los productos de la página.
     */
    public Page<ProductoCatalogoDto> obtenerCatalogo(String idCliente, Pageable pageable) {
        Cliente cliente = clienteRepository.findByUsuarioId(idCliente)
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró el perfil del cliente"));

        Pageable paginacion = normalizarPaginacion(pageable);
        Criteria criterioBase = Criteria.where(CAMPO_DISPONIBLE).is(true).and(CAMPO_STOCK).gt(0);

        long total = mongoTemplate.count(new Query(criterioBase), Producto.class);
        if (total == 0) {
            return new PageImpl<>(List.of(), paginacion, 0);
        }

        Query consultaPagina = new Query(criterioBase)
                .with(paginacion.getSort())
                .skip(paginacion.getOffset())
                .limit(paginacion.getPageSize());

        List<Producto> productos = mongoTemplate.find(consultaPagina, Producto.class);
        if (productos.isEmpty()) {
            return new PageImpl<>(List.of(), paginacion, total);
        }

        Map<String, String> nombresCategoria = cargarNombresCategorias(productos);
        Map<ObjectId, ResumenValoracionDto> valoraciones = valoracionResumenRepository
                .resumenDeProductos(productos.stream().map(Producto::getId).toList());
        boolean esPremium = cliente.getTipoCliente() == TipoCliente.PREMIUM;

        List<ProductoCatalogoDto> contenido = productos.stream()
                .map(producto -> convertirEnCatalogo(producto, nombresCategoria,
                        producto.isSoloPremium() && !esPremium,
                        valoraciones.get(producto.getId())))
                .toList();

        return new PageImpl<>(contenido, paginacion, total);
    }

    /**
     * Qué: Devuelve la primera página del catálogo con el tamaño por defecto.
     * Para qué: Mantener compatibilidad con pruebas heredadas sin descargar el catálogo completo en memoria.
     * Cómo: Delega en la consulta paginada en MongoDB.
     */
    public List<ProductoCatalogoDto> obtenerCatalogo(String idCliente) {
        return obtenerCatalogo(idCliente, PageRequest.of(0, TAMANO_PAGINA_DEFECTO)).getContent();
    }

    /**
     * Qué: Normaliza el objeto Pageable recibido acotando el tamaño y aplicando un orden determinista seguro.
     * Para qué: Proteger la memoria frente a peticiones de tamaño excesivo y evitar ordenaciones por campos internos
     *     (como el stock exacto).
     */
    public static Pageable normalizarPaginacion(Pageable pageable) {
        Sort ordenPorDefecto = Sort.by(Sort.Direction.ASC, CAMPO_ID);
        if (pageable == null || pageable.isUnpaged()) {
            return PageRequest.of(0, TAMANO_PAGINA_DEFECTO, ordenPorDefecto);
        }

        int pagina = Math.max(0, pageable.getPageNumber());
        int tamano = Math.clamp(pageable.getPageSize(), 1, TAMANO_PAGINA_MAXIMO);
        Sort orden = filtrarOrdenPermitido(pageable.getSort(), ordenPorDefecto);
        return PageRequest.of(pagina, tamano, orden);
    }

    private static Sort filtrarOrdenPermitido(Sort sort, Sort ordenPorDefecto) {
        if (sort == null || sort.isUnsorted()) {
            return ordenPorDefecto;
        }
        List<Sort.Order> ordenesSeguras = sort.stream()
                .filter(orden -> CAMPOS_ORDEN_PERMITIDOS.contains(orden.getProperty()))
                .toList();
        if (ordenesSeguras.isEmpty()) {
            return ordenPorDefecto;
        }
        boolean incluyeId = ordenesSeguras.stream().anyMatch(orden -> CAMPO_ID.equals(orden.getProperty()));
        Sort resultado = Sort.by(ordenesSeguras);
        return incluyeId ? resultado : resultado.and(ordenPorDefecto);
    }

    private Map<String, String> cargarNombresCategorias(List<Producto> productos) {
        List<String> idsCategoria = productos.stream()
                .map(Producto::getCategorias)
                .filter(Objects::nonNull)
                .flatMap(List::stream)
                .map(ObjectId::toHexString)
                .distinct()
                .toList();
        if (idsCategoria.isEmpty()) {
            return Map.of();
        }
        return categoriaRepository.findAllById(idsCategoria).stream()
                .collect(Collectors.toMap(Categoria::getId, Categoria::getNombre));
    }

    /**
     * Qué: Prepara la respuesta de un producto para las tarjetas del catálogo.
     * Para qué: Incluir nombres de categoría y el aviso de poco stock sin exponer
     * unidades exactas.
     * Cómo: Resuelve los ids de categoría con el índice recibido y delega el mapeo
     * al mapper junto con
     * el resumen de valoraciones del producto (nulo si todavía no tiene).
     */
    private ProductoCatalogoDto convertirEnCatalogo(
            Producto producto, Map<String, String> nombresCategoria, boolean requierePremium,
            ResumenValoracionDto valoraciones) {
        List<ObjectId> idsCategorias = producto.getCategorias() == null ? List.of() : producto.getCategorias();
        List<String> categorias = idsCategorias.stream()
                .map(ObjectId::toHexString)
                .map(nombresCategoria::get)
                .filter(Objects::nonNull)
                .toList();

        return ProductoMapper.aCatalogo(producto, categorias, requierePremium, valoraciones);
    }

    /**
     * Qué: Recupera el detalle de un producto para un cliente autenticado.
     * Para qué: Mostrar detalles de productos disponibles, incluidos los exclusivos
     * Premium.
     * Cómo: Valida cliente e identificador, comprueba disponibilidad y señala si el
     * cliente requiere Premium.
     */
    public ProductoDetalleDto obtenerDetalleCatalogo(String idCliente, String idProducto) {
        Cliente cliente = clienteRepository.findByUsuarioId(idCliente)
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró el perfil del cliente"));

        if (!ObjectId.isValid(idProducto)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El identificador del producto no es válido");
        }

        Producto producto = productoRepository.findById(new ObjectId(idProducto))
                .orElseThrow(() -> new RecursoNoEncontradoException(PRODUCTO_NO_ENCONTRADO));

        if (!producto.isDisponible() || producto.getStock() <= 0) {
            throw new RecursoNoEncontradoException(PRODUCTO_NO_ENCONTRADO);
        }

        List<String> idsCategoria = producto.getCategorias().stream()
                .map(ObjectId::toHexString)
                .toList();
        List<String> categorias = categoriaRepository.findAllById(idsCategoria).stream()
                .map(Categoria::getNombre)
                .toList();

        boolean requierePremium = producto.isSoloPremium()
                && cliente.getTipoCliente() != TipoCliente.PREMIUM;
        return ProductoMapper.aDetalle(producto, categorias, requierePremium);
    }

    /**
     * Qué: Recupera el detalle de un producto para el vendedor autenticado.
     * Para qué: Permitirle consultar sus datos de gestión sin acceder a productos
     * ajenos.
     * Cómo: Valida los ids y busca por producto y propietario antes de resolver sus
     * categorías.
     */
    public ProductoVendedorDetalleDto obtenerDetalleVendedor(String idVendedor, String idProducto) {
        Producto producto = buscarProductoPropio(idVendedor, idProducto);

        return ProductoMapper.aDetalleVendedor(producto, obtenerNombresCategorias(producto));
    }

    /**
     * Qué: Obtiene los productos de un vendedor.
     * Para qué: Mostrar su catálogo de gestión.
     * Cómo: Convierte el identificador, consulta los productos y prepara resúmenes
     * sin modificar los documentos consultados.
     */
    public List<ProductoResumenDto> obtenerProductosPorVendedor(String idVendedor) {
        ObjectId vendedorObjectId = convertirObjectId(idVendedor);

        return productoRepository.findByVendedorId(vendedorObjectId)
                .stream()
                .map(this::convertirEnResumen)
                .toList();
    }

    /**
     * Qué: Crea un producto para un vendedor.
     * Para qué: Incorporarlo a su catálogo.
     * Cómo: Valida los descuentos, convierte la petición y guarda el documento.
     */
    public ProductoRespuestaDto crearProducto(
            ProductoCrearDto dto,
            String idVendedor,
            MultipartFile imagen) {

        validarDescuentos(dto.descuento(), dto.descuentoPremium());

        ObjectId vendedorId = convertirObjectId(idVendedor);
        Producto producto = ProductoMapper.aDocumento(dto, vendedorId);
        producto.actualizarDisponibilidadSegunStock();

        // Validar y almacenar la imagen procesada.
        String rutaImagen = imagenProductoService.guardarImagen(imagen);
        producto.setImagen(rutaImagen);

        try {
            Producto guardado = productoRepository.save(producto);
            notificarProductoNuevo(guardado);
            return ProductoMapper.aRespuesta(guardado);

        } catch (RuntimeException excepcion) {
            // Evitar archivos huérfanos si falla MongoDB.
            try {
                imagenProductoService.eliminarImagen(rutaImagen);
            } catch (IOException errorLimpieza) {
                excepcion.addSuppressed(errorLimpieza);
            }

            throw excepcion;
        }
    }

    /**
     * Qué: Avisa a los clientes interesados de que hay un producto nuevo (HDU 292 / tarea 320).
     * Para qué: Que quien tenga alguna de sus categorías como favorita reciba la alerta.
     * Cómo: Pide al servicio de alertas que las genere. Si falla solo lo registra: el producto ya está guardado y
     *     el alta no debe devolver error ni deshacerse por un problema con los avisos.
     */
    private void notificarProductoNuevo(Producto producto) {
        try {
            alertaProductoNuevoService.generarAlertas(producto);
        } catch (RuntimeException excepcion) {
            LOGGER.warn("No se han podido generar las alertas del producto nuevo {}", producto.getId(), excepcion);
        }
    }

    /**
     * Qué: Modifica un producto propiedad del vendedor autenticado.
     * Para qué: Permitir la gestión de productos sin dar acceso a productos de
     * otros vendedores.
     * Cómo: Valida los identificadores, busca por producto y vendedor, actualiza
     * los campos y persiste el resultado.
     */
    public ProductoVendedorDetalleDto modificarProducto(ProductoModificarDto dto, String idVendedor,
            String idProducto) {
        Producto producto = buscarProductoPropio(idVendedor, idProducto);
        int stockAnterior = producto.getStock();
        BigDecimal precioAnterior = producto.getPrecio();

        validarDescuentos(dto.descuento(), dto.descuentoPremium());
        Producto actualizado = ProductoMapper.actualizarDocumento(dto, producto);
        actualizado.actualizarDisponibilidadSegunStock();
        actualizado = productoRepository.save(actualizado);
        if (stockAnterior <= 0 && actualizado.getStock() > 0 && actualizado.isDisponible()) {
            notificarFavoritos(actualizado, TipoAlerta.FAVORITO_DISPONIBLE, null);
        }
        if (precioAnterior != null && actualizado.getPrecio() != null
                && actualizado.getPrecio().compareTo(precioAnterior) < 0) {
            notificarFavoritos(actualizado, TipoAlerta.FAVORITO_PRECIO_BAJA, precioAnterior);
        }
        return ProductoMapper.aDetalleVendedor(actualizado, obtenerNombresCategorias(actualizado));
    }

    /** Los errores de notificación no deben deshacer una modificación ya guardada. */
    private void notificarFavoritos(Producto producto, TipoAlerta tipo, BigDecimal precioAnterior) {
        try {
            alertaProductoNuevoService.generarAlertasFavorito(producto, tipo, precioAnterior);
        } catch (RuntimeException excepcion) {
            LOGGER.warn("No se han podido generar alertas de favorito para el producto {}", producto.getId(), excepcion);
        }
    }

    /**
     * Qué: Cambia la disponibilidad de un producto propio.
     * Para qué: Permitir al vendedor controlar su visibilidad.
     * Cómo: Busca el producto, impide activarlo sin stock y guarda el estado
     * solicitado.
     */
    public void cambiarDisponibilidad(String idVendedor, String idProducto, boolean disponible) {
        Producto producto = buscarProductoPropio(idVendedor, idProducto);
        if (disponible && producto.getStock() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "No se puede activar un producto sin stock");
        }
        producto.setDisponible(disponible);
        productoRepository.save(producto);
    }

    /**
     * Qué: Busca un producto perteneciente al vendedor indicado.
     * Para qué: Impedir operaciones sobre productos ajenos o inexistentes.
     * Cómo: Valida los identificadores y busca por producto y vendedor sin guardar
     * cambios durante la consulta.
     */
    private Producto buscarProductoPropio(String idVendedor, String idProducto) {
        if (!ObjectId.isValid(idProducto)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El identificador del producto no es válido");
        }

        ObjectId vendedorObjectId = convertirObjectId(idVendedor);
        return productoRepository.findByIdAndVendedorId(new ObjectId(idProducto), vendedorObjectId)
                .orElseThrow(() -> new RecursoNoEncontradoException(PRODUCTO_NO_ENCONTRADO));
    }

    /**
     * Qué: Resuelve los nombres de las categorías de un producto.
     * Para qué: Presentar sus categorías conservando el orden de las referencias.
     * Cómo: Consulta los identificadores y usa un texto alternativo para los que no
     * encuentra.
     */
    private List<String> obtenerNombresCategorias(Producto producto) {
        List<ObjectId> idsCategoria = producto.getCategorias() == null ? List.of() : producto.getCategorias();
        Map<String, String> nombresPorId = categoriaRepository.findAllById(
                idsCategoria.stream().map(ObjectId::toHexString).toList()).stream()
                .collect(Collectors.toMap(Categoria::getId, Categoria::getNombre));

        return idsCategoria.stream()
                .map(ObjectId::toHexString)
                .map(id -> nombresPorId.getOrDefault(id, "Categoría actual"))
                .toList();
    }

    // El descuento Premium se acumula al estándar (HU-39), así que solo se exige
    // que la suma no pase del 100 %
    private void validarDescuentos(Double descuento, Double descuentoPremium) {
        double descuentoEstandar = descuento == null ? 0 : descuento;
        double descuentoAdicional = descuentoPremium == null ? 0 : descuentoPremium;

        if (descuentoEstandar + descuentoAdicional > DESCUENTO_MAXIMO) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, MENSAJE_DESCUENTO_EXCESIVO);
        }
    }

    /**
     * Qué: Convierte el identificador del vendedor a ObjectId.
     * Para qué: Utilizarlo en consultas de productos.
     * Cómo: Comprueba su formato y lanza una excepción si no es válido.
     */
    private ObjectId convertirObjectId(String idVendedor) {
        if (!ObjectId.isValid(idVendedor)) {
            throw new IllegalArgumentException(
                    "El identificador del vendedor no es válido");
        }

        return new ObjectId(idVendedor);
    }

    /**
     * Qué: Convierte un producto en un resumen para el vendedor.
     * Para qué: Presentar sus datos principales en el listado.
     * Cómo: Copia sus campos y calcula la disponibilidad teniendo en cuenta el
     * stock.
     */
    private ProductoResumenDto convertirEnResumen(Producto producto) {
        return new ProductoResumenDto(
                producto.getId().toHexString(),
                producto.getNombre(),
                producto.getPrecio(),
                producto.getStock(),
                producto.isDisponible() && producto.getStock() > 0,
                producto.getImagen());
    }

    /**
     * Sustituye la imagen de un producto propio.
     *
     * Si falla la persistencia, elimina la imagen nueva.
     * Si se guarda correctamente, elimina la imagen anterior
     * siempre que estuviera almacenada por ESIBuy.
     */
    public ProductoVendedorDetalleDto cambiarImagenProducto(
            String idVendedor,
            String idProducto,
            MultipartFile imagen) {

        // Verificar que el producto pertenece al vendedor.
        Producto producto = buscarProductoPropio(idVendedor, idProducto);

        String rutaAnterior = producto.getImagen();

        // Validar, procesar y guardar la imagen nueva.
        String rutaNueva = imagenProductoService.guardarImagen(imagen);

        producto.setImagen(rutaNueva);
        producto.actualizarDisponibilidadSegunStock();

        Producto guardado;

        try {
            guardado = productoRepository.save(producto);

        } catch (RuntimeException excepcion) {

            // Si falla MongoDB, eliminar la imagen recién creada.
            try {
                imagenProductoService.eliminarImagen(rutaNueva);
            } catch (IOException errorLimpieza) {
                excepcion.addSuppressed(errorLimpieza);
            }

            throw excepcion;
        }

        // La nueva imagen ya está persistida: eliminar la anterior.
        if (rutaAnterior != null
                && rutaAnterior.startsWith("/api/imagenes/productos/")
                && !rutaAnterior.equals(rutaNueva)) {

            try {
                imagenProductoService.eliminarImagen(rutaAnterior);
            } catch (IOException excepcion) {
                LOGGER.warn(
                        "No se pudo eliminar la imagen anterior del producto {}",
                        idProducto,
                        excepcion);
            }
        }

        return ProductoMapper.aDetalleVendedor(
                guardado,
                obtenerNombresCategorias(guardado));
    }
}
