package esibuy.tienda.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import org.bson.Document;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationOperation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

import esibuy.tienda.dto.ProductoAdminResumenDto;

@Service
public class ProductoAdminService {

    private static final String COLECCION_PRODUCTOS = "productos";
    private static final String COLECCION_VENDEDORES = "vendedores";
    private static final String COLECCION_USUARIOS = "usuarios";
    private static final String CAMPO_NOMBRE = "nombre";
    private static final String CAMPO_EMAIL = "email";
    private static final String CAMPO_PRECIO = "precio";
    private static final String CAMPO_STOCK = "stock";
    private static final String CAMPO_DISPONIBLE_PRODUCTO = "disponible";
    private static final String CAMPO_VENDEDOR_ID = "vendedorId";
    private static final String CAMPO_ID_VENDEDOR_TEXTO = "idVendedorTexto";
    private static final String CLAVE_NOMBRE_VENDEDOR = "nombreVendedor";
    private static final String CLAVE_EMAIL_VENDEDOR = "emailVendedor";
    private static final String CLAVE_ESTADO_VENDEDOR = "estadoVendedor";
    private static final String CAMPO_NOMBRE_VENDEDOR = "nombreVendedorAdmin";
    private static final String CAMPO_EMAIL_VENDEDOR = "emailVendedorAdmin";
    private static final String CAMPO_ESTADO_VENDEDOR = "estadoVendedorAdmin";
    private static final String CAMPO_DISPONIBLE = "disponibleAdmin";
    private static final String CLAVE_LOCAL_FIELD = "localField";
    private static final String CLAVE_FOREIGN_FIELD = "foreignField";
    private static final String OP_LOOKUP = "$lookup";
    private static final String OP_TO_STRING = "$toString";
    private static final String OP_IF_NULL = "$ifNull";
    private static final String OP_ARRAY_ELEM_AT = "$arrayElemAt";
    private static final Set<String> CAMPOS_ORDEN_PERMITIDOS =
            Set.of("producto", CAMPO_NOMBRE, "vendedor", CLAVE_NOMBRE_VENDEDOR, CLAVE_EMAIL_VENDEDOR,
                    CAMPO_PRECIO, CAMPO_STOCK, "disponibilidad", CAMPO_DISPONIBLE_PRODUCTO,
                    CLAVE_ESTADO_VENDEDOR);

    private final MongoTemplate mongoTemplate;

