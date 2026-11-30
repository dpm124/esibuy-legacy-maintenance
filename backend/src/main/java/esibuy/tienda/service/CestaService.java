package esibuy.tienda.service;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.bson.types.ObjectId;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import esibuy.exception.RecursoNoEncontradoException;
import esibuy.identidad.service.ClienteService;
import esibuy.tienda.dto.AnadirProductoDto;
import esibuy.tienda.dto.CestaRespuestaDto;
import esibuy.tienda.mapper.CestaMapper;
import esibuy.tienda.mapper.ConversorObjectId;
import esibuy.tienda.model.EstadoPedido;
import esibuy.tienda.model.LineaPedido;
import esibuy.tienda.model.Pedido;
import esibuy.tienda.model.Producto;
import esibuy.tienda.repository.PedidoRepository;
import esibuy.tienda.repository.ProductoRepository;
import esibuy.tienda.repository.TiendaRepository;

/*
Gestiona las cestas del cliente (HU-39): una por tienda, porque un pedido solo puede llevar productos
de un mismo vendedor. Cada cesta es el pedido EN_PROCESO de ese cliente con ese vendedor. Permite
añadir productos, cambiar cantidades y quitarlos, comprobando siempre disponibilidad y stock, y
aplicando el descuento Premium cuando corresponde. Una cesta que se queda sin productos se borra.
*/
@Service
public class CestaService {

    private static final String MENSAJE_PRODUCTO_NO_ENCONTRADO = "El producto no existe";
    private static final String MENSAJE_PRODUCTO_NO_DISPONIBLE = "El producto no está disponible";
    private static final String MENSAJE_STOCK_INSUFICIENTE = "No hay stock suficiente para la cantidad solicitada";
    private static final String MENSAJE_SOLO_PREMIUM = "Este producto es exclusivo para clientes Premium";
    private static final String MENSAJE_LINEA_NO_ENCONTRADA = "El producto no está en la cesta";
    private static final int CANTIDAD_POR_DEFECTO = 1;
    private static final int CANTIDAD_SIN_LINEA = 0;
    private static final int SIN_STOCK = 0;

    private final PedidoRepository pedidoRepository;
    private final ProductoRepository productoRepository;
    private final ClienteService clienteService;
    private final CrearLineasPedidoService crearLineasPedidoService;
    private final TiendaRepository tiendaRepository;

    public CestaService(
            PedidoRepository pedidoRepository,
            ProductoRepository productoRepository,
            ClienteService clienteService,
            CrearLineasPedidoService crearLineasPedidoService,
            TiendaRepository tiendaRepository) {
        this.pedidoRepository = pedidoRepository;
        this.productoRepository = productoRepository;
        this.clienteService = clienteService;
        this.crearLineasPedidoService = crearLineasPedidoService;
        this.tiendaRepository = tiendaRepository;
    }

    /**
     * Qué: Devuelve las cestas abiertas del cliente.
     * Para qué: Pintar la pantalla de la cesta, agrupada por tienda, y el contador de la cabecera (HU-39).
     * Cómo: Busca sus pedidos EN_PROCESO con productos y los convierte con los nombres de tienda y el
     *     stock actual; si no tiene ninguno, devuelve una cesta vacía.
     */
    public CestaRespuestaDto obtenerCesta(String idCliente) {
        List<Pedido> cestas = buscarCestasAbiertas(ConversorObjectId.aObjectId(idCliente));

        if (cestas.isEmpty()) {
            return CestaMapper.cestaVacia();
        }

        List<Producto> productos = obtenerProductos(cestas);
        boolean clientePremium = clienteService.esPremium(idCliente);
        actualizarPrecios(cestas, productos, clientePremium);
        Set<ObjectId> productosBloqueadosPorPremium = productos.stream()
                .filter(Producto::isSoloPremium)
                .filter(producto -> !clientePremium)
                .map(Producto::getId)
                .collect(Collectors.toSet());

        return CestaMapper.aRespuesta(
                cestas,
                obtenerNombresTiendas(cestas),
                obtenerStockVendible(productos),
                productosBloqueadosPorPremium);
    }

    /**
     * Qué: Añade un producto a la cesta de su tienda.
     * Para qué: Permitir comprar desde el catálogo, sumando unidades si el producto ya estaba (HU-39).
     * Cómo: Valida que el producto esté disponible, reutiliza o crea la cesta de su vendedor, suma la
     *     cantidad a la que ya hubiera y guarda la línea comprobando el stock.
     */
    public CestaRespuestaDto anadirProducto(String idCliente, AnadirProductoDto peticion) {
        ObjectId clienteId = ConversorObjectId.aObjectId(idCliente);
        Producto producto = buscarProductoDisponible(ConversorObjectId.aObjectId(peticion.productoId()));
        Pedido cesta = pedidoRepository
                .findByClienteIdAndVendedorIdAndEstado(clienteId, producto.getVendedorId(), EstadoPedido.EN_PROCESO)
                .orElseGet(() -> Pedido.nuevaCesta(clienteId, producto.getVendedorId()));

        int cantidadSolicitada = peticion.cantidad() == null ? CANTIDAD_POR_DEFECTO : peticion.cantidad();
        int cantidadEnCesta = cesta.buscarLinea(producto.getId())
                .map(LineaPedido::getCantidad)
                .orElse(CANTIDAD_SIN_LINEA);

        guardarLinea(cesta, producto, cantidadEnCesta + cantidadSolicitada, idCliente);

        return obtenerCesta(idCliente);
    }

