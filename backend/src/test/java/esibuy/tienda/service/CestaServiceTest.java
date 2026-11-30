package esibuy.tienda.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import esibuy.exception.RecursoNoEncontradoException;
import esibuy.identidad.service.ClienteService;
import esibuy.tienda.dto.AnadirProductoDto;
import esibuy.tienda.dto.CestaRespuestaDto;
import esibuy.tienda.model.EstadoPedido;
import esibuy.tienda.model.LineaPedido;
import esibuy.tienda.model.Pedido;
import esibuy.tienda.model.Producto;
import esibuy.tienda.repository.PedidoRepository;
import esibuy.tienda.repository.ProductoRepository;
import esibuy.tienda.repository.TiendaRepository;

@ExtendWith(MockitoExtension.class)
class CestaServiceTest {

    private static final ObjectId ID_CLIENTE = new ObjectId();
    private static final ObjectId ID_VENDEDOR = new ObjectId();
    private static final ObjectId ID_OTRO_VENDEDOR = new ObjectId();
    private static final ObjectId ID_PRODUCTO = new ObjectId();
    private static final String ID_CLIENTE_TEXTO = ID_CLIENTE.toHexString();
    private static final String ID_PRODUCTO_TEXTO = ID_PRODUCTO.toHexString();
    private static final String NOMBRE_TIENDA = "TechStore";

    @Mock
    private PedidoRepository pedidoRepository;

    @Mock
    private ProductoRepository productoRepository;

    @Mock
    private ClienteService clienteService;

    @Mock
    private TiendaRepository tiendaRepository;

    @Spy
    private CrearLineasPedidoService crearLineasPedidoService = new CrearLineasPedidoService();

    @InjectMocks
    private CestaService cestaService;

    @Test
    void obtenerCestaSinCestasAbiertasDevuelveCestaVacia() {
        when(pedidoRepository.findByClienteIdAndEstado(ID_CLIENTE, EstadoPedido.EN_PROCESO)).thenReturn(List.of());

        CestaRespuestaDto cesta = cestaService.obtenerCesta(ID_CLIENTE_TEXTO);

        assertTrue(cesta.tiendas().isEmpty());
        assertEquals(0, cesta.numeroArticulos());
    }

    @Test
    void anadirProductoNuevoCreaLaCestaDeSuTiendaConSuDescuento() {
        prepararProducto(ID_VENDEDOR, "20.00", "10", "20", 10, true);
        prepararGuardadoDeCestaNueva(ID_VENDEDOR);
        when(clienteService.esPremium(ID_CLIENTE_TEXTO)).thenReturn(false);

        CestaRespuestaDto cesta = cestaService.anadirProducto(ID_CLIENTE_TEXTO,
                new AnadirProductoDto(ID_PRODUCTO_TEXTO, 2));

        assertEquals(1, cesta.tiendas().size());
        assertEquals(NOMBRE_TIENDA, cesta.tiendas().get(0).nombreTienda());
        assertEquals(new BigDecimal("36.00"), cesta.tiendas().get(0).total());
        assertEquals(2, cesta.numeroArticulos());
    }

    @Test
    void anadirProductoYaExistenteAumentaLaCantidad() {
        prepararProducto(ID_VENDEDOR, "20.00", "0", "0", 10, true);
        Pedido existente = crearCestaConLinea(ID_VENDEDOR, ID_PRODUCTO, 2);
        when(pedidoRepository.findByClienteIdAndVendedorIdAndEstado(ID_CLIENTE, ID_VENDEDOR, EstadoPedido.EN_PROCESO))
                .thenReturn(Optional.of(existente));
        when(pedidoRepository.findByClienteIdAndEstado(ID_CLIENTE, EstadoPedido.EN_PROCESO))
                .thenReturn(List.of(existente));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(invocacion -> invocacion.getArgument(0));
        when(tiendaRepository.obtenerNombresComerciales(any())).thenReturn(Map.of(ID_VENDEDOR, NOMBRE_TIENDA));
        when(clienteService.esPremium(ID_CLIENTE_TEXTO)).thenReturn(false);

        CestaRespuestaDto cesta = cestaService.anadirProducto(ID_CLIENTE_TEXTO,
                new AnadirProductoDto(ID_PRODUCTO_TEXTO, 3));

        assertEquals(1, cesta.tiendas().get(0).lineas().size());
        assertEquals(5, cesta.tiendas().get(0).lineas().get(0).cantidad());
        assertEquals(new BigDecimal("100.00"), cesta.tiendas().get(0).total());
    }

