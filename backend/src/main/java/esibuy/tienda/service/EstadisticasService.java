package esibuy.tienda.service;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationOperation;
import org.springframework.stereotype.Service;

import esibuy.tienda.dto.EstadisticaProductoDto;
import esibuy.tienda.dto.ProductoValoradoDto;
import esibuy.tienda.dto.VendedorValoradoDto;
import esibuy.tienda.mapper.ConversorObjectId;
import esibuy.tienda.model.EstadoPedido;
import esibuy.tienda.model.LineaPedido;
import esibuy.tienda.model.Producto;
import esibuy.tienda.repository.PedidoRepository;
import esibuy.tienda.repository.ProductoRepository;

@Service
public class EstadisticasService {

    private static final String COLECCION_PEDIDOS = "pedidos";
    private static final String COLECCION_VALORACIONES = "valoraciones";
    private static final String COLECCION_PRODUCTOS = "productos";
    private static final String COLECCION_VENDEDORES = "vendedores";
    private static final String COLECCION_USUARIOS = "usuarios";
    private static final String CAMPO_UNIDADES_VENDIDAS = "unidadesVendidas";
    private static final String CAMPO_IMPORTE_TOTAL_CENTIMOS = "importeTotalCentimos";
    private static final String CAMPO_NOMBRE = "nombre";
    private static final String CAMPO_IMAGEN = "imagen";
    private static final String CAMPO_MEDIA = "media";
    private static final String CAMPO_TOTAL_VALORACIONES = "total";
    private static final int LIMITE_PRODUCTOS = 10;
    private static final Comparator<ResumenProducto> ORDEN_NOMBRE = Comparator
            .comparing(ResumenProducto::getNombre, String.CASE_INSENSITIVE_ORDER)
            .thenComparing(ResumenProducto::getNombre);
    private static final Comparator<ResumenProducto> ORDEN_MAS_VENDIDOS = Comparator
            .comparingInt(ResumenProducto::getUnidadesVendidas)
            .reversed()
            .thenComparing(ORDEN_NOMBRE);
    private static final Comparator<ResumenProducto> ORDEN_MENOS_VENDIDOS = Comparator
            .comparingInt(ResumenProducto::getUnidadesVendidas)
            .thenComparing(ORDEN_NOMBRE);

    private final PedidoRepository pedidoRepository;
    private final ProductoRepository productoRepository;
    private final MongoTemplate mongoTemplate;

    public EstadisticasService(
            PedidoRepository pedidoRepository,
            ProductoRepository productoRepository,
            MongoTemplate mongoTemplate) {
        this.pedidoRepository = pedidoRepository;
        this.productoRepository = productoRepository;
        this.mongoTemplate = mongoTemplate;
    }

    /**
     * Qué: Obtiene los diez productos con más unidades vendidas en toda la plataforma.
     * Para qué: Mostrar el ranking global a los administradores (HDU 45.1).
     * Cómo: Agrega las líneas de pedidos pagados, tramitados y finalizados en MongoDB.
     */
    public List<EstadisticaProductoDto> obtenerMasVendidosGlobales() {
        Aggregation agregacion = Aggregation.newAggregation(
                stage("$match", new Document("estado", new Document("$in",
                        List.of("PAGADO", "TRAMITADO", "FINALIZADO")))),
                stage("$unwind", "$lineas"),
                stage("$group", new Document("_id", "$lineas.productoId")
                        .append(CAMPO_UNIDADES_VENDIDAS, new Document("$sum", "$lineas.cantidad"))
                        .append(CAMPO_IMPORTE_TOTAL_CENTIMOS, new Document("$sum", subtotalEnCentimos()))
                        .append(CAMPO_NOMBRE, new Document("$first", "$lineas.nombre"))
                        .append(CAMPO_IMAGEN, new Document("$first", "$lineas.imagen"))),
                stage("$sort", new Document(CAMPO_UNIDADES_VENDIDAS, -1)),
                stage("$limit", LIMITE_PRODUCTOS),
                stage("$lookup", new Document("from", "productos")
                        .append("localField", "_id")
                        .append("foreignField", "_id")
                        .append("as", "producto")),
                stage("$unwind", new Document("path", "$producto")
                        .append("preserveNullAndEmptyArrays", true)),
                stage("$project", new Document("_id", 0)
                        .append("productoId", new Document("$toString", "$_id"))
                        .append(CAMPO_NOMBRE, new Document("$ifNull", List.of("$producto.nombre", "$nombre")))
                        .append(CAMPO_IMAGEN, new Document("$ifNull", List.of("$producto.imagen", "$imagen")))
                        .append(CAMPO_UNIDADES_VENDIDAS, 1)
                        .append(CAMPO_IMPORTE_TOTAL_CENTIMOS, 1)));

        return mongoTemplate.aggregate(agregacion, COLECCION_PEDIDOS, Document.class)
                .getMappedResults().stream()
                .map(EstadisticasService::aEstadisticaProducto)
                .toList();
    }

