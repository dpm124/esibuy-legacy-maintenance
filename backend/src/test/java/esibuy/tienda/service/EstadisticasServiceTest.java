package esibuy.tienda.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationResults;

import esibuy.tienda.dto.EstadisticaProductoDto;
import esibuy.tienda.dto.ProductoValoradoDto;
import esibuy.tienda.dto.VendedorValoradoDto;
import esibuy.tienda.model.EstadoPedido;
import esibuy.tienda.model.LineaPedido;
import esibuy.tienda.model.Pedido;
import esibuy.tienda.model.Producto;
import esibuy.tienda.repository.PedidoRepository;
import esibuy.tienda.repository.ProductoRepository;

@ExtendWith(MockitoExtension.class)
class EstadisticasServiceTest {

    private static final ObjectId ID_VENDEDOR = new ObjectId();
    private static final String ID_VENDEDOR_TEXTO = ID_VENDEDOR.toHexString();

    @Mock
    private PedidoRepository pedidoRepository;

    @Mock
    private ProductoRepository productoRepository;

    @Mock
    private MongoTemplate mongoTemplate;

    @InjectMocks
    private EstadisticasService estadisticasService;

    @Test
    void obtenerMasVendidosLimitaADiezYOrdenaLosEmpatesPorNombre() {
        List<Producto> productos = crearProductos(12);
        List<LineaPedido> lineas = new ArrayList<>();
        for (int indice = 1; indice < productos.size(); indice++) {
            lineas.add(crearLinea(productos.get(indice), 1,
                    new BigDecimal("10.00"), BigDecimal.ZERO));
        }
        prepararDatos(productos, lineas);

        List<EstadisticaProductoDto> ranking = estadisticasService.obtenerMasVendidos(ID_VENDEDOR_TEXTO);

        assertEquals(10, ranking.size());
        assertEquals("Producto 01", ranking.get(0).nombre());
        assertEquals("Producto 10", ranking.get(9).nombre());
    }

    @Test
    void obtenerMenosVendidosIncluyeProductosSinVentasYDesactivados() {
        List<Producto> productos = crearProductos(12);
        productos.get(0).setDisponible(false);
        prepararDatos(productos, List.of(
                crearLinea(productos.get(10), 1, new BigDecimal("10.00"), BigDecimal.ZERO),
                crearLinea(productos.get(11), 2, new BigDecimal("10.00"), BigDecimal.ZERO)));

        List<EstadisticaProductoDto> ranking = estadisticasService.obtenerMenosVendidos(ID_VENDEDOR_TEXTO);

        assertEquals(10, ranking.size());
        assertEquals("Producto 00", ranking.get(0).nombre());
        assertEquals(0, ranking.get(0).unidadesVendidas());
        assertEquals("Producto 09", ranking.get(9).nombre());
    }

    @Test
    void importeUsaElPrecioYDescuentoGuardadosEnLaLineaDePedido() {
        Producto producto = crearProducto("Producto", new ObjectId());
        producto.setPrecio(new BigDecimal("500.00"));
        prepararDatos(List.of(producto),
                List.of(crearLinea(producto, 3, new BigDecimal("19.99"), new BigDecimal("15"))));

        EstadisticaProductoDto estadistica = estadisticasService
                .obtenerMasVendidos(ID_VENDEDOR_TEXTO)
                .get(0);

        assertEquals(3, estadistica.unidadesVendidas());
        assertEquals(5097L, estadistica.importeTotalCentimos());
    }

    @Test
    void lasConsultasYLineasDePedidosNoIncluyenProductosDeOtroVendedor() {
        ObjectId idOtroVendedor = new ObjectId();
        Producto productoPropio = crearProducto("Propio", new ObjectId());
        Producto productoAjeno = new Producto();
        productoAjeno.setId(new ObjectId());
        productoAjeno.setNombre("Ajeno");
        productoAjeno.setVendedorId(idOtroVendedor);
        prepararDatos(List.of(productoPropio), List.of(
                crearLinea(productoPropio, 2, new BigDecimal("10.00"), BigDecimal.ZERO),
                new LineaPedido(productoAjeno.getId(), idOtroVendedor, "Ajeno", null,
                        new BigDecimal("100.00"), BigDecimal.ZERO, 9)));

        List<EstadisticaProductoDto> ranking = estadisticasService.obtenerMasVendidos(ID_VENDEDOR_TEXTO);

        assertEquals(1, ranking.size());
        assertEquals(productoPropio.getId().toHexString(), ranking.get(0).productoId());
        assertEquals(2000L, ranking.get(0).importeTotalCentimos());
        verify(productoRepository).findByVendedorId(ID_VENDEDOR);
        verify(pedidoRepository).findByVendedorIdAndEstadoIn(ID_VENDEDOR,
                List.of(EstadoPedido.PAGADO, EstadoPedido.TRAMITADO, EstadoPedido.FINALIZADO));
    }

