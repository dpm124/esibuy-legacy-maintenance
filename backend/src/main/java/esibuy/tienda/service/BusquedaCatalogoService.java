package esibuy.tienda.service;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.bson.types.ObjectId;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.ArithmeticOperators;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import esibuy.exception.RecursoNoEncontradoException;
import esibuy.identidad.model.Cliente;
import esibuy.identidad.model.TipoCliente;
import esibuy.identidad.repository.ClienteRepository;
import esibuy.tienda.dto.FiltroCatalogoDto;
import esibuy.tienda.dto.ProductoCatalogoDto;
import esibuy.tienda.dto.ResumenValoracionDto;
import esibuy.tienda.mapper.ProductoMapper;
import esibuy.tienda.model.Categoria;
import esibuy.tienda.model.ListaProductos;
import esibuy.tienda.model.Producto;
import esibuy.tienda.repository.CategoriaRepository;
import esibuy.tienda.repository.ListaProductosRepository;
import esibuy.tienda.repository.ValoracionResumenRepository;

/**
 * HU-16: busca y filtra el catálogo de un cliente aplicando todos los criterios y la paginación
 * directamente en MongoDB mediante {@link MongoTemplate}.
 *
 * Elimina la descarga completa del catálogo en memoria RAM y el antipatrón N+1 en el filtro por
 * valoración mínima:
 * - Sin filtro de valoración mínima: ejecuta count() + find() con skip/limit en MongoDB y obtiene
 *   las valoraciones únicamente para los productos de la página actual en una sola agregación.
 * - Con filtro de valoración mínima: resuelve en una única tubería de agregación ($match, $lookup,
 *   $unwind, $group, $match y $facet con $count / $skip / $limit) el filtrado por estrellas y la
 *   paginación en MongoDB.
 */
@Service
public class BusquedaCatalogoService {

    private static final String COLECCION_PRODUCTOS = "productos";
    private static final String COLECCION_VALORACIONES = "valoraciones";
    private static final String CAMPO_ID = "_id";
    private static final String CAMPO_DISPONIBLE = "disponible";
    private static final String CAMPO_STOCK = "stock";
    private static final String CAMPO_NOMBRE = "nombre";
    private static final String CAMPO_CATEGORIAS = "categorias";
    private static final String CAMPO_PRECIO = "precio";
    private static final String CAMPO_PRODUCTO_ID = "productoId";
    private static final String CAMPO_PUNTUACION = "puntuacion";
    private static final String CAMPO_VALORACIONES = "valoracionesProducto";
    private static final String CAMPO_PRODUCTO = "producto";
    private static final String CAMPO_MEDIA_VALORACION = "mediaValoracion";
    private static final String CAMPO_METADATOS = "metadatos";
    private static final String CAMPO_DATOS = "datos";
    private static final String CAMPO_TOTAL = "total";
    private static final int UMBRAL_POCO_STOCK = 5;
    private static final int DECIMALES_MEDIA = 1;

    private final MongoTemplate mongoTemplate;
    private final ClienteRepository clienteRepository;
    private final CategoriaRepository categoriaRepository;
    private final ListaProductosRepository listaProductosRepository;
    private final ValoracionResumenRepository valoracionResumenRepository;

    public BusquedaCatalogoService(
            MongoTemplate mongoTemplate,
            ClienteRepository clienteRepository,
            CategoriaRepository categoriaRepository,
            ListaProductosRepository listaProductosRepository,
            ValoracionResumenRepository valoracionResumenRepository) {
        this.mongoTemplate = mongoTemplate;
        this.clienteRepository = clienteRepository;
        this.categoriaRepository = categoriaRepository;
        this.listaProductosRepository = listaProductosRepository;
        this.valoracionResumenRepository = valoracionResumenRepository;
    }