    /**
     * Qué: Obtiene los diez productos con mayor nota media de toda la plataforma.
     * Para qué: Mostrar el ranking global a los administradores (HU 45.2).
     * Cómo: Agrupa las valoraciones por producto, ordena por la media exacta y excluye referencias
     *     cuyo producto ya no exista; la media devuelta se redondea a un decimal.
     */
    public List<ProductoValoradoDto> obtenerMejorValoradosGlobales() {
        Aggregation agregacion = Aggregation.newAggregation(
                stage("$group", new Document("_id", "$productoId")
                        .append(CAMPO_MEDIA, new Document("$avg", "$puntuacion"))
                        .append(CAMPO_TOTAL_VALORACIONES, new Document("$sum", 1))),
                stage("$lookup", new Document("from", "productos")
                        .append("localField", "_id")
                        .append("foreignField", "_id")
                        .append("as", "producto")),
                stage("$unwind", "$producto"),
                stage("$sort", new Document(CAMPO_MEDIA, -1)),
                stage("$limit", LIMITE_PRODUCTOS),
                stage("$project", new Document("_id", 0)
                        .append("id", new Document("$toString", "$_id"))
                        .append(CAMPO_NOMBRE, "$producto.nombre")
                        .append(CAMPO_IMAGEN, "$producto.imagen")
                        .append(CAMPO_MEDIA, new Document("$round", List.of("$" + CAMPO_MEDIA, 1)))
                        .append(CAMPO_TOTAL_VALORACIONES, 1)));

        return mongoTemplate.aggregate(agregacion, COLECCION_VALORACIONES, Document.class)
                .getMappedResults().stream()
                .map(EstadisticasService::aProductoValorado)
                .toList();
    }

    /**
     * Qué: Obtiene los diez vendedores con mayor nota media global.
     * Para qué: Mostrar el ranking de calidad de comercios a administración (HU 45.3).
     * Cómo: Relaciona valoraciones con productos y vendedores activos, agrupa las puntuaciones
     *     originales por vendedor y limita el resultado a diez.
     */
    public List<VendedorValoradoDto> obtenerVendedoresMejorValoradosGlobales() {
        Aggregation agregacion = Aggregation.newAggregation(
                stage("$lookup", new Document("from", COLECCION_PRODUCTOS)
                        .append("localField", "productoId")
                        .append("foreignField", "_id")
                        .append("as", "producto")),
                stage("$unwind", "$producto"),
                stage("$addFields", new Document("vendedorIdTexto",
                        new Document("$toString", "$producto.vendedorId"))),
                stage("$lookup", new Document("from", COLECCION_VENDEDORES)
                        .append("localField", "vendedorIdTexto")
                        .append("foreignField", "usuarioId")
                        .append("as", "vendedor")),
                stage("$unwind", "$vendedor"),
                stage("$lookup", new Document("from", COLECCION_USUARIOS)
                        .append("localField", "vendedorIdTexto")
                        .append("foreignField", "_id")
                        .append("as", "usuario")),
                stage("$unwind", "$usuario"),
                stage("$match", new Document("usuario.rol", "VENDEDOR")
                        .append("usuario.estado", "ACTIVO")),
                stage("$group", new Document("_id", "$producto.vendedorId")
                        .append(CAMPO_MEDIA, new Document("$avg", "$puntuacion"))
                        .append(CAMPO_TOTAL_VALORACIONES, new Document("$sum", 1))
                        .append("nombreComercial", new Document("$first", "$vendedor.nombreComercial"))),
                stage("$sort", new Document(CAMPO_MEDIA, -1)),
                stage("$limit", LIMITE_PRODUCTOS),
                stage("$project", new Document("_id", 0)
                        .append("id", new Document("$toString", "$_id"))
                        .append("nombreComercial", 1)
                        .append(CAMPO_MEDIA, new Document("$round", List.of("$" + CAMPO_MEDIA, 1)))
                        .append(CAMPO_TOTAL_VALORACIONES, 1)));

        return mongoTemplate.aggregate(agregacion, COLECCION_VALORACIONES, Document.class)
                .getMappedResults().stream()
                .map(EstadisticasService::aVendedorValorado)
                .toList();
    }

    /**
     * Qué: Obtiene los diez productos más vendidos del vendedor.
     * Para qué: Mostrar su catálogo ordenado por unidades vendidas (HDU 22.1).
     * Cómo: Agrega las ventas de pedidos pagados, tramitados y finalizados y desempata por nombre.
     */
    public List<EstadisticaProductoDto> obtenerMasVendidos(String idVendedor) {
        return obtenerRanking(idVendedor, ORDEN_MAS_VENDIDOS);
    }