    @Test
    void elClientePremiumPuedeAnadirProductoExclusivoYAcumulaSuDescuento() {
        Producto producto = crearProductoConDescuentos("100.00", "10", "20");
        producto.setSoloPremium(true);
        when(productoRepository.findById(ID_PRODUCTO)).thenReturn(Optional.of(producto));
        when(productoRepository.findAllById(List.of(ID_PRODUCTO))).thenReturn(List.of(producto));
        prepararGuardadoDeCestaNueva(ID_VENDEDOR);
        when(clienteService.esPremium(ID_CLIENTE_TEXTO)).thenReturn(true);

        CestaRespuestaDto cesta = cestaService.anadirProducto(ID_CLIENTE_TEXTO,
                new AnadirProductoDto(ID_PRODUCTO_TEXTO, 1));

        assertFalse(cesta.tiendas().get(0).lineas().get(0).bloqueadoPorPremium());
        assertEquals(new BigDecimal("30"), cesta.tiendas().get(0).lineas().get(0).descuentoAplicado());
        assertEquals(new BigDecimal("70.00"), cesta.tiendas().get(0).total());
    }

    @Test
    void anadirProductoExclusivoRechazaAlClienteNormal() {
        Producto producto = crearProductoConDescuentos("100.00", "10", "20");
        producto.setSoloPremium(true);
        when(productoRepository.findById(ID_PRODUCTO)).thenReturn(Optional.of(producto));
        when(clienteService.esPremium(ID_CLIENTE_TEXTO)).thenReturn(false);

        ResponseStatusException excepcion = assertThrows(ResponseStatusException.class,
                () -> cestaService.anadirProducto(ID_CLIENTE_TEXTO,
                        new AnadirProductoDto(ID_PRODUCTO_TEXTO, 1)));

        assertEquals(HttpStatus.FORBIDDEN, excepcion.getStatusCode());
        verify(pedidoRepository, never()).save(any(Pedido.class));
    }

    @Test
    void obtenerCestaAlSuscribirseActualizaElDescuentoPremiumDeUnaCestaAbierta() {
        Pedido cestaAbierta = crearCestaConLinea(ID_VENDEDOR, ID_PRODUCTO, 1);
        cestaAbierta.establecerLinea(new LineaPedido(ID_PRODUCTO, ID_VENDEDOR, "Teclado", null,
                new BigDecimal("100.00"), new BigDecimal("10"), 1));
        Producto producto = crearProductoConDescuentos("100.00", "10", "20");
        when(pedidoRepository.findByClienteIdAndEstado(ID_CLIENTE, EstadoPedido.EN_PROCESO))
                .thenReturn(List.of(cestaAbierta));
        when(productoRepository.findAllById(List.of(ID_PRODUCTO))).thenReturn(List.of(producto));
        when(clienteService.esPremium(ID_CLIENTE_TEXTO)).thenReturn(true);
        when(tiendaRepository.obtenerNombresComerciales(any())).thenReturn(Map.of(ID_VENDEDOR, NOMBRE_TIENDA));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(invocacion -> invocacion.getArgument(0));

        CestaRespuestaDto cesta = cestaService.obtenerCesta(ID_CLIENTE_TEXTO);

        assertEquals(new BigDecimal("30"), cesta.tiendas().get(0).lineas().get(0).descuentoAplicado());
        assertEquals(new BigDecimal("70.00"), cesta.tiendas().get(0).total());
        assertEquals(new BigDecimal("30"), cestaAbierta.getLineas().get(0).getDescuentoAplicado());
        verify(pedidoRepository).save(cestaAbierta);
    }