    /**
     * Qué: devuelve una página de productos del catálogo del cliente que cumplen todos los filtros activos.
     * Para qué: resolver búsqueda, filtrado (incluidas estrellas) y paginación en MongoDB sin cargar toda
     *     la colección en RAM.
     *
     * @param idCliente id del usuario (cliente) de la sesión
     * @param filtro    criterios elegidos; los campos a null (o soloFavoritos a false) no se aplican
     * @param pageable  página, tamaño y ordenación solicitados
     * @return página con los productos resultantes y metadatos (totalElements, totalPages, etc.)
     */
    public Page<ProductoCatalogoDto> buscar(String idCliente, FiltroCatalogoDto filtro, Pageable pageable) {
        Cliente cliente = clienteRepository.findByUsuarioId(idCliente)
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró el perfil del cliente"));

        Pageable paginacion = ProductoService.normalizarPaginacion(pageable);
        FiltroCatalogoDto criterios = filtro == null
                ? new FiltroCatalogoDto(null, null, null, null, null, null, false)
                : filtro;

        Optional<Criteria> criterioBase = construirCriterioBase(idCliente, criterios);
        if (criterioBase.isEmpty()) {
            return new PageImpl<>(List.of(), paginacion, 0);
        }

        boolean esPremium = cliente.getTipoCliente() == TipoCliente.PREMIUM;
        Integer valoracionMin = criterios.valoracionMin();
        if (valoracionMin != null && valoracionMin > 0) {
            return buscarConValoracionMinima(criterioBase.get(), valoracionMin, esPremium, paginacion);
        }
        return buscarSinFiltroValoracion(criterioBase.get(), esPremium, paginacion);
    }

    private Page<ProductoCatalogoDto> buscarSinFiltroValoracion(
            Criteria criterio, boolean esPremium, Pageable paginacion) {
        long total = mongoTemplate.count(new Query(criterio), Producto.class);
        if (total == 0) {
            return new PageImpl<>(List.of(), paginacion, 0);
        }

        Query consultaPagina = new Query(criterio)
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

        List<ProductoCatalogoDto> contenido = productos.stream()
                .map(producto -> mapearACatalogo(producto, nombresCategoria, esPremium, valoraciones.get(producto.getId())))
                .toList();

        return new PageImpl<>(contenido, paginacion, total);
    }

    /**
     * Resuelve el filtro por estrellas en una única tubería de agregación de MongoDB:
     * $match (regla base + filtros) -> $lookup valoraciones -> $unwind -> $group (avg) ->
     * $project (redondeo a 1 decimal) -> $match (media >= valoracionMin) -> $sort ->
     * $facet (metadatos: $count, datos: $skip + $limit).
     */
    private Page<ProductoCatalogoDto> buscarConValoracionMinima(
            Criteria criterio, int valoracionMin, boolean esPremium, Pageable paginacion) {
        Aggregation agregacion = Aggregation.newAggregation(
                Aggregation.match(criterio),
                Aggregation.lookup(COLECCION_VALORACIONES, CAMPO_ID, CAMPO_PRODUCTO_ID, CAMPO_VALORACIONES),
                Aggregation.unwind(CAMPO_VALORACIONES),
                Aggregation.group(CAMPO_ID)
                        .first(Aggregation.ROOT).as(CAMPO_PRODUCTO)
                        .avg(CAMPO_VALORACIONES + "." + CAMPO_PUNTUACION).as(CAMPO_MEDIA_VALORACION),
                Aggregation.project(CAMPO_ID, CAMPO_PRODUCTO)
                        .and(ArithmeticOperators.Round.roundValueOf(CAMPO_MEDIA_VALORACION).place(DECIMALES_MEDIA))
                        .as(CAMPO_MEDIA_VALORACION),
                Aggregation.match(Criteria.where(CAMPO_MEDIA_VALORACION).gte((double) valoracionMin)),
                Aggregation.sort(ordenParaAgregacion(paginacion.getSort())),
                Aggregation.facet(Aggregation.count().as(CAMPO_TOTAL)).as(CAMPO_METADATOS)
                        .and(Aggregation.skip(paginacion.getOffset()), Aggregation.limit(paginacion.getPageSize()))
                        .as(CAMPO_DATOS));

        ResultadoAgregacionCatalogo resultado = mongoTemplate
                .aggregate(agregacion, COLECCION_PRODUCTOS, ResultadoAgregacionCatalogo.class)
                .getUniqueMappedResult();

        if (resultado == null) {
            return new PageImpl<>(List.of(), paginacion, 0);
        }

        long total = resultado.obtenerTotal();
        List<ProductoConValoracion> items = resultado.obtenerDatos();
        if (total == 0 || items.isEmpty()) {
            return new PageImpl<>(List.of(), paginacion, total);
        }

        List<Producto> productos = items.stream()
                .map(ProductoConValoracion::getProducto)
                .filter(Objects::nonNull)
                .toList();
        Map<String, String> nombresCategoria = cargarNombresCategorias(productos);

        List<ProductoCatalogoDto> contenido = items.stream()
                .filter(item -> item.getProducto() != null)
                .map(item -> mapearACatalogo(
                        item.getProducto(),
                        nombresCategoria,
                        esPremium,
                        new ResumenValoracionDto(item.getMediaValoracion(), 0)))
                .toList();

        return new PageImpl<>(contenido, paginacion, total);
    }

