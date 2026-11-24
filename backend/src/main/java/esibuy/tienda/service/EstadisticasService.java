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

import esibuy.identidad.model.EstadoUsuario;
import esibuy.identidad.model.RolUsuario;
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
    private static final String CAMPO_ID = "_id";
    private static final String CAMPO_ESTADO = "estado";
    private static final String CAMPO_ROL = "rol";
    private static final String CAMPO_LINEAS = "lineas";
    private static final String CAMPO_PRODUCTO_ID = "productoId";
    private static final String CAMPO_PRODUCTO = "producto";
    private static final String CAMPO_VENDEDOR_ID = "vendedorId";
    private static final String CAMPO_VENDEDOR_ID_TEXTO = "vendedorIdTexto";
    private static final String CAMPO_VENDEDOR = "vendedor";
    private static final String CAMPO_USUARIO = "usuario";
    private static final String CAMPO_NOMBRE_COMERCIAL = "nombreComercial";
    private static final String CAMPO_PUNTUACION = "puntuacion";
    private static final String CAMPO_CANTIDAD = "cantidad";
    private static final String CAMPO_PRECIO_UNITARIO = "precioUnitario";
    private static final String CAMPO_DESCUENTO_APLICADO = "descuentoAplicado";
    private static final String CAMPO_FROM = "from";
    private static final String CAMPO_LOCAL_FIELD = "localField";
    private static final String CAMPO_FOREIGN_FIELD = "foreignField";
    private static final String CAMPO_AS = "as";
    private static final String CAMPO_PATH = "path";
    private static final String CAMPO_PRESERVE_NULL_AND_EMPTY_ARRAYS = "preserveNullAndEmptyArrays";
    private static final String CAMPO_UNIDADES_VENDIDAS = "unidadesVendidas";
    private static final String CAMPO_IMPORTE_TOTAL_CENTIMOS = "importeTotalCentimos";
    private static final String CAMPO_NOMBRE = "nombre";
    private static final String CAMPO_IMAGEN = "imagen";
    private static final String CAMPO_MEDIA = "media";
    private static final String CAMPO_TOTAL_VALORACIONES = "total";
    private static final String CAMPO_ID_RESULTADO = "id";
    private static final String OPERADOR_MATCH = "$match";
    private static final String OPERADOR_GROUP = "$group";
    private static final String OPERADOR_LOOKUP = "$lookup";
    private static final String OPERADOR_UNWIND = "$unwind";
    private static final String OPERADOR_SORT = "$sort";
    private static final String OPERADOR_LIMIT = "$limit";
    private static final String OPERADOR_PROJECT = "$project";
    private static final String OPERADOR_ADD_FIELDS = "$addFields";
    private static final String OPERADOR_AVG = "$avg";
    private static final String OPERADOR_SUM = "$sum";
    private static final String OPERADOR_FIRST = "$first";
    private static final String OPERADOR_ROUND = "$round";
    private static final String OPERADOR_DIVIDE = "$divide";
    private static final String OPERADOR_SUBTRACT = "$subtract";
    private static final String OPERADOR_MULTIPLY = "$multiply";
    private static final String OPERADOR_IF_NULL = "$ifNull";
    private static final String OPERADOR_TO_STRING = "$toString";
    private static final String RUTA_MEDIA = "$media";
    private static final int LIMITE_RANKING = 10;
    private static final int DECIMALES_MEDIA = 1;
    private static final int ORDEN_DESCENDENTE = -1;
    private static final List<EstadoPedido> ESTADOS_PEDIDO_CONFIRMADOS = List.of(
            EstadoPedido.PAGADO, EstadoPedido.TRAMITADO, EstadoPedido.FINALIZADO);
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
                stage(OPERADOR_MATCH, new Document(CAMPO_ESTADO, new Document("$in",
                        ESTADOS_PEDIDO_CONFIRMADOS.stream().map(Enum::name).toList()))),
                stage(OPERADOR_UNWIND, "$" + CAMPO_LINEAS),
                stage(OPERADOR_GROUP, new Document(CAMPO_ID, "$" + CAMPO_LINEAS + "." + CAMPO_PRODUCTO_ID)
                        .append(CAMPO_UNIDADES_VENDIDAS,
                                new Document(OPERADOR_SUM, "$" + CAMPO_LINEAS + "." + CAMPO_CANTIDAD))
                        .append(CAMPO_IMPORTE_TOTAL_CENTIMOS, new Document(OPERADOR_SUM, subtotalEnCentimos()))
                        .append(CAMPO_NOMBRE, new Document(OPERADOR_FIRST, "$" + CAMPO_LINEAS + "." + CAMPO_NOMBRE))
                        .append(CAMPO_IMAGEN, new Document(OPERADOR_FIRST, "$" + CAMPO_LINEAS + "." + CAMPO_IMAGEN))),
                stage(OPERADOR_SORT, new Document(CAMPO_UNIDADES_VENDIDAS, ORDEN_DESCENDENTE)),
                stage(OPERADOR_LIMIT, LIMITE_RANKING),
                stage(OPERADOR_LOOKUP, new Document(CAMPO_FROM, COLECCION_PRODUCTOS)
                        .append(CAMPO_LOCAL_FIELD, CAMPO_ID)
                        .append(CAMPO_FOREIGN_FIELD, CAMPO_ID)
                        .append(CAMPO_AS, CAMPO_PRODUCTO)),
                stage(OPERADOR_UNWIND, new Document(CAMPO_PATH, "$" + CAMPO_PRODUCTO)
                        .append(CAMPO_PRESERVE_NULL_AND_EMPTY_ARRAYS, true)),
                stage(OPERADOR_PROJECT, new Document(CAMPO_ID, 0)
                        .append(CAMPO_PRODUCTO_ID, new Document(OPERADOR_TO_STRING, "$" + CAMPO_ID))
                        .append(CAMPO_NOMBRE, new Document(OPERADOR_IF_NULL,
                                List.of("$" + CAMPO_PRODUCTO + "." + CAMPO_NOMBRE, "$" + CAMPO_NOMBRE)))
                        .append(CAMPO_IMAGEN, new Document(OPERADOR_IF_NULL,
                                List.of("$" + CAMPO_PRODUCTO + "." + CAMPO_IMAGEN, "$" + CAMPO_IMAGEN)))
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
                stage(OPERADOR_GROUP, agruparValoraciones("$" + CAMPO_PRODUCTO_ID)),
                stage(OPERADOR_LOOKUP, new Document(CAMPO_FROM, COLECCION_PRODUCTOS)
                        .append(CAMPO_LOCAL_FIELD, CAMPO_ID)
                        .append(CAMPO_FOREIGN_FIELD, CAMPO_ID)
                        .append(CAMPO_AS, CAMPO_PRODUCTO)),
                stage(OPERADOR_UNWIND, "$" + CAMPO_PRODUCTO),
                stage(OPERADOR_SORT, new Document(CAMPO_MEDIA, ORDEN_DESCENDENTE)),
                stage(OPERADOR_LIMIT, LIMITE_RANKING),
                stage(OPERADOR_PROJECT, proyeccionValoracion(new Document(CAMPO_ID, 0)
                        .append(CAMPO_ID_RESULTADO, new Document(OPERADOR_TO_STRING, "$" + CAMPO_ID))
                        .append(CAMPO_NOMBRE, "$" + CAMPO_PRODUCTO + "." + CAMPO_NOMBRE)
                        .append(CAMPO_IMAGEN, "$" + CAMPO_PRODUCTO + "." + CAMPO_IMAGEN))));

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
                stage(OPERADOR_LOOKUP, new Document(CAMPO_FROM, COLECCION_PRODUCTOS)
                        .append(CAMPO_LOCAL_FIELD, CAMPO_PRODUCTO_ID)
                        .append(CAMPO_FOREIGN_FIELD, CAMPO_ID)
                        .append(CAMPO_AS, CAMPO_PRODUCTO)),
                stage(OPERADOR_UNWIND, "$" + CAMPO_PRODUCTO),
                stage(OPERADOR_ADD_FIELDS, new Document(CAMPO_VENDEDOR_ID_TEXTO,
                        new Document(OPERADOR_TO_STRING, "$" + CAMPO_PRODUCTO + "." + CAMPO_VENDEDOR_ID))),
                stage(OPERADOR_LOOKUP, new Document(CAMPO_FROM, COLECCION_VENDEDORES)
                        .append(CAMPO_LOCAL_FIELD, CAMPO_VENDEDOR_ID_TEXTO)
                        .append(CAMPO_FOREIGN_FIELD, "usuarioId")
                        .append(CAMPO_AS, CAMPO_VENDEDOR)),
                stage(OPERADOR_UNWIND, "$" + CAMPO_VENDEDOR),
                stage(OPERADOR_LOOKUP, new Document(CAMPO_FROM, COLECCION_USUARIOS)
                        .append(CAMPO_LOCAL_FIELD, CAMPO_PRODUCTO + "." + CAMPO_VENDEDOR_ID)
                        .append(CAMPO_FOREIGN_FIELD, CAMPO_ID)
                        .append(CAMPO_AS, CAMPO_USUARIO)),
                stage(OPERADOR_UNWIND, "$" + CAMPO_USUARIO),
                stage(OPERADOR_MATCH, new Document(CAMPO_USUARIO + "." + CAMPO_ROL,
                        RolUsuario.VENDEDOR.name())
                        .append(CAMPO_USUARIO + "." + CAMPO_ESTADO, EstadoUsuario.ACTIVO.name())),
                stage(OPERADOR_GROUP, agruparValoraciones("$" + CAMPO_PRODUCTO + "." + CAMPO_VENDEDOR_ID)
                        .append(CAMPO_NOMBRE_COMERCIAL,
                                new Document(OPERADOR_FIRST,
                                        "$" + CAMPO_VENDEDOR + "." + CAMPO_NOMBRE_COMERCIAL))),
                stage(OPERADOR_SORT, new Document(CAMPO_MEDIA, ORDEN_DESCENDENTE)),
                stage(OPERADOR_LIMIT, LIMITE_RANKING),
                stage(OPERADOR_PROJECT, proyeccionValoracion(new Document(CAMPO_ID, 0)
                        .append(CAMPO_ID_RESULTADO, new Document(OPERADOR_TO_STRING, "$" + CAMPO_ID))
                        .append(CAMPO_NOMBRE_COMERCIAL, 1))));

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

        pedidoRepository.findByVendedorIdAndEstadoIn(vendedorId, ESTADOS_PEDIDO_CONFIRMADOS)
                .forEach(pedido -> pedido.getLineas().forEach(linea -> {
                    ResumenProducto resumen = resumenPorProducto.get(linea.getProductoId());
                    if (resumen != null) {
                        resumen.agregarVenta(linea);
                    }
                }));

        return resumenPorProducto.values().stream()
                .sorted(criterioOrden)
                .limit(LIMITE_RANKING)
                .map(ResumenProducto::aDto)
                .toList();
    }

    private static Object subtotalEnCentimos() {
        Object factorDescuento = new Document(OPERADOR_DIVIDE, List.of(
                new Document(OPERADOR_SUBTRACT,
                        List.of(100, "$" + CAMPO_LINEAS + "." + CAMPO_DESCUENTO_APLICADO)),
                100));
        Object subtotalCentimos = new Document(OPERADOR_MULTIPLY, List.of(
                "$" + CAMPO_LINEAS + "." + CAMPO_PRECIO_UNITARIO,
                factorDescuento,
                "$" + CAMPO_LINEAS + "." + CAMPO_CANTIDAD,
                100));
        return new Document(OPERADOR_ROUND, List.of(subtotalCentimos, 0));
    }

    private static EstadisticaProductoDto aEstadisticaProducto(Document resultado) {
        Number unidadesVendidas = resultado.get(CAMPO_UNIDADES_VENDIDAS, Number.class);
        Number importeTotalCentimos = resultado.get(CAMPO_IMPORTE_TOTAL_CENTIMOS, Number.class);
        return new EstadisticaProductoDto(
                resultado.getString(CAMPO_PRODUCTO_ID),
                resultado.getString(CAMPO_NOMBRE),
                resultado.getString(CAMPO_IMAGEN),
                Math.toIntExact(unidadesVendidas.longValue()),
                importeTotalCentimos.longValue());
    }

    private static ProductoValoradoDto aProductoValorado(Document resultado) {
        return new ProductoValoradoDto(
                resultado.getString(CAMPO_ID_RESULTADO),
                resultado.getString(CAMPO_NOMBRE),
                resultado.getString(CAMPO_IMAGEN),
                leerMedia(resultado),
                leerTotalValoraciones(resultado));
    }

    private static VendedorValoradoDto aVendedorValorado(Document resultado) {
        return new VendedorValoradoDto(
                resultado.getString(CAMPO_ID_RESULTADO),
                resultado.getString(CAMPO_NOMBRE_COMERCIAL),
                leerMedia(resultado),
                leerTotalValoraciones(resultado));
    }

    private static double leerMedia(Document resultado) {
        return resultado.get(CAMPO_MEDIA, Number.class).doubleValue();
    }

    private static long leerTotalValoraciones(Document resultado) {
        return resultado.get(CAMPO_TOTAL_VALORACIONES, Number.class).longValue();
    }

    private static Document agruparValoraciones(String clave) {
        return new Document(CAMPO_ID, clave)
                .append(CAMPO_MEDIA, new Document(OPERADOR_AVG, "$" + CAMPO_PUNTUACION))
                .append(CAMPO_TOTAL_VALORACIONES, new Document(OPERADOR_SUM, 1));
    }

    private static Document proyeccionValoracion(Document campos) {
        return campos
                .append(CAMPO_MEDIA, new Document(OPERADOR_ROUND, List.of(RUTA_MEDIA, DECIMALES_MEDIA)))
                .append(CAMPO_TOTAL_VALORACIONES, 1);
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
