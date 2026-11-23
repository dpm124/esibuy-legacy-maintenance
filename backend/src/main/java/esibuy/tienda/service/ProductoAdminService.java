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
    private static final String CAMPO_NOMBRE_VENDEDOR = "nombreVendedorAdmin";
    private static final String CAMPO_EMAIL_VENDEDOR = "emailVendedorAdmin";
    private static final String CAMPO_ESTADO_VENDEDOR = "estadoVendedorAdmin";
    private static final String CAMPO_DISPONIBLE = "disponibleAdmin";
    private static final Set<String> CAMPOS_ORDEN_PERMITIDOS =
            Set.of("producto", "nombre", "vendedor", "nombreVendedor", "emailVendedor",
                    "precio", "stock", "disponibilidad", "disponible", "estadoVendedor");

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
                    ? Criteria.where("disponible").is(true).and("stock").gt(0)
                    : new Criteria().norOperator(
                            Criteria.where("disponible").is(true).and("stock").gt(0));
            operaciones.add(stage("$match", filtroDisponibilidad.getCriteriaObject()));
        }
        operaciones.add(stage("$set", new Document("idVendedorTexto",
                new Document("$toString", "$vendedorId"))));
        operaciones.add(stage("$lookup", lookupVendedoresString()));
        operaciones.add(stage("$lookup", lookupVendedoresObjectId()));
        operaciones.add(stage("$lookup", lookupUsuariosString()));
        operaciones.add(stage("$lookup", lookupUsuariosObjectId()));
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
                .append("localField", "idVendedorTexto")
                .append("foreignField", "usuarioId")
                .append("as", "datosVendedorTexto");
    }

    private static Document lookupVendedoresObjectId() {
        return new Document("from", COLECCION_VENDEDORES)
                .append("localField", "vendedorId")
                .append("foreignField", "usuarioId")
                .append("as", "datosVendedorObjectId");
    }

    private static Document lookupUsuariosString() {
        return lookupUsuario("idVendedorTexto", "usuarioVendedorTexto");
    }

    private static Document lookupUsuariosObjectId() {
        return lookupUsuario("vendedorId", "usuarioVendedorObjectId");
    }

    private static Document lookupUsuario(String localField, String alias) {
        List<Document> pipeline = List.of(new Document("$project", new Document("_id", 0)
                .append("nombre", 1)
                .append("apellidos", 1)
                .append("email", 1)
                .append("estado", 1)));
        return new Document("from", COLECCION_USUARIOS)
                .append("localField", localField)
                .append("foreignField", "_id")
                .append("pipeline", pipeline)
                .append("as", alias);
    }

    private static Document camposVendedor() {
        Object nombreComercial = new Document("$ifNull", List.of(
                new Document("$arrayElemAt", List.of("$datosVendedorTexto.nombreComercial", 0)),
                new Document("$arrayElemAt", List.of("$datosVendedorObjectId.nombreComercial", 0))));
        Object nombre = campoUsuario("nombre", "");
        Object apellidos = campoUsuario("apellidos", "");
        Object email = campoUsuario("email", "");
        Object nombrePersonal = new Document("$trim", new Document("input",
                new Document("$concat", List.of(nombre, " ", apellidos))));
        Object nombreSinComercial = new Document("$cond", List.of(
                new Document("$ne", List.of(nombre, "")),
                nombrePersonal,
                campoUsuario("email", "Vendedor no encontrado")));
        Object nombreVisible = new Document("$cond", List.of(
                new Document("$ne", List.of(new Document("$ifNull", List.of(nombreComercial, "")), "")),
                nombreComercial,
                nombreSinComercial));

        return new Document(CAMPO_NOMBRE_VENDEDOR, nombreVisible)
                .append(CAMPO_EMAIL_VENDEDOR, email)
                .append(CAMPO_ESTADO_VENDEDOR, campoUsuario("estado", "DESCONOCIDO"))
                .append(CAMPO_DISPONIBLE, new Document("$and", List.of(
                        new Document("$eq", List.of("$disponible", true)),
                        new Document("$gt", List.of("$stock", 0)))));
    }

    private static Object campoUsuario(String campo, Object valorPorDefecto) {
        Object delIdTexto = new Document("$arrayElemAt",
                List.of("$usuarioVendedorTexto." + campo, 0));
        Object delObjectId = new Document("$arrayElemAt",
                List.of("$usuarioVendedorObjectId." + campo, 0));
        return new Document("$ifNull", List.of(
                new Document("$ifNull", List.of(delIdTexto, delObjectId)),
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
                    Criteria.where("nombre").regex(patron, "i"),
                    Criteria.where(CAMPO_NOMBRE_VENDEDOR).regex(patron, "i")));
        }

        return filtros.isEmpty() ? null : new Criteria().andOperator(filtros.toArray(Criteria[]::new));
    }

    private static Pageable normalizarPaginacion(Pageable pageable) {
        Sort ordenPorDefecto = Sort.by(Sort.Direction.ASC, "nombre").and(Sort.by("_id"));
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
            case "producto", "nombre" -> "nombre";
            case "vendedor", "nombreVendedor" -> CAMPO_NOMBRE_VENDEDOR;
            case "emailVendedor" -> CAMPO_EMAIL_VENDEDOR;
            case "precio", "stock" -> campo;
            case "disponibilidad", "disponible" -> CAMPO_DISPONIBLE;
            case "estadoVendedor" -> CAMPO_ESTADO_VENDEDOR;
            default -> "_id";
        };
    }

    private static Document proyeccionRespuesta() {
        return new Document("_id", 0)
                .append("id", new Document("$toString", "$_id"))
                .append("nombre", 1)
                .append("precio", 1)
                .append("stock", 1)
                .append("disponible", "$" + CAMPO_DISPONIBLE)
                .append("imagen", 1)
                .append("vendedorId", new Document("$ifNull", List.of(
                        new Document("$toString", "$vendedorId"), "")))
                .append("nombreVendedor", "$" + CAMPO_NOMBRE_VENDEDOR)
                .append("emailVendedor", "$" + CAMPO_EMAIL_VENDEDOR)
                .append("estadoVendedor", "$" + CAMPO_ESTADO_VENDEDOR);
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
        Number precio = producto.get("precio", Number.class);
        Number stock = producto.get("stock", Number.class);
        return new ProductoAdminResumenDto(
                producto.getString("id"),
                producto.getString("nombre"),
                precio == null ? null : BigDecimal.valueOf(precio.doubleValue()),
                stock == null ? 0 : stock.intValue(),
                Boolean.TRUE.equals(producto.getBoolean("disponible")),
                producto.getString("imagen"),
                producto.getString("vendedorId"),
                producto.getString("nombreVendedor"),
                producto.getString("emailVendedor"),
                producto.getString("estadoVendedor"));
    }

    private static AggregationOperation stage(String name, Document stage) {
        return context -> new Document(name, stage);
    }
}
