package esibuy.tienda.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.bson.Document;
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
import esibuy.tienda.dto.OpcionPedidoDto;
import esibuy.tienda.dto.OpcionesPedidoDto;
import esibuy.tienda.dto.PedidoRespuestaDto;
import esibuy.tienda.dto.RealizarPedidoDto;
import esibuy.tienda.model.EstadoPedido;
import esibuy.tienda.model.LineaPedido;
import esibuy.tienda.model.MetodoPagoPedido;
import esibuy.tienda.model.Pedido;
import esibuy.tienda.model.Producto;
import esibuy.tienda.repository.DatosClienteRepository;
import esibuy.tienda.repository.PedidoRepository;
import esibuy.tienda.repository.ProductoRepository;
import esibuy.tienda.repository.ValoracionRepository;

@ExtendWith(MockitoExtension.class)
class PedidoServiceTest {

    private static final ObjectId ID_CLIENTE = new ObjectId();
    private static final ObjectId ID_VENDEDOR = new ObjectId();
    private static final ObjectId ID_PRODUCTO = new ObjectId();
    private static final ObjectId ID_PEDIDO = new ObjectId();
    private static final ObjectId ID_METODO_PAGO = new ObjectId();
    private static final String ID_CLIENTE_TEXTO = ID_CLIENTE.toHexString();
    private static final String ID_PEDIDO_TEXTO = ID_PEDIDO.toHexString();
    private static final RealizarPedidoDto PETICION =
            new RealizarPedidoDto(new ObjectId().toHexString(), ID_METODO_PAGO.toHexString());

    @Mock
    private PedidoRepository pedidoRepository;

    @Mock
    private ProductoRepository productoRepository;

    @Mock
    private ValoracionRepository valoracionRepository;

    @Mock
    private ClienteService clienteService;

    @Mock
    private DatosClienteRepository datosClienteRepository;

    @Spy
    private CrearLineasPedidoService crearLineasPedidoService = new CrearLineasPedidoService();

    @InjectMocks
    private PedidoService pedidoService;

    @Test
    void obtenerOpcionesDevuelveLasDireccionesYMetodosDePagoDelCliente() {
        when(datosClienteRepository.listarDirecciones(ID_CLIENTE_TEXTO))
                .thenReturn(List.of(new OpcionPedidoDto("d1", "Calle Mayor, 1", null)));
        when(datosClienteRepository.listarMetodosPago(ID_CLIENTE_TEXTO))
                .thenReturn(List.of(new OpcionPedidoDto("m1", "Visa terminada en 4242",
                        "/imagenes/metodos-pago/visa.svg")));

        OpcionesPedidoDto opciones = pedidoService.obtenerOpciones(ID_CLIENTE_TEXTO);

        assertEquals(1, opciones.direcciones().size());
        assertEquals("/imagenes/metodos-pago/visa.svg", opciones.metodosPago().get(0).logo());
    }

    @Test
    void realizarPedidoRecalculaLosPreciosYGuardaLosDatosDeEntrega() {
        prepararPedido(crearCestaConUnaLinea());
        prepararDatosDeEntrega();
        when(clienteService.esPremium(ID_CLIENTE_TEXTO)).thenReturn(false);
        when(productoRepository.findById(ID_PRODUCTO)).thenReturn(Optional.of(crearProducto("25.00", 10)));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(invocacion -> invocacion.getArgument(0));

        PedidoRespuestaDto pedido = pedidoService.realizarPedido(ID_CLIENTE_TEXTO, ID_PEDIDO_TEXTO, PETICION);

        assertEquals(EstadoPedido.EN_PROCESO.name(), pedido.estado());
        assertEquals(new BigDecimal("50.00"), pedido.total());
        assertEquals("Madrid", pedido.direccionEnvio().get("ciudad"));
        assertEquals("Visa terminada en 4242", pedido.metodoPago());
    }

    @Test
    void realizarPedidoRechazaProductoSoloPremiumSiElClienteCanceloLaSuscripcion() {
        prepararPedido(crearCestaConUnaLinea());
        prepararDatosDeEntrega();
        when(clienteService.esPremium(ID_CLIENTE_TEXTO)).thenReturn(false);
        Producto productoPremium = crearProducto("25.00", 10);
        productoPremium.setSoloPremium(true);
        when(productoRepository.findById(ID_PRODUCTO)).thenReturn(Optional.of(productoPremium));

        ResponseStatusException excepcion = assertThrows(ResponseStatusException.class,
                () -> pedidoService.realizarPedido(ID_CLIENTE_TEXTO, ID_PEDIDO_TEXTO, PETICION));

        assertEquals(HttpStatus.FORBIDDEN, excepcion.getStatusCode());
        verify(pedidoRepository, never()).save(any(Pedido.class));
    }