    /**
     * Qué: Cambia la cantidad de un producto que ya está en la cesta.
     * Para qué: Que el cliente ajuste su compra con los botones + y − (HU-39).
     * Cómo: Localiza la cesta que contiene el producto, comprueba su disponibilidad y guarda la
     *     nueva cantidad; si el producto no está en ninguna cesta, lanza RecursoNoEncontradoException.
     */
    public CestaRespuestaDto modificarCantidad(String idCliente, String idProducto, int cantidad) {
        ObjectId productoId = ConversorObjectId.aObjectId(idProducto);
        Pedido cesta = buscarCestaConProducto(ConversorObjectId.aObjectId(idCliente), productoId)
                .orElseThrow(() -> new RecursoNoEncontradoException(MENSAJE_LINEA_NO_ENCONTRADA));

        guardarLinea(cesta, buscarProductoDisponible(productoId), cantidad, idCliente);

        return obtenerCesta(idCliente);
    }

    /**
     * Qué: Quita un producto de la cesta.
     * Para qué: Permitir que el cliente descarte lo que ya no quiere (HU-39).
     * Cómo: Localiza la cesta que lo contiene y elimina su línea; si no está en ninguna, no hace nada.
     */
    public CestaRespuestaDto eliminarProducto(String idCliente, String idProducto) {
        ObjectId productoId = ConversorObjectId.aObjectId(idProducto);

        buscarCestaConProducto(ConversorObjectId.aObjectId(idCliente), productoId)
                .ifPresent(cesta -> quitarLinea(cesta, productoId));

        return obtenerCesta(idCliente);
    }

    /**
     * Qué: Elimina una línea de la cesta y guarda el resultado.
     * Para qué: No dejar cestas vacías en la base de datos.
     * Cómo: Quita la línea; si la cesta se queda sin productos la borra y, si no, la guarda.
     */
    private void quitarLinea(Pedido cesta, ObjectId productoId) {
        cesta.eliminarLinea(productoId);

        if (cesta.getLineas().isEmpty()) {
            pedidoRepository.delete(cesta);
        } else {
            pedidoRepository.save(cesta);
        }
    }

    /**
     * Qué: Guarda una línea con la cantidad indicada en la cesta.
     * Para qué: Aplicar el precio y el descuento correctos según el tipo de cliente (HU-39).
     * Cómo: Valida el acceso Premium y el stock, crea la línea con el descuento correspondiente y guarda la cesta.
     */
    private void guardarLinea(Pedido cesta, Producto producto, int cantidad, String idCliente) {
        validarAccesoPremium(producto, idCliente);
        validarStock(producto, cantidad);
        boolean clientePremium = clienteService.esPremium(idCliente);
        cesta.establecerLinea(crearLineasPedidoService.crear(producto, cantidad, clientePremium));
        pedidoRepository.save(cesta);
    }

    /**
     * Qué: Busca las cestas abiertas del cliente.
     * Para qué: Obtener una cesta por tienda, ignorando las que estuvieran vacías.
     * Cómo: Consulta sus pedidos EN_PROCESO, descarta los sin líneas y los ordena por fecha de creación.
     */
    private List<Pedido> buscarCestasAbiertas(ObjectId clienteId) {
        return pedidoRepository.findByClienteIdAndEstado(clienteId, EstadoPedido.EN_PROCESO).stream()
                .filter(cesta -> !cesta.getLineas().isEmpty())
                .sorted(Comparator.comparing(Pedido::getFechaCreacion))
                .toList();
    }

    /**
     * Qué: Busca la cesta del cliente que contiene un producto.
     * Para qué: Saber en qué tienda hay que cambiar o quitar el producto.
     * Cómo: Recorre sus cestas abiertas y devuelve la primera con una línea de ese producto.
     */
    private Optional<Pedido> buscarCestaConProducto(ObjectId clienteId, ObjectId productoId) {
        return buscarCestasAbiertas(clienteId).stream()
                .filter(cesta -> cesta.buscarLinea(productoId).isPresent())
                .findFirst();
    }