    @Test
    void ventasDePedidosPagadosTramitadosYFinalizadosSeAgreganAlRanking() {
        Producto producto = crearProducto("Producto", new ObjectId());
        List<Pedido> pedidos = List.of(
                crearPedido(List.of(crearLinea(producto, 1, new BigDecimal("10.00"), BigDecimal.ZERO))),
                crearPedido(List.of(crearLinea(producto, 2, new BigDecimal("10.00"), BigDecimal.ZERO))),
                crearPedido(List.of(crearLinea(producto, 3, new BigDecimal("10.00"), BigDecimal.ZERO))));
        when(productoRepository.findByVendedorId(ID_VENDEDOR)).thenReturn(List.of(producto));
        when(pedidoRepository.findByVendedorIdAndEstadoIn(ID_VENDEDOR,
                List.of(EstadoPedido.PAGADO, EstadoPedido.TRAMITADO, EstadoPedido.FINALIZADO)))
                .thenReturn(pedidos);

        EstadisticaProductoDto estadistica = estadisticasService
                .obtenerMasVendidos(ID_VENDEDOR_TEXTO)
                .get(0);

        assertEquals(6, estadistica.unidadesVendidas());
        assertEquals(6000L, estadistica.importeTotalCentimos());
    }

    @Test
    void rankingGlobalAgregaEnMongoPedidosConfirmadosYLimitaLosResultadosSinDesempateAlfabetico() {
        Document resultado = new Document("productoId", new ObjectId().toHexString())
                .append("nombre", "Teclado")
                .append("imagen", "teclado.jpg")
                .append("unidadesVendidas", 12)
                .append("importeTotalCentimos", 12000L);
        when(mongoTemplate.aggregate(any(Aggregation.class), eq("pedidos"), eq(Document.class)))
                .thenReturn(new AggregationResults<>(List.of(resultado), new Document()));

        List<EstadisticaProductoDto> ranking = estadisticasService.obtenerMasVendidosGlobales();

        assertEquals(1, ranking.size());
        assertEquals("Teclado", ranking.get(0).nombre());
        assertEquals(12, ranking.get(0).unidadesVendidas());
        assertEquals(12000L, ranking.get(0).importeTotalCentimos());
        ArgumentCaptor<Aggregation> agregacionCaptor = ArgumentCaptor.forClass(Aggregation.class);
        verify(mongoTemplate).aggregate(agregacionCaptor.capture(), eq("pedidos"), eq(Document.class));
        List<Document> etapas = agregacionCaptor.getValue().toPipeline(Aggregation.DEFAULT_CONTEXT);
        Document filtro = etapas.get(0).get("$match", Document.class);
        Document estados = filtro.get("estado", Document.class);
        assertEquals(List.of("PAGADO", "TRAMITADO", "FINALIZADO"), estados.get("$in"));
        assertEquals(Set.of("estado"), filtro.keySet());
        assertEquals(new Document("unidadesVendidas", -1), etapas.get(3).get("$sort"));
        assertEquals(10, etapas.get(4).get("$limit"));
        assertEquals(1, etapas.get(3).get("$sort", Document.class).size());
    }

    @Test
    void rankingGlobalMejorValoradosOrdenaPorMediaExactaLimitaADiezYDevuelveElTotal() {
        Document resultado = new Document("id", new ObjectId().toHexString())
                .append("nombre", "Teclado")
                .append("imagen", "teclado.jpg")
                .append("media", 4.7)
                .append("total", 3L);
        when(mongoTemplate.aggregate(any(Aggregation.class), eq("valoraciones"), eq(Document.class)))
                .thenReturn(new AggregationResults<>(List.of(resultado), new Document()));

        List<ProductoValoradoDto> ranking = estadisticasService.obtenerMejorValoradosGlobales();

        assertEquals(1, ranking.size());
        assertEquals("Teclado", ranking.get(0).nombre());
        assertEquals(4.7, ranking.get(0).media());
        assertEquals(3L, ranking.get(0).total());

        ArgumentCaptor<Aggregation> agregacionCaptor = ArgumentCaptor.forClass(Aggregation.class);
        verify(mongoTemplate).aggregate(agregacionCaptor.capture(), eq("valoraciones"), eq(Document.class));
        List<Document> etapas = agregacionCaptor.getValue().toPipeline(Aggregation.DEFAULT_CONTEXT);
        Document grupo = etapas.get(0).get("$group", Document.class);
        assertEquals("$productoId", grupo.get("_id"));
        assertEquals(new Document("$avg", "$puntuacion"), grupo.get("media"));
        assertEquals(new Document("$sum", 1), grupo.get("total"));
        assertEquals("productos", etapas.get(1).get("$lookup", Document.class).get("from"));
        assertEquals("$producto", etapas.get(2).get("$unwind"));
        assertEquals(new Document("media", -1), etapas.get(3).get("$sort"));
        assertEquals(1, etapas.get(3).get("$sort", Document.class).size());
        assertEquals(10, etapas.get(4).get("$limit"));
        assertEquals(new Document("$round", List.of("$media", 1)),
                etapas.get(5).get("$project", Document.class).get("media"));
    }