    private Optional<Criteria> construirCriterioBase(String idCliente, FiltroCatalogoDto filtro) {
        List<Criteria> criterios = new ArrayList<>();
        criterios.add(Criteria.where(CAMPO_DISPONIBLE).is(true));
        criterios.add(construirCriterioStock(filtro.disponibilidad()));

        if (!estaEnBlanco(filtro.nombre())) {
            criterios.add(Criteria.where(CAMPO_NOMBRE).regex(construirPatronSinAcentos(filtro.nombre()), "i"));
        }

        if (!estaEnBlanco(filtro.categoria())) {
            List<ObjectId> idsCategoria = buscarIdsCategoriasPorNombre(filtro.categoria());
            if (idsCategoria.isEmpty()) {
                return Optional.empty();
            }
            criterios.add(Criteria.where(CAMPO_CATEGORIAS).in(idsCategoria));
        }

        if (rangoPrecioInvalido(filtro.precioMin(), filtro.precioMax())) {
            return Optional.empty();
        }
        construirCriterioPrecio(filtro.precioMin(), filtro.precioMax()).ifPresent(criterios::add);

        if (filtro.soloFavoritos()) {
            List<ObjectId> idsFavoritos = obtenerIdsFavoritos(idCliente);
            if (idsFavoritos.isEmpty()) {
                return Optional.empty();
            }
            criterios.add(Criteria.where(CAMPO_ID).in(idsFavoritos));
        }

        return Optional.of(new Criteria().andOperator(criterios.toArray(Criteria[]::new)));
    }

    private static Criteria construirCriterioStock(String disponibilidad) {
        if (FiltroCatalogoDto.DISPONIBILIDAD_HOLGADO.equals(disponibilidad)) {
            return Criteria.where(CAMPO_STOCK).gte(UMBRAL_POCO_STOCK);
        }
        if (FiltroCatalogoDto.DISPONIBILIDAD_POCO.equals(disponibilidad)) {
            return Criteria.where(CAMPO_STOCK).gt(0).lt(UMBRAL_POCO_STOCK);
        }
        return Criteria.where(CAMPO_STOCK).gt(0);
    }

    private static boolean rangoPrecioInvalido(BigDecimal precioMin, BigDecimal precioMax) {
        return precioMin != null && precioMax != null && precioMin.compareTo(precioMax) > 0;
    }

    private static Optional<Criteria> construirCriterioPrecio(BigDecimal precioMin, BigDecimal precioMax) {
        if (precioMin == null && precioMax == null) {
            return Optional.empty();
        }
        Criteria criterio = Criteria.where(CAMPO_PRECIO);
        if (precioMin != null) {
            criterio = criterio.gte(precioMin.doubleValue());
        }
        if (precioMax != null) {
            criterio = criterio.lte(precioMax.doubleValue());
        }
        return Optional.of(criterio);
    }

    private List<ObjectId> buscarIdsCategoriasPorNombre(String categoria) {
        String buscada = normalizar(categoria);
        return categoriaRepository.findAll().stream()
                .filter(cat -> cat.getNombre() != null && normalizar(cat.getNombre()).equals(buscada))
                .map(Categoria::getId)
                .filter(ObjectId::isValid)
                .map(ObjectId::new)
                .toList();
    }