    /**
     * Qué: Busca un producto y comprueba que se puede comprar.
     * Para qué: No añadir a la cesta productos inexistentes o no disponibles.
     * Cómo: Lanza RecursoNoEncontradoException si no existe y un conflicto 409 si no está disponible.
     */
    private Producto buscarProductoDisponible(ObjectId productoId) {
        Producto producto = productoRepository.findById(productoId)
                .orElseThrow(() -> new RecursoNoEncontradoException(MENSAJE_PRODUCTO_NO_ENCONTRADO));

        if (!producto.isDisponible()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, MENSAJE_PRODUCTO_NO_DISPONIBLE);
        }

        return producto;
    }

    /**
     * Qué: Comprueba que el cliente puede comprar un producto exclusivo Premium.
     * Para qué: Que un cliente normal no lo añada a la cesta llamando directamente a la API.
     * Cómo: Lanza un 403 si el producto es solo Premium y el cliente no lo es.
     */
    private void validarAccesoPremium(Producto producto, String idCliente) {
        if (producto.isSoloPremium() && !clienteService.esPremium(idCliente)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, MENSAJE_SOLO_PREMIUM);
        }
    }

    /**
     * Qué: Comprueba que hay stock para la cantidad pedida.
     * Para qué: No permitir meter en la cesta más unidades de las que hay.
     * Cómo: Lanza un conflicto 409 si la cantidad supera el stock del producto.
     */
    private void validarStock(Producto producto, int cantidad) {
        if (cantidad > producto.getStock()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, MENSAJE_STOCK_INSUFICIENTE);
        }
    }

    /**
     * Qué: Obtiene el nombre comercial de cada tienda de las cestas.
     * Para qué: Poner un título a cada bloque de la pantalla de la cesta.
     * Cómo: Recoge los vendedores distintos y los consulta de una vez en TiendaRepository.
     */
    private Map<ObjectId, String> obtenerNombresTiendas(List<Pedido> cestas) {
        Set<ObjectId> vendedoresIds = cestas.stream()
                .map(Pedido::getVendedorId)
                .collect(Collectors.toSet());

        return tiendaRepository.obtenerNombresComerciales(vendedoresIds);
    }

    /**
     * Qué: Actualiza los precios guardados en las cestas abiertas con el tipo de cliente actual.
     * Para qué: Reflejar inmediatamente los descuentos vigentes al volver a consultar la cesta tras cambiar
     *     la suscripción Premium, sin alterar pedidos ya confirmados.
     * Cómo: Recalcula cada línea usando los productos actuales y persiste solo las cestas cuyo precio o
     *     descuento haya cambiado.
     */
    private void actualizarPrecios(List<Pedido> cestas, List<Producto> productos, boolean clientePremium) {
        Map<ObjectId, Producto> productosPorId = productos.stream()
                .collect(Collectors.toMap(Producto::getId, producto -> producto));

        for (Pedido cesta : cestas) {
            boolean modificada = false;
            for (LineaPedido linea : List.copyOf(cesta.getLineas())) {
                Producto producto = productosPorId.get(linea.getProductoId());
                if (producto == null) {
                    continue;
                }

                LineaPedido lineaActualizada = crearLineasPedidoService.crear(
                        producto, linea.getCantidad(), clientePremium);
                if (difiereElPrecio(linea, lineaActualizada)) {
                    cesta.establecerLinea(lineaActualizada);
                    modificada = true;
                }
            }
            if (modificada) {
                pedidoRepository.save(cesta);
            }
        }
    }

    private boolean difiereElPrecio(LineaPedido lineaActual, LineaPedido lineaActualizada) {
        return difiereValor(lineaActual.getPrecioUnitario(), lineaActualizada.getPrecioUnitario())
                || difiereValor(lineaActual.getDescuentoAplicado(), lineaActualizada.getDescuentoAplicado());
    }

    private boolean difiereValor(BigDecimal valorActual, BigDecimal valorActualizado) {
        return valorActual == null
                ? valorActualizado != null
                : valorActualizado == null || valorActual.compareTo(valorActualizado) != 0;
    }

    private List<Producto> obtenerProductos(List<Pedido> cestas) {
        List<ObjectId> idsProductos = cestas.stream()
                .flatMap(cesta -> cesta.getLineas().stream())
                .map(LineaPedido::getProductoId)
                .toList();

        return productoRepository.findAllById(idsProductos);
    }

    /**
     * Qué: Obtiene el stock vendible actual de los productos de las cestas.
     * Para qué: Avisar en la cesta de los productos que se han quedado sin stock suficiente.
     * Cómo: Consulta los productos de todas las líneas y calcula su stock vendible.
     */
    private Map<ObjectId, Integer> obtenerStockVendible(List<Producto> productos) {
        return productos.stream()
                .collect(Collectors.toMap(Producto::getId, this::calcularStockVendible));
    }

    /**
     * Qué: Calcula cuántas unidades de un producto se pueden vender.
     * Para qué: Tratar un producto no disponible como si no tuviera stock.
     * Cómo: Devuelve su stock si está disponible y cero si no.
     */
    private int calcularStockVendible(Producto producto) {
        return producto.isDisponible() ? producto.getStock() : SIN_STOCK;
    }
}