    @Test
    void obtenerCestaAlCancelarPremiumRetiraElDescuentoPremiumDeUnaCestaAbierta() {
        Pedido cestaAbierta = crearCestaConLinea(ID_VENDEDOR, ID_PRODUCTO, 1);
        cestaAbierta.establecerLinea(new LineaPedido(ID_PRODUCTO, ID_VENDEDOR, "Teclado", null,
                new BigDecimal("100.00"), new BigDecimal("30"), 1));
        Producto producto = crearProductoConDescuentos("100.00", "10", "20");
        when(pedidoRepository.findByClienteIdAndEstado(ID_CLIENTE, EstadoPedido.EN_PROCESO))
                .thenReturn(List.of(cestaAbierta));
        when(productoRepository.findAllById(List.of(ID_PRODUCTO))).thenReturn(List.of(producto));
        when(clienteService.esPremium(ID_CLIENTE_TEXTO)).thenReturn(false);
        producto.setSoloPremium(true);
        when(tiendaRepository.obtenerNombresComerciales(any())).thenReturn(Map.of(ID_VENDEDOR, NOMBRE_TIENDA));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(invocacion -> invocacion.getArgument(0));

        CestaRespuestaDto cesta = cestaService.obtenerCesta(ID_CLIENTE_TEXTO);

        assertTrue(cesta.tiendas().get(0).lineas().get(0).bloqueadoPorPremium());
        assertEquals(new BigDecimal("10"), cesta.tiendas().get(0).lineas().get(0).descuentoAplicado());
        assertEquals(new BigDecimal("90.00"), cesta.tiendas().get(0).total());
        assertEquals(new BigDecimal("10"), cestaAbierta.getLineas().get(0).getDescuentoAplicado());
        verify(pedidoRepository).save(cestaAbierta);
    }

    @Test
    void anadirProductoDeOtraTiendaCreaOtraCestaSinMezclarlas() {
        prepararProducto(ID_OTRO_VENDEDOR, "10.00", "0", "0", 5, true);
        Pedido cestaDeLaPrimeraTienda = crearCestaConLinea(ID_VENDEDOR, new ObjectId(), 1);
        AtomicReference<Pedido> guardada = new AtomicReference<>();
        when(pedidoRepository.findByClienteIdAndVendedorIdAndEstado(ID_CLIENTE, ID_OTRO_VENDEDOR, EstadoPedido.EN_PROCESO))
                .thenReturn(Optional.empty());
        when(pedidoRepository.save(any(Pedido.class)))
                .thenAnswer(invocacion -> registrar(guardada, invocacion.getArgument(0)));
        when(pedidoRepository.findByClienteIdAndEstado(ID_CLIENTE, EstadoPedido.EN_PROCESO))
                .thenAnswer(invocacion -> List.of(cestaDeLaPrimeraTienda, guardada.get()));
        when(tiendaRepository.obtenerNombresComerciales(any()))
                .thenReturn(Map.of(ID_VENDEDOR, "Tienda A", ID_OTRO_VENDEDOR, "Tienda B"));
        when(clienteService.esPremium(ID_CLIENTE_TEXTO)).thenReturn(false);

        CestaRespuestaDto cesta = cestaService.anadirProducto(ID_CLIENTE_TEXTO,
                new AnadirProductoDto(ID_PRODUCTO_TEXTO, 1));

        assertEquals(2, cesta.tiendas().size());
        assertEquals(2, cesta.numeroArticulos());
    }

    @Test
    void anadirMasCantidadQueElStockLanzaConflicto() {
        prepararProducto(ID_VENDEDOR, "20.00", "0", "0", 3, true);
        when(pedidoRepository.findByClienteIdAndVendedorIdAndEstado(ID_CLIENTE, ID_VENDEDOR, EstadoPedido.EN_PROCESO))
                .thenReturn(Optional.empty());
        AnadirProductoDto peticion = new AnadirProductoDto(ID_PRODUCTO_TEXTO, 4);

        ResponseStatusException excepcion = assertThrows(ResponseStatusException.class,
                () -> cestaService.anadirProducto(ID_CLIENTE_TEXTO, peticion));

        assertEquals(HttpStatus.CONFLICT, excepcion.getStatusCode());
        verify(pedidoRepository, never()).save(any(Pedido.class));
    }

