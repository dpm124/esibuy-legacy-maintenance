package esibuy.tienda.service;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.math.BigDecimal;

import org.bson.types.ObjectId;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import esibuy.exception.RecursoNoEncontradoException;
import esibuy.identidad.model.Cliente;
import esibuy.identidad.repository.ClienteRepository;
import esibuy.tienda.dto.AlertaProductoNuevoDto;
import esibuy.tienda.model.AlertaProductoNuevo;
import esibuy.tienda.model.Categoria;
import esibuy.tienda.model.Producto;
import esibuy.tienda.model.ListaProductos;
import esibuy.tienda.model.TipoAlerta;
import esibuy.tienda.repository.AlertaProductoNuevoRepository;
import esibuy.tienda.repository.CategoriaRepository;
import esibuy.tienda.repository.ListaProductosRepository;
import esibuy.tienda.repository.ProductoRepository;

/**
 * Alertas de producto nuevo en categoría favorita (HDU 292).
 * Genera una alerta para cada cliente interesado cuando se publica un producto y permite al cliente consultarlas
 * y marcarlas como leídas.
 */
@Service
public class AlertaProductoNuevoService {

    private static final String ALERTA_NO_ENCONTRADA = "No se encontró la alerta";

    private final AlertaProductoNuevoRepository alertaRepository;
    private final ClienteRepository clienteRepository;
    private final CategoriaRepository categoriaRepository;
    private final ProductoRepository productoRepository;
    private final ListaProductosRepository listaProductosRepository;

    @Autowired
    public AlertaProductoNuevoService(
            AlertaProductoNuevoRepository alertaRepository,
            ClienteRepository clienteRepository,
            CategoriaRepository categoriaRepository,
            ProductoRepository productoRepository,
            ListaProductosRepository listaProductosRepository) {
        this.alertaRepository = alertaRepository;
        this.clienteRepository = clienteRepository;
        this.categoriaRepository = categoriaRepository;
        this.productoRepository = productoRepository;
        this.listaProductosRepository = listaProductosRepository;
    }

    /** Constructor conservado para los consumidores de pruebas heredadas. */
    public AlertaProductoNuevoService(
            AlertaProductoNuevoRepository alertaRepository,
            ClienteRepository clienteRepository,
            CategoriaRepository categoriaRepository,
            ProductoRepository productoRepository) {
        this(alertaRepository, clienteRepository, categoriaRepository, productoRepository, null);
    }

    /**
     * Genera alertas para clientes que tienen el producto en Favoritos. Los cambios de precio solo
     * notifican cuando el precio base baja; la disponibilidad solo cuando el producto vuelve de stock cero.
     */
    public void generarAlertasFavorito(Producto producto, TipoAlerta tipo, BigDecimal precioAnterior) {
        if (listaProductosRepository == null || producto.getId() == null) {
            return;
        }
        List<ListaProductos> listas = listaProductosRepository
                .findByProductosIdContainingAndEsFavoritosTrue(producto.getId().toHexString());
        List<AlertaProductoNuevo> alertas = listas.stream()
                .filter(lista -> lista.getUsuarioId() != null)
                .map(lista -> tipo == TipoAlerta.FAVORITO_PRECIO_BAJA
                        ? new AlertaProductoNuevo(lista.getUsuarioId(), producto.getId().toHexString(),
                                producto.getNombre(), tipo, precioAnterior, producto.getPrecio())
                        : new AlertaProductoNuevo(lista.getUsuarioId(), producto.getId().toHexString(),
                                producto.getNombre(), tipo, null, null))
                .toList();
        if (!alertas.isEmpty()) {
            alertaRepository.saveAll(alertas);
        }
    }

    /**
     * Qué: Genera las alertas de un producto recién publicado (HDU 292 / tarea 320).
     * Para qué: Avisar a los clientes que tienen alguna de las categorías del producto entre sus favoritas.
     * Cómo: Ignora los productos que no se pueden comprar (no disponibles o sin stock), resuelve el nombre de sus
     *     categorías, busca los clientes que las tienen como favoritas (por nombre o por id) y crea una única
     *     alerta por cliente, con la primera categoría del producto que coincida.
     */
    public void generarAlertas(Producto producto) {
        List<ObjectId> categoriasProducto = producto.getCategorias();
        if (!producto.isDisponible() || producto.getStock() <= 0
                || categoriasProducto == null || categoriasProducto.isEmpty()) {
            return;
        }

        List<String> idsCategoria = categoriasProducto.stream().map(ObjectId::toHexString).distinct().toList();
        Map<String, String> nombrePorId = categoriaRepository.findAllById(idsCategoria).stream()
                .collect(Collectors.toMap(Categoria::getId, Categoria::getNombre));
        if (nombrePorId.isEmpty()) {
            return;
        }

        // El perfil guarda la categoría favorita por nombre, pero la API también admite su id: se buscan ambos
        Set<String> clavesCategoria = new HashSet<>(nombrePorId.keySet());
        clavesCategoria.addAll(nombrePorId.values());

        List<AlertaProductoNuevo> alertas = clienteRepository.findByCategoriasFavoritasIn(clavesCategoria).stream()
                .map(cliente -> crearAlerta(producto, cliente, idsCategoria, nombrePorId))
                .flatMap(Optional::stream)
                .toList();

        if (!alertas.isEmpty()) {
            alertaRepository.saveAll(alertas);
        }
    }

