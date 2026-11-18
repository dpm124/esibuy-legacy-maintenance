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
import java.util.stream.Collectors;

import org.bson.types.ObjectId;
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
import esibuy.tienda.repository.CategoriaRepository;
import esibuy.tienda.repository.ProductoRepository;
import esibuy.tienda.repository.ValoracionResumenRepository;

import java.io.IOException;
import org.springframework.web.multipart.MultipartFile;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
public class ProductoService {

    private static final double DESCUENTO_MAXIMO = 100.0;
    private static final String MENSAJE_DESCUENTO_EXCESIVO = "La suma del descuento estándar y el Premium no puede superar el 100 %";
    private static final String PRODUCTO_NO_ENCONTRADO = "No se encontró el producto";

    private static final Logger LOGGER = LoggerFactory.getLogger(ProductoService.class);

    private final ProductoRepository productoRepository;
    private final ClienteRepository clienteRepository;
    private final CategoriaRepository categoriaRepository;

    private final ImagenProductoService imagenProductoService;

    private final ValoracionResumenRepository valoracionResumenRepository;

    private final AlertaProductoNuevoService alertaProductoNuevoService;
    
    public ProductoService(
            ProductoRepository productoRepository,
            ClienteRepository clienteRepository,
            CategoriaRepository categoriaRepository,
            ImagenProductoService imagenProductoService,
            ValoracionResumenRepository valoracionResumenRepository,
            AlertaProductoNuevoService alertaProductoNuevoService) {
        this.productoRepository = productoRepository;
        this.clienteRepository = clienteRepository;
        this.categoriaRepository = categoriaRepository;
        this.imagenProductoService = imagenProductoService;
        this.valoracionResumenRepository = valoracionResumenRepository;
        this.alertaProductoNuevoService = alertaProductoNuevoService;
    }

    /**
     * Qué: Obtiene los productos que forman el catálogo de un cliente.
     * Para qué: Mostrar los productos disponibles y señalar los que requieren
     * Premium.
     * Cómo: Busca el perfil, devuelve productos activos con stock, marca los
     * exclusivos para clientes normales
     * y añade la media y el número de valoraciones con una única consulta para
     * todos los productos.
     */
    public List<ProductoCatalogoDto> obtenerCatalogo(String idCliente) {
        Cliente cliente = clienteRepository.findByUsuarioId(idCliente)
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró el perfil del cliente"));

        List<Producto> productos = productoRepository.findByDisponibleTrueAndStockGreaterThan(0);

        Map<String, String> nombresCategoria = categoriaRepository.findAll().stream()
                .collect(Collectors.toMap(Categoria::getId, Categoria::getNombre));

        Map<ObjectId, ResumenValoracionDto> valoraciones = valoracionResumenRepository
                .resumenDeProductos(productos.stream().map(Producto::getId).toList());

        return productos.stream()
                .map(producto -> convertirEnCatalogo(producto, nombresCategoria,
                        producto.isSoloPremium() && cliente.getTipoCliente() != TipoCliente.PREMIUM,
                        valoraciones.get(producto.getId())))
                .toList();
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
        List<String> categorias = producto.getCategorias().stream()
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
     * con disponibilidad normalizada.
     */
    public List<ProductoResumenDto> obtenerProductosPorVendedor(String idVendedor) {
        ObjectId vendedorObjectId = convertirObjectId(idVendedor);

        return productoRepository.findByVendedorId(vendedorObjectId)
                .stream()
                .map(this::normalizarDisponibilidadPorStock)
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

        validarDescuentos(dto.descuento(), dto.descuentoPremium());
        Producto actualizado = productoRepository.save(ProductoMapper.actualizarDocumento(dto, producto));
        return ProductoMapper.aDetalleVendedor(actualizado, obtenerNombresCategorias(actualizado));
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
     * Cómo: Valida los identificadores, busca por producto y vendedor y normaliza
     * la disponibilidad.
     */
    private Producto buscarProductoPropio(String idVendedor, String idProducto) {
        if (!ObjectId.isValid(idProducto)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El identificador del producto no es válido");
        }

        ObjectId vendedorObjectId = convertirObjectId(idVendedor);
        Producto producto = productoRepository.findByIdAndVendedorId(new ObjectId(idProducto), vendedorObjectId)
                .orElseThrow(() -> new RecursoNoEncontradoException(PRODUCTO_NO_ENCONTRADO));
        return normalizarDisponibilidadPorStock(producto);
    }

    /**
     * Qué: Ajusta la disponibilidad de un producto sin existencias.
     * Para qué: Evitar mantenerlo disponible con stock agotado.
     * Cómo: Si está disponible y su stock no es positivo, lo desactiva y guarda el
     * cambio.
     */
    private Producto normalizarDisponibilidadPorStock(Producto producto) {
        if (producto.getStock() <= 0 && producto.isDisponible()) {
            producto.setDisponible(false);
            return productoRepository.save(producto);
        }
        return producto;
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