    public ProductoAdminService(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    /**
     * Filtra y pagina los productos en MongoDB, resolviendo allí los datos del vendedor para
     * que el conteo y el contenido de la página correspondan al mismo conjunto de resultados.
     */
    @PreAuthorize("hasRole('ADMIN')")
    public Page<ProductoAdminResumenDto> obtenerProductos(
            Boolean disponible,
            String estadoVendedor,
            String nombreVendedor,
            String busqueda,
            Pageable pageable) {
        Pageable paginacion = normalizarPaginacion(pageable);
        List<AggregationOperation> operaciones = new ArrayList<>();
        if (disponible != null) {
            Criteria filtroDisponibilidad = disponible
                    ? Criteria.where(CAMPO_DISPONIBLE_PRODUCTO).is(true).and(CAMPO_STOCK).gt(0)
                    : new Criteria().norOperator(
                            Criteria.where(CAMPO_DISPONIBLE_PRODUCTO).is(true).and(CAMPO_STOCK).gt(0));
            operaciones.add(stage("$match", filtroDisponibilidad.getCriteriaObject()));
        }
        operaciones.add(stage("$set", new Document(CAMPO_ID_VENDEDOR_TEXTO,
                new Document(OP_TO_STRING, "$" + CAMPO_VENDEDOR_ID))));
        operaciones.add(stage(OP_LOOKUP, lookupVendedoresString()));
        operaciones.add(stage(OP_LOOKUP, lookupVendedoresObjectId()));
        operaciones.add(stage(OP_LOOKUP, lookupUsuariosString()));
        operaciones.add(stage(OP_LOOKUP, lookupUsuariosObjectId()));
        operaciones.add(stage("$set", camposVendedor()));

        Criteria filtros = construirCriterio(estadoVendedor, nombreVendedor, busqueda);
        if (filtros != null) {
            operaciones.add(stage("$match", filtros.getCriteriaObject()));
        }

        operaciones.add(stage("$facet", new Document("metadatos", List.of(
                        new Document("$count", "total")))
                .append("datos", List.of(
                        new Document("$sort", sortParaAgregacion(paginacion.getSort())),
                        new Document("$skip", paginacion.getOffset()),
                        new Document("$limit", paginacion.getPageSize()),
                        new Document("$project", proyeccionRespuesta())))));

        Aggregation aggregation = Aggregation.newAggregation(operaciones);
        Document resultado = mongoTemplate
                .aggregate(aggregation, COLECCION_PRODUCTOS, Document.class)
                .getUniqueMappedResult();

        long total = obtenerTotal(resultado);
        List<ProductoAdminResumenDto> contenido = obtenerProductos(resultado);
        return new PageImpl<>(contenido, paginacion, total);
    }

    private static Document lookupVendedoresString() {
        return new Document("from", COLECCION_VENDEDORES)
                .append(CLAVE_LOCAL_FIELD, CAMPO_ID_VENDEDOR_TEXTO)
                .append(CLAVE_FOREIGN_FIELD, "usuarioId")
                .append("as", "datosVendedorTexto");
    }

    private static Document lookupVendedoresObjectId() {
        return new Document("from", COLECCION_VENDEDORES)
                .append(CLAVE_LOCAL_FIELD, CAMPO_VENDEDOR_ID)
                .append(CLAVE_FOREIGN_FIELD, "usuarioId")
                .append("as", "datosVendedorObjectId");
    }

    private static Document lookupUsuariosString() {
        return lookupUsuario(CAMPO_ID_VENDEDOR_TEXTO, "usuarioVendedorTexto");
    }

    private static Document lookupUsuariosObjectId() {
        return lookupUsuario(CAMPO_VENDEDOR_ID, "usuarioVendedorObjectId");
    }

    private static Document lookupUsuario(String localField, String alias) {
        List<Document> pipeline = List.of(new Document("$project", new Document("_id", 0)
                .append(CAMPO_NOMBRE, 1)
                .append("apellidos", 1)
                .append(CAMPO_EMAIL, 1)
                .append("estado", 1)));
        return new Document("from", COLECCION_USUARIOS)
                .append(CLAVE_LOCAL_FIELD, localField)
                .append(CLAVE_FOREIGN_FIELD, "_id")
                .append("pipeline", pipeline)
                .append("as", alias);
    }

    private static Document camposVendedor() {
        Object nombreComercial = new Document(OP_IF_NULL, List.of(
                new Document(OP_ARRAY_ELEM_AT, List.of("$datosVendedorTexto.nombreComercial", 0)),
                new Document(OP_ARRAY_ELEM_AT, List.of("$datosVendedorObjectId.nombreComercial", 0))));
        Object nombre = campoUsuario(CAMPO_NOMBRE, "");
        Object apellidos = campoUsuario("apellidos", "");
        Object email = campoUsuario(CAMPO_EMAIL, "");
        Object nombrePersonal = new Document("$trim", new Document("input",
                new Document("$concat", List.of(nombre, " ", apellidos))));
        Object nombreSinComercial = new Document("$cond", List.of(
                new Document("$ne", List.of(nombre, "")),
                nombrePersonal,
                campoUsuario(CAMPO_EMAIL, "Vendedor no encontrado")));
        Object nombreVisible = new Document("$cond", List.of(
                new Document("$ne", List.of(new Document(OP_IF_NULL, List.of(nombreComercial, "")), "")),
                nombreComercial,
                nombreSinComercial));

        return new Document(CAMPO_NOMBRE_VENDEDOR, nombreVisible)
                .append(CAMPO_EMAIL_VENDEDOR, email)
                .append(CAMPO_ESTADO_VENDEDOR, campoUsuario("estado", "DESCONOCIDO"))
                .append(CAMPO_DISPONIBLE, new Document("$and", List.of(
                        new Document("$eq", List.of("$" + CAMPO_DISPONIBLE_PRODUCTO, true)),
                        new Document("$gt", List.of("$" + CAMPO_STOCK, 0)))));
    }

    private static Object campoUsuario(String campo, Object valorPorDefecto) {
        Object delIdTexto = new Document(OP_ARRAY_ELEM_AT,
                List.of("$usuarioVendedorTexto." + campo, 0));
        Object delObjectId = new Document(OP_ARRAY_ELEM_AT,
                List.of("$usuarioVendedorObjectId." + campo, 0));
        return new Document(OP_IF_NULL, List.of(
                new Document(OP_IF_NULL, List.of(delIdTexto, delObjectId)),
                valorPorDefecto));
    }

    private static Criteria construirCriterio(
            String estadoVendedor, String nombreVendedor, String busqueda) {
        List<Criteria> filtros = new ArrayList<>();
        if (estadoVendedor != null && !estadoVendedor.isBlank()
                && !"TODOS".equalsIgnoreCase(estadoVendedor.trim())) {
            filtros.add(Criteria.where(CAMPO_ESTADO_VENDEDOR)
                    .is(estadoVendedor.trim().toUpperCase(Locale.ROOT)));
        }
        if (nombreVendedor != null && !nombreVendedor.isBlank()) {
            filtros.add(Criteria.where(CAMPO_NOMBRE_VENDEDOR)
                    .regex(Pattern.quote(nombreVendedor.trim()), "i"));
        }
        if (busqueda != null && !busqueda.isBlank()) {
            String patron = BusquedaCatalogoService.construirPatronSinAcentos(busqueda.trim());
            filtros.add(new Criteria().orOperator(
                    Criteria.where(CAMPO_NOMBRE).regex(patron, "i"),
                    Criteria.where(CAMPO_NOMBRE_VENDEDOR).regex(patron, "i")));
        }

        return filtros.isEmpty() ? null : new Criteria().andOperator(filtros.toArray(Criteria[]::new));
    }

    private static Pageable normalizarPaginacion(Pageable pageable) {
        Sort ordenPorDefecto = Sort.by(Sort.Direction.ASC, CAMPO_NOMBRE).and(Sort.by("_id"));
        if (pageable == null || pageable.isUnpaged()) {
            return PageRequest.of(0, ProductoService.TAMANO_PAGINA_DEFECTO, ordenPorDefecto);
        }

        int tamano = Math.clamp(pageable.getPageSize(), 1, ProductoService.TAMANO_PAGINA_MAXIMO);
        List<Sort.Order> ordenes = pageable.getSort().stream()
                .filter(orden -> CAMPOS_ORDEN_PERMITIDOS.contains(orden.getProperty()))
                .toList();
        Sort orden = ordenes.isEmpty() ? ordenPorDefecto : Sort.by(ordenes).and(Sort.by("_id"));
        return PageRequest.of(Math.max(0, pageable.getPageNumber()), tamano, orden);
    }

    private static Document sortParaAgregacion(Sort sort) {
        Document orden = new Document();
        sort.forEach(item -> orden.put(campoOrdenAgregacion(item.getProperty()),
                item.isAscending() ? 1 : -1));
        if (!orden.containsKey("_id")) {
            orden.append("_id", 1);
        }
        return orden;
    }

    private static String campoOrdenAgregacion(String campo) {
        return switch (campo) {
            case "producto", CAMPO_NOMBRE -> CAMPO_NOMBRE;
            case "vendedor", CLAVE_NOMBRE_VENDEDOR -> CAMPO_NOMBRE_VENDEDOR;
            case CLAVE_EMAIL_VENDEDOR -> CAMPO_EMAIL_VENDEDOR;
            case CAMPO_PRECIO, CAMPO_STOCK -> campo;
            case "disponibilidad", CAMPO_DISPONIBLE_PRODUCTO -> CAMPO_DISPONIBLE;
            case CLAVE_ESTADO_VENDEDOR -> CAMPO_ESTADO_VENDEDOR;
            default -> "_id";
        };
    }

    private static Document proyeccionRespuesta() {
        return new Document("_id", 0)
                .append("id", new Document(OP_TO_STRING, "$_id"))
                .append(CAMPO_NOMBRE, 1)
                .append(CAMPO_PRECIO, 1)
                .append(CAMPO_STOCK, 1)
                .append(CAMPO_DISPONIBLE_PRODUCTO, "$" + CAMPO_DISPONIBLE)
                .append("imagen", 1)
                .append(CAMPO_VENDEDOR_ID, new Document(OP_IF_NULL, List.of(
                        new Document(OP_TO_STRING, "$" + CAMPO_VENDEDOR_ID), "")))
                .append(CLAVE_NOMBRE_VENDEDOR, "$" + CAMPO_NOMBRE_VENDEDOR)
                .append(CLAVE_EMAIL_VENDEDOR, "$" + CAMPO_EMAIL_VENDEDOR)
                .append(CLAVE_ESTADO_VENDEDOR, "$" + CAMPO_ESTADO_VENDEDOR);
    }

    private static long obtenerTotal(Document resultado) {
        if (resultado == null) {
            return 0;
        }
        List<Document> metadatos = resultado.getList("metadatos", Document.class);
        return metadatos == null || metadatos.isEmpty()
                ? 0
                : metadatos.get(0).get("total", Number.class).longValue();
    }

    private static List<ProductoAdminResumenDto> obtenerProductos(Document resultado) {
        if (resultado == null) {
            return List.of();
        }
        List<Document> documentos = resultado.getList("datos", Document.class);
        if (documentos == null) {
            return List.of();
        }
        return documentos.stream()
                .map(ProductoAdminService::aResumenAdmin)
                .toList();
    }

    private static ProductoAdminResumenDto aResumenAdmin(Document producto) {
        Number precio = producto.get(CAMPO_PRECIO, Number.class);
        Number stock = producto.get(CAMPO_STOCK, Number.class);
        return new ProductoAdminResumenDto(
                producto.getString("id"),
                producto.getString(CAMPO_NOMBRE),
                precio == null ? null : BigDecimal.valueOf(precio.doubleValue()),
                stock == null ? 0 : stock.intValue(),
                Boolean.TRUE.equals(producto.getBoolean(CAMPO_DISPONIBLE_PRODUCTO)),
                producto.getString("imagen"),
                producto.getString(CAMPO_VENDEDOR_ID),
                producto.getString(CLAVE_NOMBRE_VENDEDOR),
                producto.getString(CLAVE_EMAIL_VENDEDOR),
                producto.getString(CLAVE_ESTADO_VENDEDOR));
    }

    private static AggregationOperation stage(String name, Document stage) {
        return context -> new Document(name, stage);
    }
}