    @Test
    void rankingGlobalVendedoresAgregaValoracionesOriginalesExcluyeCuentasInactivasYLimitaADiez() {
        Document resultado = new Document("id", ID_VENDEDOR_TEXTO)
                .append("nombreComercial", "Tienda")
                .append("media", 4.5)
                .append("total", 4L);
        when(mongoTemplate.aggregate(any(Aggregation.class), eq("valoraciones"), eq(Document.class)))
                .thenReturn(new AggregationResults<>(List.of(resultado), new Document()));

        List<VendedorValoradoDto> ranking = estadisticasService.obtenerVendedoresMejorValoradosGlobales();

        assertEquals(1, ranking.size());
        assertEquals(ID_VENDEDOR_TEXTO, ranking.get(0).id());
        assertEquals("Tienda", ranking.get(0).nombreComercial());
        assertEquals(4.5, ranking.get(0).media());
        assertEquals(4L, ranking.get(0).total());

        ArgumentCaptor<Aggregation> agregacionCaptor = ArgumentCaptor.forClass(Aggregation.class);
        verify(mongoTemplate).aggregate(agregacionCaptor.capture(), eq("valoraciones"), eq(Document.class));
        List<Document> etapas = agregacionCaptor.getValue().toPipeline(Aggregation.DEFAULT_CONTEXT);
        assertEquals("productos", etapas.get(0).get("$lookup", Document.class).get("from"));
        assertEquals("vendedores", etapas.get(3).get("$lookup", Document.class).get("from"));
        assertEquals("usuarios", etapas.get(5).get("$lookup", Document.class).get("from"));
        assertEquals("producto.vendedorId", etapas.get(5).get("$lookup", Document.class).get("localField"));
        assertEquals("_id", etapas.get(5).get("$lookup", Document.class).get("foreignField"));
        assertEquals(new Document("usuario.rol", "VENDEDOR")
                        .append("usuario.estado", "ACTIVO"),
                etapas.get(7).get("$match"));
        Document grupo = etapas.get(8).get("$group", Document.class);
        assertEquals("$producto.vendedorId", grupo.get("_id"));
        assertEquals(new Document("$avg", "$puntuacion"), grupo.get("media"));
        assertEquals(new Document("$sum", 1), grupo.get("total"));
        assertEquals(new Document("media", -1), etapas.get(9).get("$sort"));
        assertEquals(10, etapas.get(10).get("$limit"));
        assertEquals(new Document("$round", List.of("$media", 1)),
                etapas.get(11).get("$project", Document.class).get("media"));
    }

    @Test
    void rankingGlobalVendedoresSinValoracionesDevuelveListaVacia() {
        when(mongoTemplate.aggregate(any(Aggregation.class), eq("valoraciones"), eq(Document.class)))
                .thenReturn(new AggregationResults<>(List.of(), new Document()));

        assertEquals(List.of(), estadisticasService.obtenerVendedoresMejorValoradosGlobales());
    }

    private void prepararDatos(List<Producto> productos, List<LineaPedido> lineas) {
        Pedido pedido = crearPedido(lineas);
        when(productoRepository.findByVendedorId(ID_VENDEDOR)).thenReturn(productos);
        when(pedidoRepository.findByVendedorIdAndEstadoIn(ID_VENDEDOR,
                List.of(EstadoPedido.PAGADO, EstadoPedido.TRAMITADO, EstadoPedido.FINALIZADO)))
                .thenReturn(List.of(pedido));
    }

    private List<Producto> crearProductos(int cantidad) {
        List<Producto> productos = new ArrayList<>();
        for (int indice = 0; indice < cantidad; indice++) {
            productos.add(crearProducto(String.format("Producto %02d", indice), new ObjectId()));
        }
        return productos;
    }

    private Producto crearProducto(String nombre, ObjectId id) {
        Producto producto = new Producto();
        producto.setId(id);
        producto.setNombre(nombre);
        producto.setImagen("imagen.jpg");
        producto.setVendedorId(ID_VENDEDOR);
        return producto;
    }

    private LineaPedido crearLinea(
            Producto producto, int cantidad, BigDecimal precio, BigDecimal descuento) {
        return new LineaPedido(
                producto.getId(), ID_VENDEDOR, producto.getNombre(), producto.getImagen(),
                precio, descuento, cantidad);
    }

    private Pedido crearPedido(List<LineaPedido> lineas) {
        Pedido pedido = mock(Pedido.class);
        when(pedido.getLineas()).thenReturn(lineas);
        return pedido;
    }
}