    @Test
    void realizarPedidoConElPedidoVacioLanzaConflicto() {
        prepararPedido(crearCesta());

        ResponseStatusException excepcion = assertThrows(ResponseStatusException.class,
                () -> pedidoService.realizarPedido(ID_CLIENTE_TEXTO, ID_PEDIDO_TEXTO, PETICION));

        assertEquals(HttpStatus.CONFLICT, excepcion.getStatusCode());
    }

    @Test
    void realizarPedidoYaPagadoLanzaConflicto() {
        Pedido pagado = crearCestaConUnaLinea();
        pagado.marcarComoPagado();
        prepararPedido(pagado);

        ResponseStatusException excepcion = assertThrows(ResponseStatusException.class,
                () -> pedidoService.realizarPedido(ID_CLIENTE_TEXTO, ID_PEDIDO_TEXTO, PETICION));

        assertEquals(HttpStatus.CONFLICT, excepcion.getStatusCode());
    }

    @Test
    void realizarPedidoQueNoEsDelClienteLanzaNoEncontrado() {
        when(pedidoRepository.findByIdAndClienteId(ID_PEDIDO, ID_CLIENTE)).thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class,
                () -> pedidoService.realizarPedido(ID_CLIENTE_TEXTO, ID_PEDIDO_TEXTO, PETICION));
    }

    @Test
    void realizarPedidoConUnaDireccionInexistenteLanzaNoEncontrado() {
        prepararPedido(crearCestaConUnaLinea());
        when(datosClienteRepository.buscarDireccion(PETICION.direccionId(), ID_CLIENTE_TEXTO))
                .thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class,
                () -> pedidoService.realizarPedido(ID_CLIENTE_TEXTO, ID_PEDIDO_TEXTO, PETICION));
    }

    @Test
    void realizarPedidoConUnMetodoDePagoInexistenteLanzaNoEncontrado() {
        prepararPedido(crearCestaConUnaLinea());
        when(datosClienteRepository.buscarDireccion(PETICION.direccionId(), ID_CLIENTE_TEXTO))
                .thenReturn(Optional.of(new Document("ciudad", "Madrid")));
        when(datosClienteRepository.buscarMetodoPago(PETICION.metodoPagoId(), ID_CLIENTE_TEXTO))
                .thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class,
                () -> pedidoService.realizarPedido(ID_CLIENTE_TEXTO, ID_PEDIDO_TEXTO, PETICION));
    }

    @Test
    void realizarPedidoSinStockSuficienteLanzaConflictoYNoGuarda() {
        prepararPedido(crearCestaConUnaLinea());
        prepararDatosDeEntrega();
        when(clienteService.esPremium(ID_CLIENTE_TEXTO)).thenReturn(false);
        when(productoRepository.findById(ID_PRODUCTO)).thenReturn(Optional.of(crearProducto("20.00", 1)));

        ResponseStatusException excepcion = assertThrows(ResponseStatusException.class,
                () -> pedidoService.realizarPedido(ID_CLIENTE_TEXTO, ID_PEDIDO_TEXTO, PETICION));

        assertEquals(HttpStatus.CONFLICT, excepcion.getStatusCode());
        verify(pedidoRepository, never()).save(any(Pedido.class));
    }

    @Test
    void realizarPedidoConUnProductoRetiradoLanzaConflicto() {
        prepararPedido(crearCestaConUnaLinea());
        prepararDatosDeEntrega();
        when(clienteService.esPremium(ID_CLIENTE_TEXTO)).thenReturn(false);
        when(productoRepository.findById(ID_PRODUCTO)).thenReturn(Optional.empty());

        ResponseStatusException excepcion = assertThrows(ResponseStatusException.class,
                () -> pedidoService.realizarPedido(ID_CLIENTE_TEXTO, ID_PEDIDO_TEXTO, PETICION));

        assertEquals(HttpStatus.CONFLICT, excepcion.getStatusCode());
    }

    @Test
    void obtenerPedidoIncluyeElLogoDelMetodoDePago() {
        Pedido pedido = crearCestaConUnaLinea();
        pedido.establecerDatosEntrega(new Document("ciudad", "Madrid"),
                new MetodoPagoPedido(ID_METODO_PAGO, "Visa", "4242"));
        prepararPedido(pedido);
        when(datosClienteRepository.buscarLogoDeTipo("Visa"))
                .thenReturn(Optional.of("/imagenes/metodos-pago/visa.svg"));

        PedidoRespuestaDto respuesta = pedidoService.obtenerPedido(ID_CLIENTE_TEXTO, ID_PEDIDO_TEXTO);

        assertEquals("/imagenes/metodos-pago/visa.svg", respuesta.logoMetodoPago());
    }

    @Test
    void obtenerPedidoSinMetodoDePagoNoTieneLogo() {
        prepararPedido(crearCestaConUnaLinea());

        PedidoRespuestaDto respuesta = pedidoService.obtenerPedido(ID_CLIENTE_TEXTO, ID_PEDIDO_TEXTO);

        assertNull(respuesta.logoMetodoPago());
    }

    @Test
    void obtenerPedidoQueNoEsDelClienteLanzaNoEncontrado() {
        when(pedidoRepository.findByIdAndClienteId(ID_PEDIDO, ID_CLIENTE)).thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class,
                () -> pedidoService.obtenerPedido(ID_CLIENTE_TEXTO, ID_PEDIDO_TEXTO));
    }

    @Test
    void listarPedidosOcultaLaCestaSinDatosDeEntrega() {
        Pedido cesta = crearCesta();
        Pedido pagado = crearCesta();
        pagado.marcarComoPagado();
        when(pedidoRepository.findByClienteIdAndEstadoNotOrderByFechaCreacionDesc(ID_CLIENTE, EstadoPedido.EN_PROCESO))
                .thenReturn(List.of(cesta, pagado));

        List<PedidoRespuestaDto> pedidos = pedidoService.listarPedidos(ID_CLIENTE_TEXTO);

        assertEquals(1, pedidos.size());
        assertEquals(EstadoPedido.PAGADO.name(), pedidos.get(0).estado());
    }

    @Test
    void listarPedidosOcultaCestaConDatosDeEntregaMientrasNoSeCompleteElPago() {
        Pedido cestaConDireccion = crearCestaConUnaLinea();
        cestaConDireccion.establecerDatosEntrega(new Document("ciudad", "Madrid"),
                new MetodoPagoPedido(ID_METODO_PAGO, "Visa", "4242"));
        Pedido tramitado = crearPedidoConEstado(EstadoPedido.TRAMITADO);

        when(pedidoRepository.findByClienteIdAndEstadoNotOrderByFechaCreacionDesc(ID_CLIENTE, EstadoPedido.EN_PROCESO))
                .thenReturn(List.of(cestaConDireccion, tramitado));

        List<PedidoRespuestaDto> pedidos = pedidoService.listarPedidos(ID_CLIENTE_TEXTO);

        assertEquals(1, pedidos.size());
        assertEquals(EstadoPedido.TRAMITADO.name(), pedidos.get(0).estado());
    }

    @Test
    void listarPedidosDevuelveTambienLosFinalizadosYCanceladosParaElHistorial() {
        when(pedidoRepository.findByClienteIdAndEstadoNotOrderByFechaCreacionDesc(ID_CLIENTE, EstadoPedido.EN_PROCESO))
                .thenReturn(List.of(
                        crearPedidoConEstado(EstadoPedido.FINALIZADO),
                        crearPedidoConEstado(EstadoPedido.CANCELADO),
                        crearCesta()));

        List<PedidoRespuestaDto> pedidos = pedidoService.listarPedidos(ID_CLIENTE_TEXTO);

        assertEquals(2, pedidos.size());
        assertTrue(pedidos.stream().anyMatch(pedido -> pedido.estado().equals("FINALIZADO")));
        assertTrue(pedidos.stream().anyMatch(pedido -> pedido.estado().equals("CANCELADO")));
    }

    @Test
    void listarPedidoFinalizadoConservaElPrecioPremiumGuardadoEnElPedido() {
        Pedido finalizado = crearCesta();
        finalizado.establecerLinea(new LineaPedido(ID_PRODUCTO, ID_VENDEDOR, "Teclado", null,
                new BigDecimal("50.00"), new BigDecimal("20.00"), 2));
        ReflectionTestUtils.setField(finalizado, "estado", EstadoPedido.FINALIZADO);
        when(pedidoRepository.findByClienteIdAndEstadoNotOrderByFechaCreacionDesc(ID_CLIENTE, EstadoPedido.EN_PROCESO))
                .thenReturn(List.of(finalizado));

        List<PedidoRespuestaDto> pedidos = pedidoService.listarPedidos(ID_CLIENTE_TEXTO);

        assertEquals(EstadoPedido.FINALIZADO.name(), pedidos.get(0).estado());
        assertEquals(new BigDecimal("50.00"), pedidos.get(0).lineas().get(0).precioUnitario());
        assertEquals(new BigDecimal("20.00"), pedidos.get(0).lineas().get(0).descuentoAplicado());
        assertEquals(new BigDecimal("80.00"), pedidos.get(0).lineas().get(0).subtotal());
        assertEquals(new BigDecimal("80.00"), pedidos.get(0).total());
        verifyNoInteractions(clienteService);
    }

    @Test
    void listarPedidosMarcaLasLineasFinalizadasValoradasYPendientes() {
        ObjectId productoValorado = new ObjectId();
        ObjectId productoPendiente = new ObjectId();
        Pedido finalizado = crearCesta();
        finalizado.establecerLinea(new LineaPedido(productoValorado, ID_VENDEDOR, "Teclado", null,
                new BigDecimal("20.00"), BigDecimal.ZERO, 1));
        finalizado.establecerLinea(new LineaPedido(productoPendiente, ID_VENDEDOR, "Ratón", null,
                new BigDecimal("10.00"), BigDecimal.ZERO, 1));
        ReflectionTestUtils.setField(finalizado, "estado", EstadoPedido.FINALIZADO);
        when(pedidoRepository.findByClienteIdAndEstadoNotOrderByFechaCreacionDesc(ID_CLIENTE, EstadoPedido.EN_PROCESO))
                .thenReturn(List.of(finalizado));
        when(valoracionRepository.existsByClienteIdAndProductoId(ID_CLIENTE, productoValorado)).thenReturn(true);
        when(valoracionRepository.existsByClienteIdAndProductoId(ID_CLIENTE, productoPendiente)).thenReturn(false);

        List<PedidoRespuestaDto> pedidos = pedidoService.listarPedidos(ID_CLIENTE_TEXTO);

        assertEquals(Boolean.TRUE, pedidos.get(0).lineas().get(0).yaValorado());
        assertEquals(Boolean.FALSE, pedidos.get(0).lineas().get(1).yaValorado());
    }

    @Test
    void listarPedidosNoConsultaValoracionesNiIncluyeElFlagEnPedidosNoFinalizados() {
        Pedido pagado = crearPedidoConEstado(EstadoPedido.PAGADO);
        when(pedidoRepository.findByClienteIdAndEstadoNotOrderByFechaCreacionDesc(ID_CLIENTE, EstadoPedido.EN_PROCESO))
                .thenReturn(List.of(pagado));

        List<PedidoRespuestaDto> pedidos = pedidoService.listarPedidos(ID_CLIENTE_TEXTO);

        assertNull(pedidos.get(0).lineas().get(0).yaValorado());
        verify(valoracionRepository, never()).existsByClienteIdAndProductoId(any(), any());
    }

    @Test
    void listarPedidosSinPedidosDevuelveUnaListaVacia() {
        when(pedidoRepository.findByClienteIdAndEstadoNotOrderByFechaCreacionDesc(ID_CLIENTE, EstadoPedido.EN_PROCESO))
                .thenReturn(List.of());

        assertTrue(pedidoService.listarPedidos(ID_CLIENTE_TEXTO).isEmpty());
    }

    private void prepararPedido(Pedido pedido) {
        when(pedidoRepository.findByIdAndClienteId(ID_PEDIDO, ID_CLIENTE)).thenReturn(Optional.of(pedido));
    }

    private void prepararDatosDeEntrega() {
        when(datosClienteRepository.buscarDireccion(PETICION.direccionId(), ID_CLIENTE_TEXTO))
                .thenReturn(Optional.of(new Document("ciudad", "Madrid")));
        when(datosClienteRepository.buscarMetodoPago(PETICION.metodoPagoId(), ID_CLIENTE_TEXTO))
                .thenReturn(Optional.of(new MetodoPagoPedido(ID_METODO_PAGO, "Visa", "4242")));
    }

    private Pedido crearCesta() {
        Pedido cesta = Pedido.nuevaCesta(ID_CLIENTE, ID_VENDEDOR);
        ReflectionTestUtils.setField(cesta, "id", ID_PEDIDO);

        return cesta;
    }

    private Pedido crearCestaConUnaLinea() {
        Pedido cesta = crearCesta();
        cesta.establecerLinea(new LineaPedido(ID_PRODUCTO, ID_VENDEDOR, "Teclado", null,
                new BigDecimal("20.00"), BigDecimal.ZERO, 2));

        return cesta;
    }

    private Pedido crearPedidoConEstado(EstadoPedido estado) {
        Pedido pedido = crearCestaConUnaLinea();
        pedido.establecerDatosEntrega(new Document("ciudad", "Madrid"),
                new MetodoPagoPedido(ID_METODO_PAGO, "Visa", "4242"));
        ReflectionTestUtils.setField(pedido, "estado", estado);

        return pedido;
    }

    private Producto crearProducto(String precio, int stock) {
        Producto producto = new Producto();
        producto.setId(ID_PRODUCTO);
        producto.setVendedorId(ID_VENDEDOR);
        producto.setNombre("Teclado");
        producto.setPrecio(new BigDecimal(precio));
        producto.setDescuento(BigDecimal.ZERO);
        producto.setDescuentoPremium(BigDecimal.ZERO);
        producto.setStock(stock);
        producto.setDisponible(true);

        return producto;
    }
}