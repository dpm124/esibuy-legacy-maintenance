package esibuy.tienda.service;

import java.util.List;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import esibuy.exception.RecursoNoEncontradoException;
import esibuy.identidad.service.ClienteService;
import esibuy.tienda.dto.OpcionesPedidoDto;
import esibuy.tienda.dto.PedidoRespuestaDto;
import esibuy.tienda.dto.RealizarPedidoDto;
import esibuy.tienda.mapper.ConversorObjectId;
import esibuy.tienda.mapper.PedidoMapper;
import esibuy.tienda.model.EstadoPedido;
import esibuy.tienda.model.LineaPedido;
import esibuy.tienda.model.MetodoPagoPedido;
import esibuy.tienda.model.Pedido;
import esibuy.tienda.model.Producto;
import esibuy.tienda.repository.DatosClienteRepository;
import esibuy.tienda.repository.PedidoRepository;
import esibuy.tienda.repository.ProductoRepository;
import esibuy.tienda.repository.ValoracionRepository;

/*
Pedidos del cliente. Ofrece las direcciones y métodos de pago guardados y confirma el pedido de una
tienda, recalculando precios y descuentos con los datos actuales de los productos (HU-40). Consulta un
pedido concreto para la pantalla de pago (HU-41) y lista los pedidos del cliente, sin las cestas, para
las pestañas En curso e Historial de "Mis pedidos" (HU-42).
*/
@Service
public class PedidoService {

    private static final String MENSAJE_PEDIDO_NO_ENCONTRADO = "El pedido no existe";
    private static final String MENSAJE_PEDIDO_NO_CONFIRMABLE = "El pedido ya no se puede confirmar";
    private static final String MENSAJE_PRODUCTO_RETIRADO = "Producto retirado de la tienda: ";
    private static final String MENSAJE_DIRECCION_NO_ENCONTRADA = "La dirección de envío no existe";
    private static final String MENSAJE_METODO_PAGO_NO_ENCONTRADO = "El método de pago no existe";
    private static final String MENSAJE_SOLO_PREMIUM = "Este producto es exclusivo para clientes Premium";

    private final PedidoRepository pedidoRepository;
    private final ProductoRepository productoRepository;
    private final ValoracionRepository valoracionRepository;
    private final ClienteService clienteService;
    private final DatosClienteRepository datosClienteRepository;
    private final CrearLineasPedidoService crearLineasPedidoService;

    public PedidoService(
            PedidoRepository pedidoRepository,
            ProductoRepository productoRepository,
            ValoracionRepository valoracionRepository,
            ClienteService clienteService,
            DatosClienteRepository datosClienteRepository,
            CrearLineasPedidoService crearLineasPedidoService) {
        this.pedidoRepository = pedidoRepository;
        this.productoRepository = productoRepository;
        this.valoracionRepository = valoracionRepository;
        this.clienteService = clienteService;
        this.datosClienteRepository = datosClienteRepository;
        this.crearLineasPedidoService = crearLineasPedidoService;
    }

    /**
     * Qué: Devuelve las direcciones y métodos de pago guardados del cliente.
     * Para qué: Rellenar los desplegables de "Detalles del pedido" con sus propias opciones (HU-40).
     * Cómo: Consulta ambas listas en DatosClienteRepository filtrando por el id del cliente.
     */
    public OpcionesPedidoDto obtenerOpciones(String idCliente) {
        return new OpcionesPedidoDto(
                datosClienteRepository.listarDirecciones(idCliente),
                datosClienteRepository.listarMetodosPago(idCliente));
    }

    /**
     * Qué: Confirma el pedido de una tienda con la dirección y el método de pago elegidos.
     * Para qué: Dejar el pedido listo para pagar con los precios actuales (HU-40).
     * Cómo: Comprueba que el pedido es confirmable, busca la dirección y el método del cliente,
     *     recalcula las líneas con los productos actuales, guarda los datos de entrega y persiste.
     */
    public PedidoRespuestaDto realizarPedido(String idCliente, String idPedido, RealizarPedidoDto peticion) {
        Pedido pedido = buscarPedidoConfirmable(
                ConversorObjectId.aObjectId(idPedido), ConversorObjectId.aObjectId(idCliente));
        Document direccion = datosClienteRepository.buscarDireccion(peticion.direccionId(), idCliente)
                .orElseThrow(() -> new RecursoNoEncontradoException(MENSAJE_DIRECCION_NO_ENCONTRADA));
        MetodoPagoPedido metodoPago = datosClienteRepository.buscarMetodoPago(peticion.metodoPagoId(), idCliente)
                .orElseThrow(() -> new RecursoNoEncontradoException(MENSAJE_METODO_PAGO_NO_ENCONTRADO));

        pedido.reemplazarLineas(recalcularLineas(pedido, clienteService.esPremium(idCliente)));
        pedido.establecerDatosEntrega(direccion, metodoPago);

        return PedidoMapper.aRespuesta(pedidoRepository.save(pedido));
    }