    private List<ObjectId> obtenerIdsFavoritos(String idCliente) {
        return listaProductosRepository.findByUsuarioIdAndEsFavoritosTrue(idCliente)
                .map(ListaProductos::getProductosId)
                .orElseGet(List::of)
                .stream()
                .filter(ObjectId::isValid)
                .map(ObjectId::new)
                .toList();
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

    private static ProductoCatalogoDto mapearACatalogo(
            Producto producto, Map<String, String> nombresCategoria, boolean esPremium,
            ResumenValoracionDto valoraciones) {
        List<ObjectId> idsCategorias = producto.getCategorias() == null ? List.of() : producto.getCategorias();
        List<String> categorias = idsCategorias.stream()
                .map(ObjectId::toHexString)
                .map(nombresCategoria::get)
                .filter(Objects::nonNull)
                .toList();
        boolean requierePremium = producto.isSoloPremium() && !esPremium;
        return ProductoMapper.aCatalogo(producto, categorias, requierePremium, valoraciones);
    }

    private static Sort ordenParaAgregacion(Sort sort) {
        List<Sort.Order> ordenes = sort.stream()
                .map(orden -> CAMPO_ID.equals(orden.getProperty())
                        ? orden
                        : new Sort.Order(orden.getDirection(), CAMPO_PRODUCTO + "." + orden.getProperty()))
                .toList();
        return ordenes.isEmpty() ? Sort.by(Sort.Direction.ASC, CAMPO_ID) : Sort.by(ordenes);
    }

    private static boolean estaEnBlanco(String texto) {
        return texto == null || texto.isBlank();
    }

    private static String normalizar(String texto) {
        String sinAcentos = Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "");
        return sinAcentos.trim().toLowerCase(Locale.ROOT);
    }

    /**
     * Construye una expresión regular segura (sin cuantificadores ni inyección regex) que permite
     * coincidencias parciales sin distinguir tildes ni mayúsculas directamente en MongoDB.
     */
    static String construirPatronSinAcentos(String texto) {
        String normalizado = normalizar(texto);
        StringBuilder patron = new StringBuilder(normalizado.length() * 6);
        for (int i = 0; i < normalizado.length(); i++) {
            char caracter = normalizado.charAt(i);
            patron.append(switch (caracter) {
                case 'a' -> "[aáàäâãå]";
                case 'e' -> "[eéèëê]";
                case 'i' -> "[iíìïî]";
                case 'o' -> "[oóòöôõ]";
                case 'u' -> "[uúùüû]";
                case 'n' -> "[nñ]";
                case 'c' -> "[cç]";
                default -> Pattern.quote(String.valueOf(caracter));
            });
        }
        return patron.toString();
    }

    /** Contenedor de salida del $facet de MongoDB para paginación y conteo en una sola operación. */
    static class ResultadoAgregacionCatalogo {
        private List<ConteoAgregacion> metadatos;
        private List<ProductoConValoracion> datos;

        public List<ConteoAgregacion> getMetadatos() {
            return metadatos;
        }

        public void setMetadatos(List<ConteoAgregacion> metadatos) {
            this.metadatos = metadatos;
        }

        public List<ProductoConValoracion> getDatos() {
            return datos;
        }

        public void setDatos(List<ProductoConValoracion> datos) {
            this.datos = datos;
        }

        long obtenerTotal() {
            if (metadatos == null || metadatos.isEmpty()) {
                return 0;
            }
            return metadatos.get(0).getTotal();
        }

        List<ProductoConValoracion> obtenerDatos() {
            return datos == null ? List.of() : datos;
        }
    }

    static class ConteoAgregacion {
        private long total;

        public long getTotal() {
            return total;
        }

        public void setTotal(long total) {
            this.total = total;
        }
    }

    static class ProductoConValoracion {
        private Producto producto;
        private Double mediaValoracion;

        public Producto getProducto() {
            return producto;
        }

        public void setProducto(Producto producto) {
            this.producto = producto;
        }

        public Double getMediaValoracion() {
            return mediaValoracion;
        }

        public void setMediaValoracion(Double mediaValoracion) {
            this.mediaValoracion = mediaValoracion;
        }
    }
}