    /**
     * Qué: Prepara la alerta de un cliente para un producto.
     * Para qué: Que cada cliente reciba un solo aviso aunque varias categorías del producto sean favoritas suyas.
     * Cómo: Recorre las categorías del producto en orden y se queda con la primera que el cliente tiene como
     *     favorita; si ninguna coincide (o el cliente no tiene usuario) no hay alerta.
     */
    private Optional<AlertaProductoNuevo> crearAlerta(
            Producto producto, Cliente cliente, List<String> idsCategoria, Map<String, String> nombrePorId) {
        if (cliente.getUsuarioId() == null) {
            return Optional.empty();
        }

        Set<String> favoritas = cliente.getCategoriasFavoritas();
        return idsCategoria.stream()
                .filter(nombrePorId::containsKey)
                .filter(id -> esFavorita(favoritas, id, nombrePorId.get(id)))
                .findFirst()
                .map(id -> new AlertaProductoNuevo(
                        cliente.getUsuarioId(), producto.getId().toHexString(), producto.getNombre(),
                        nombrePorId.get(id)));
    }

    private boolean esFavorita(Set<String> favoritas, String idCategoria, String nombreCategoria) {
        return favoritas.contains(idCategoria)
                || favoritas.stream().anyMatch(favorita -> favorita.equalsIgnoreCase(nombreCategoria));
    }

    /**
     * Qué: Devuelve las alertas de un cliente (HDU 292 / tarea 320).
     * Para qué: Mostrarle las novedades de sus categorías favoritas, de la más reciente a la más antigua.
     * Cómo: Lee sus últimas alertas activas directamente en MongoDB y descarta las de productos que ya no existen
     *     o no se pueden comprar, para que ningún aviso lleve a un producto inaccesible.
     */
    public List<AlertaProductoNuevoDto> listarAlertas(String usuarioId) {
        List<AlertaProductoNuevo> alertas = alertaRepository.findTop50ByUsuarioIdAndActivoTrueOrderByFechaDesc(usuarioId);
        if (alertas.isEmpty()) {
            return List.of();
        }

        Set<String> productosALaVenta = idsProductosALaVenta(alertas);
        return alertas.stream()
                .filter(alerta -> alerta.getTipo() != TipoAlerta.PRODUCTO_NUEVO
                        || productosALaVenta.contains(alerta.getProductoId()))
                .map(this::aDto)
                .toList();
    }

    /**
     * Qué: Calcula cuáles de los productos de las alertas siguen a la venta.
     * Para qué: Filtrar las alertas obsoletas con una sola consulta.
     * Cómo: Busca los productos por id y se queda con los disponibles y con stock.
     */
    private Set<String> idsProductosALaVenta(List<AlertaProductoNuevo> alertas) {
        List<ObjectId> ids = alertas.stream()
                .map(AlertaProductoNuevo::getProductoId)
                .filter(ObjectId::isValid)
                .distinct()
                .map(ObjectId::new)
                .toList();

        return productoRepository.findAllById(ids).stream()
                .filter(producto -> producto.isDisponible() && producto.getStock() > 0)
                .map(producto -> producto.getId().toHexString())
                .collect(Collectors.toSet());
    }

    /**
     * Qué: Marca como leída una alerta del cliente (HDU 292 / tarea 320).
     * Para qué: Que el contador de pendientes baje cuando el cliente atiende el aviso.
     * Cómo: Busca la alerta por id y por propietario (404 si no existe o es de otro cliente) y la guarda leída.
     *     Si ya estaba leída no hace nada.
     */
    public void marcarLeida(String usuarioId, String idAlerta) {
        AlertaProductoNuevo alerta = alertaRepository.findByIdAndUsuarioIdAndActivoTrue(idAlerta, usuarioId)
                .orElseThrow(() -> new RecursoNoEncontradoException(ALERTA_NO_ENCONTRADA));

        if (!alerta.isLeida()) {
            alerta.marcarLeida();
            alertaRepository.save(alerta);
        }
    }

    /**
     * Qué: Da de baja lógica una alerta de la bandeja del cliente autenticado.
     * Para qué: Que deje de aparecer en su lista sin destruir el registro físico en MongoDB.
     * Cómo: Busca la alerta activa por id y usuario; si no existe o es de otro cliente lanza 404 (anti-fugas),
     *     cambia activo a false y guarda en el repositorio.
     */
    public void eliminarAlerta(String usuarioId, String idAlerta) {
        AlertaProductoNuevo alerta = alertaRepository.findByIdAndUsuarioIdAndActivoTrue(idAlerta, usuarioId)
                .orElseThrow(() -> new RecursoNoEncontradoException(ALERTA_NO_ENCONTRADA));

        alerta.desactivar();
        alertaRepository.save(alerta);
    }

    /**
     * Qué: Da de baja lógica todas las alertas de la bandeja del cliente autenticado.
     * Para qué: Permitir al cliente vaciar su bandeja al completo sin destruir el histórico físico en MongoDB.
     * Cómo: Busca solo las alertas activas del cliente directamente en MongoDB, las desactiva y las persiste en lote.
     */
    public void eliminarTodasAlertas(String usuarioId) {
        List<AlertaProductoNuevo> activas = alertaRepository.findByUsuarioIdAndActivoTrue(usuarioId);

        if (!activas.isEmpty()) {
            activas.forEach(AlertaProductoNuevo::desactivar);
            alertaRepository.saveAll(activas);
        }
    }

    private AlertaProductoNuevoDto aDto(AlertaProductoNuevo alerta) {
        return new AlertaProductoNuevoDto(
                alerta.getId(), alerta.getProductoId(), alerta.getNombreProducto(), alerta.getCategoria(),
                alerta.getFecha(), alerta.isLeida(), alerta.getTipo(), alerta.getPrecioAnterior(), alerta.getPrecioNuevo());
    }
}