    /**
     * Qué: Devuelve un pedido del cliente con el logo de su método de pago.
     * Para qué: Mostrar la pantalla de pago con los datos y la imagen del método elegido (HU-41).
     * Cómo: Lo busca por id y cliente, de modo que uno ajeno se trata como inexistente, y añade el
     *     logo del tipo de método de pago.
     */
    public PedidoRespuestaDto obtenerPedido(String idCliente, String idPedido) {
        ObjectId clienteId = ConversorObjectId.aObjectId(idCliente);
        Pedido pedido = pedidoRepository
                .findByIdAndClienteId(ConversorObjectId.aObjectId(idPedido), clienteId)
                .orElseThrow(() -> new RecursoNoEncontradoException(MENSAJE_PEDIDO_NO_ENCONTRADO));

        return respuestaParaCliente(pedido, clienteId, buscarLogoDelMetodoDePago(pedido));
    }

    /**
     * Qué: Busca el logo del método de pago de un pedido.
     * Para qué: Que la pantalla de pago enseñe la imagen aunque el cliente borre luego ese método.
     * Cómo: Usa el nombre del tipo copiado al pedido para consultar el catálogo; null si no hay método
     *     de pago o no hay logo.
     */
    private String buscarLogoDelMetodoDePago(Pedido pedido) {
        MetodoPagoPedido metodoPago = pedido.getMetodoPago();

        if (metodoPago == null) {
            return null;
        }
        return datosClienteRepository.buscarLogoDeTipo(metodoPago.getTipo()).orElse(null);
    }

    /**
     * Qué: Lista los pedidos del cliente excluyendo cualquier cesta abierta (estado EN_PROCESO), de más reciente a más antiguo.
     * Para qué: Alimentar las pestañas En curso e Historial de "Mis pedidos" solo con compras pagadas (HU-42, HDU 79).
     * Cómo: Consulta los pedidos cuyo estado no es EN_PROCESO, aplica el filtro de cesta y convierte a DTO.
     */
    public List<PedidoRespuestaDto> listarPedidos(String idCliente) {
        ObjectId clienteId = ConversorObjectId.aObjectId(idCliente);
        return pedidoRepository.findByClienteIdAndEstadoNotOrderByFechaCreacionDesc(
                        clienteId, EstadoPedido.EN_PROCESO)
                .stream()
                .filter(pedido -> !pedido.esCesta())
                .map(pedido -> respuestaParaCliente(pedido, clienteId, null))
                .toList();
    }

    private PedidoRespuestaDto respuestaParaCliente(Pedido pedido, ObjectId clienteId, String logoMetodoPago) {
        if (pedido.getEstado() != EstadoPedido.FINALIZADO) {
            return PedidoMapper.aRespuestaConLogo(pedido, logoMetodoPago);
        }

        return PedidoMapper.aRespuestaConLogo(
                pedido,
                logoMetodoPago,
                productoId -> valoracionRepository.existsByClienteIdAndProductoId(clienteId, productoId));
    }

    /**
     * Qué: Busca el pedido del cliente y comprueba que se puede confirmar.
     * Para qué: No confirmar pedidos ajenos, ya pagados o sin productos.
     * Cómo: Lo busca por id y cliente y lanza un conflicto 409 si no está EN_PROCESO o está vacío.
     */
    private Pedido buscarPedidoConfirmable(ObjectId pedidoId, ObjectId clienteId) {
        Pedido pedido = pedidoRepository.findByIdAndClienteId(pedidoId, clienteId)
                .orElseThrow(() -> new RecursoNoEncontradoException(MENSAJE_PEDIDO_NO_ENCONTRADO));

        if (pedido.getEstado() != EstadoPedido.EN_PROCESO || pedido.getLineas().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, MENSAJE_PEDIDO_NO_CONFIRMABLE);
        }

        return pedido;
    }

    /**
     * Qué: Recalcula todas las líneas del pedido con los datos actuales de los productos.
     * Para qué: Cobrar el precio vigente aunque el vendedor lo haya cambiado desde que se añadió a la cesta.
     * Cómo: Recalcula cada línea con recalcularLinea según el cliente sea Premium o no.
     */
    private List<LineaPedido> recalcularLineas(Pedido pedido, boolean clientePremium) {
        return pedido.getLineas().stream()
                .map(linea -> recalcularLinea(linea, clientePremium))
                .toList();
    }

    /**
     * Qué: Recalcula una línea con el producto actual.
     * Para qué: Detectar productos retirados o sin stock antes de confirmar el pedido.
     * Cómo: Busca el producto, valida su disponibilidad y crea una línea nueva con el precio y descuento vigentes.
     */
    private LineaPedido recalcularLinea(LineaPedido linea, boolean clientePremium) {
        Producto producto = productoRepository.findById(linea.getProductoId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.CONFLICT, MENSAJE_PRODUCTO_RETIRADO + linea.getNombre()));

        crearLineasPedidoService.validarDisponibilidad(producto, linea.getCantidad());
        if (producto.isSoloPremium() && !clientePremium) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, MENSAJE_SOLO_PREMIUM);
        }

        return crearLineasPedidoService.crear(producto, linea.getCantidad(), clientePremium);
    }
}