    @Test
    void anadirUnProductoNoDisponibleLanzaConflicto() {
        prepararProducto(ID_VENDEDOR, "20.00", "0", "0", 10, false);
        AnadirProductoDto peticion = new AnadirProductoDto(ID_PRODUCTO_TEXTO, 1);

        ResponseStatusException excepcion = assertThrows(ResponseStatusException.class,
                () -> cestaService.anadirProducto(ID_CLIENTE_TEXTO, peticion));

        assertEquals(HttpStatus.CONFLICT, excepcion.getStatusCode());
    }

    @Test
    void anadirUnProductoQueNoExisteLanzaNoEncontrado() {
        when(productoRepository.findById(ID_PRODUCTO)).thenReturn(Optional.empty());
        AnadirProductoDto peticion = new AnadirProductoDto(ID_PRODUCTO_TEXTO, 1);

        assertThrows(RecursoNoEncontradoException.class,
                () -> cestaService.anadirProducto(ID_CLIENTE_TEXTO, peticion));
    }

    @Test
    void modificarLaCantidadDeUnProductoQueNoEstaEnLaCestaLanzaNoEncontrado() {
        when(pedidoRepository.findByClienteIdAndEstado(ID_CLIENTE, EstadoPedido.EN_PROCESO)).thenReturn(List.of());

        assertThrows(RecursoNoEncontradoException.class,
                () -> cestaService.modificarCantidad(ID_CLIENTE_TEXTO, ID_PRODUCTO_TEXTO, 3));
    }

    @Test
    void modificarLaCantidadActualizaLaLineaDeSuTienda() {
        prepararProducto(ID_VENDEDOR, "20.00", "0", "0", 10, true);
        Pedido existente = crearCestaConLinea(ID_VENDEDOR, ID_PRODUCTO, 2);
        when(pedidoRepository.findByClienteIdAndEstado(ID_CLIENTE, EstadoPedido.EN_PROCESO))
                .thenReturn(List.of(existente));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(invocacion -> invocacion.getArgument(0));
        when(tiendaRepository.obtenerNombresComerciales(any())).thenReturn(Map.of(ID_VENDEDOR, NOMBRE_TIENDA));
        when(clienteService.esPremium(ID_CLIENTE_TEXTO)).thenReturn(false);

        CestaRespuestaDto cesta = cestaService.modificarCantidad(ID_CLIENTE_TEXTO, ID_PRODUCTO_TEXTO, 4);

        assertEquals(4, cesta.tiendas().get(0).lineas().get(0).cantidad());
        assertEquals(new BigDecimal("80.00"), cesta.tiendas().get(0).total());
    }

    @Test
    void modificarCantidadDeProductoExclusivoRechazaAlClienteNormal() {
        Pedido cestaAbierta = crearCestaConLinea(ID_VENDEDOR, ID_PRODUCTO, 1);
        Producto producto = crearProductoConDescuentos("100.00", "10", "20");
        producto.setSoloPremium(true);
        when(pedidoRepository.findByClienteIdAndEstado(ID_CLIENTE, EstadoPedido.EN_PROCESO))
                .thenReturn(List.of(cestaAbierta));
        when(productoRepository.findById(ID_PRODUCTO)).thenReturn(Optional.of(producto));
        when(clienteService.esPremium(ID_CLIENTE_TEXTO)).thenReturn(false);

        ResponseStatusException excepcion = assertThrows(ResponseStatusException.class,
                () -> cestaService.modificarCantidad(ID_CLIENTE_TEXTO, ID_PRODUCTO_TEXTO, 2));

        assertEquals(HttpStatus.FORBIDDEN, excepcion.getStatusCode());
        verify(pedidoRepository, never()).save(any(Pedido.class));
    }