    /**
     * Qué: Obtiene los diez productos menos vendidos del vendedor.
     * Para qué: Mostrar también los productos de su catálogo que todavía no han vendido unidades (HDU 22.1).
     * Cómo: Incluye primero todos los productos del catálogo y agrega las ventas de pedidos pagados,
     * tramitados y finalizados.
     */
    public List<EstadisticaProductoDto> obtenerMenosVendidos(String idVendedor) {
        return obtenerRanking(idVendedor, ORDEN_MENOS_VENDIDOS);
    }

    private List<EstadisticaProductoDto> obtenerRanking(
            String idVendedor, Comparator<ResumenProducto> criterioOrden) {
        ObjectId vendedorId = ConversorObjectId.aObjectId(idVendedor);
        Map<ObjectId, ResumenProducto> resumenPorProducto = new HashMap<>();

        productoRepository.findByVendedorId(vendedorId).forEach(producto ->
                resumenPorProducto.put(producto.getId(), new ResumenProducto(producto)));

        pedidoRepository.findByVendedorIdAndEstadoIn(vendedorId,
                List.of(EstadoPedido.PAGADO, EstadoPedido.TRAMITADO, EstadoPedido.FINALIZADO))
                .forEach(pedido -> pedido.getLineas().forEach(linea -> {
                    ResumenProducto resumen = resumenPorProducto.get(linea.getProductoId());
                    if (resumen != null) {
                        resumen.agregarVenta(linea);
                    }
                }));

        return resumenPorProducto.values().stream()
                .sorted(criterioOrden)
                .limit(LIMITE_PRODUCTOS)
                .map(ResumenProducto::aDto)
                .toList();
    }

    private static Object subtotalEnCentimos() {
        Object factorDescuento = new Document("$divide", List.of(
                new Document("$subtract", List.of(100, "$lineas.descuentoAplicado")), 100));
        Object subtotalCentimos = new Document("$multiply", List.of(
                "$lineas.precioUnitario",
                factorDescuento,
                "$lineas.cantidad",
                100));
        return new Document("$round", List.of(subtotalCentimos, 0));
    }

    private static EstadisticaProductoDto aEstadisticaProducto(Document resultado) {
        Number unidadesVendidas = resultado.get(CAMPO_UNIDADES_VENDIDAS, Number.class);
        Number importeTotalCentimos = resultado.get(CAMPO_IMPORTE_TOTAL_CENTIMOS, Number.class);
        return new EstadisticaProductoDto(
                resultado.getString("productoId"),
                resultado.getString(CAMPO_NOMBRE),
                resultado.getString(CAMPO_IMAGEN),
                Math.toIntExact(unidadesVendidas.longValue()),
                importeTotalCentimos.longValue());
    }

    private static ProductoValoradoDto aProductoValorado(Document resultado) {
        Number media = resultado.get(CAMPO_MEDIA, Number.class);
        Number total = resultado.get(CAMPO_TOTAL_VALORACIONES, Number.class);
        return new ProductoValoradoDto(
                resultado.getString("id"),
                resultado.getString(CAMPO_NOMBRE),
                resultado.getString(CAMPO_IMAGEN),
                media.doubleValue(),
                total.longValue());
    }

    private static VendedorValoradoDto aVendedorValorado(Document resultado) {
        Number media = resultado.get(CAMPO_MEDIA, Number.class);
        Number total = resultado.get(CAMPO_TOTAL_VALORACIONES, Number.class);
        return new VendedorValoradoDto(
                resultado.getString("id"),
                resultado.getString("nombreComercial"),
                media.doubleValue(),
                total.longValue());
    }

    private static AggregationOperation stage(String name, Object value) {
        return context -> new Document(name, value);
    }

    private static final class ResumenProducto {

        private final Producto producto;
        private int unidadesVendidas;
        private long importeTotalCentimos;

        private ResumenProducto(Producto producto) {
            this.producto = producto;
        }

        private void agregarVenta(LineaPedido linea) {
            unidadesVendidas = Math.addExact(unidadesVendidas, linea.getCantidad());
            long importeLineaCentimos = linea.calcularSubtotal()
                    .movePointRight(2)
                    .longValueExact();
            importeTotalCentimos = Math.addExact(importeTotalCentimos, importeLineaCentimos);
        }

        private String getNombre() {
            return producto.getNombre();
        }

        private int getUnidadesVendidas() {
            return unidadesVendidas;
        }

        private EstadisticaProductoDto aDto() {
            return new EstadisticaProductoDto(
                    producto.getId().toHexString(),
                    producto.getNombre(),
                    producto.getImagen(),
                    unidadesVendidas,
                    importeTotalCentimos);
        }
    }
}