    @Test
    void eliminarUnProductoQuedandoOtrosGuardaLaCesta() {
        Pedido cesta = crearCestaConLinea(ID_VENDEDOR, ID_PRODUCTO, 2);
        cesta.establecerLinea(new LineaPedido(new ObjectId(), ID_VENDEDOR, "Otro", null,
                new BigDecimal("10.00"), BigDecimal.ZERO, 1));
        when(pedidoRepository.findByClienteIdAndEstado(ID_CLIENTE, EstadoPedido.EN_PROCESO))
                .thenReturn(List.of(cesta));
        when(tiendaRepository.obtenerNombresComerciales(any())).thenReturn(Map.of(ID_VENDEDOR, NOMBRE_TIENDA));

        cestaService.eliminarProducto(ID_CLIENTE_TEXTO, ID_PRODUCTO_TEXTO);

        verify(pedidoRepository).save(cesta);
        verify(pedidoRepository, never()).delete(any(Pedido.class));
    }

    @Test
    void eliminarElUltimoProductoBorraLaCesta() {
        Pedido cesta = crearCestaConLinea(ID_VENDEDOR, ID_PRODUCTO, 2);
        when(pedidoRepository.findByClienteIdAndEstado(ID_CLIENTE, EstadoPedido.EN_PROCESO))
                .thenReturn(List.of(cesta), List.of());

        CestaRespuestaDto respuesta = cestaService.eliminarProducto(ID_CLIENTE_TEXTO, ID_PRODUCTO_TEXTO);

        assertTrue(respuesta.tiendas().isEmpty());
        verify(pedidoRepository).delete(cesta);
        verify(pedidoRepository, never()).save(any(Pedido.class));
    }

    private void prepararProducto(ObjectId vendedorId, String precio, String descuento,
            String descuentoPremium, int stock, boolean disponible) {
        Producto producto = crearProductoConDescuentos(precio, descuento, descuentoPremium);
        producto.setVendedorId(vendedorId);
        producto.setStock(stock);
        producto.setDisponible(disponible);
        when(productoRepository.findById(ID_PRODUCTO)).thenReturn(Optional.of(producto));
    }

    private Producto crearProductoConDescuentos(String precio, String descuento, String descuentoPremium) {
        Producto producto = new Producto();
        producto.setId(ID_PRODUCTO);
        producto.setVendedorId(ID_VENDEDOR);
        producto.setNombre("Teclado");
        producto.setPrecio(new BigDecimal(precio));
        producto.setDescuento(new BigDecimal(descuento));
        producto.setDescuentoPremium(new BigDecimal(descuentoPremium));
        producto.setStock(10);
        producto.setDisponible(true);

        return producto;
    }

    private void prepararGuardadoDeCestaNueva(ObjectId vendedorId) {
        AtomicReference<Pedido> guardada = new AtomicReference<>();
        when(pedidoRepository.findByClienteIdAndVendedorIdAndEstado(ID_CLIENTE, vendedorId, EstadoPedido.EN_PROCESO))
                .thenReturn(Optional.empty());
        when(pedidoRepository.save(any(Pedido.class)))
                .thenAnswer(invocacion -> registrar(guardada, invocacion.getArgument(0)));
        when(pedidoRepository.findByClienteIdAndEstado(ID_CLIENTE, EstadoPedido.EN_PROCESO))
                .thenAnswer(invocacion -> List.of(guardada.get()));
        when(tiendaRepository.obtenerNombresComerciales(any())).thenReturn(Map.of(vendedorId, NOMBRE_TIENDA));
    }

    private Pedido registrar(AtomicReference<Pedido> guardada, Pedido pedido) {
        if (pedido.getId() == null) {
            ReflectionTestUtils.setField(pedido, "id", new ObjectId());
        }
        guardada.set(pedido);

        return pedido;
    }

    private Pedido crearCestaConLinea(ObjectId vendedorId, ObjectId productoId, int cantidad) {
        Pedido cesta = Pedido.nuevaCesta(ID_CLIENTE, vendedorId);
        ReflectionTestUtils.setField(cesta, "id", new ObjectId());
        cesta.establecerLinea(new LineaPedido(productoId, vendedorId, "Teclado", null,
                new BigDecimal("20.00"), BigDecimal.ZERO, cantidad));

        return cesta;
    }
}