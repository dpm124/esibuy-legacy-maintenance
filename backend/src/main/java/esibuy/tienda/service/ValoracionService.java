package esibuy.tienda.service;

import org.bson.types.ObjectId;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import esibuy.exception.RecursoNoEncontradoException;
import esibuy.exception.ValoracionDuplicadaException;
import esibuy.tienda.dto.ResumenValoracionDto;
import esibuy.tienda.dto.ValoracionProductoDto;
import esibuy.tienda.dto.ValoracionRespuestaDto;
import esibuy.tienda.mapper.ConversorObjectId;
import esibuy.tienda.mapper.ValoracionMapper;
import esibuy.tienda.model.EstadoPedido;
import esibuy.tienda.model.Valoracion;
import esibuy.tienda.repository.PedidoRepository;
import esibuy.tienda.repository.ProductoRepository;
import esibuy.tienda.repository.ValoracionRepository;
import esibuy.tienda.repository.ValoracionResumenRepository;

/*
Valoración de productos con estrellas (HU-19). Solo puede valorar un cliente que haya recibido el
producto (pedido FINALIZADO, HU-45), una única vez, y la valoración no se puede modificar ni borrar.
*/
@Service
public class ValoracionService {

    static final String MENSAJE_PRODUCTO_NO_ENCONTRADO = "No se encontró el producto";
    static final String MENSAJE_NO_COMPRADO = "Solo puedes valorar productos de pedidos cuya recepción hayas confirmado";
    static final String MENSAJE_YA_VALORADO = "Ya has valorado este producto";

    private final ValoracionRepository valoracionRepository;
    private final ValoracionResumenRepository valoracionResumenRepository;
    private final ProductoRepository productoRepository;
    private final PedidoRepository pedidoRepository;

    public ValoracionService(
            ValoracionRepository valoracionRepository,
            ValoracionResumenRepository valoracionResumenRepository,
            ProductoRepository productoRepository,
            PedidoRepository pedidoRepository) {
        this.valoracionRepository = valoracionRepository;
        this.valoracionResumenRepository = valoracionResumenRepository;
        this.productoRepository = productoRepository;
        this.pedidoRepository = pedidoRepository;
    }

    /**
     * Qué: Guarda la valoración de un cliente a un producto.
     * Para qué: Que el cliente comparta su opinión sobre algo que ha comprado
     * (HU-19).
     * Cómo: Valida ids y que el producto exista, comprueba que el cliente lo
     * recibió (pedido FINALIZADO)
     * y que no lo valoró antes (403 y 409 respectivamente) y guarda; el índice
     * único de MongoDB cubre
     * dos peticiones simultáneas.
     */
    public ValoracionRespuestaDto valorarProducto(String idCliente, String idProducto, int puntuacion) {
        ObjectId clienteId = ConversorObjectId.aObjectId(idCliente);
        ObjectId productoId = ConversorObjectId.aObjectId(idProducto);

        comprobarQueExisteElProducto(productoId);
        if (!haRecibidoElProducto(clienteId, productoId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, MENSAJE_NO_COMPRADO);
        }
        if (valoracionRepository.existsByClienteIdAndProductoId(clienteId, productoId)) {
            throw new ValoracionDuplicadaException();
        }

        return ValoracionMapper.aRespuesta(guardar(new Valoracion(productoId, clienteId, puntuacion)));
    }

    /**
     * Qué: Resume las valoraciones de un producto para el cliente que lo consulta.
     * Para qué: Pintar en el detalle la media, el número de valoraciones y si puede
     * valorar (HU-19).
     * Cómo: Calcula el resumen y decide si puede valorar: no si ya valoró (con su
     * puntuación) ni si
     * no ha recibido el producto; en ambos casos devuelve el motivo.
     */
    public ValoracionProductoDto consultarValoracion(String idCliente, String idProducto) {
        ObjectId clienteId = ConversorObjectId.aObjectId(idCliente);
        ObjectId productoId = ConversorObjectId.aObjectId(idProducto);

        comprobarQueExisteElProducto(productoId);
        ResumenValoracionDto resumen = valoracionResumenRepository.resumenDeProducto(productoId);

        return valoracionRepository.findByClienteIdAndProductoId(clienteId, productoId)
                .map(propia -> new ValoracionProductoDto(
                        resumen.media(), resumen.total(), false, propia.getPuntuacion(), MENSAJE_YA_VALORADO))
                .orElseGet(() -> crearSinValoracionPropia(resumen, clienteId, productoId));
    }

    /**
     * Qué: Prepara el resumen para un cliente que aún no ha valorado.
     * Para qué: Mostrar si puede valorar y, en caso contrario, el motivo.
     * Cómo: Comprueba la recepción del producto y combina el resultado con el resumen.
     */
    private ValoracionProductoDto crearSinValoracionPropia(
            ResumenValoracionDto resumen, ObjectId clienteId, ObjectId productoId) {
        boolean puedeValorar = haRecibidoElProducto(clienteId, productoId);

        return new ValoracionProductoDto(
                resumen.media(), resumen.total(), puedeValorar, null, puedeValorar ? null : MENSAJE_NO_COMPRADO);
    }

    /**
     * Qué: Comprueba que existe el producto.
     * Para qué: Evitar consultar o crear valoraciones para productos inexistentes.
     * Cómo: Consulta el repositorio y lanza una excepción si no lo encuentra.
     */
    private void comprobarQueExisteElProducto(ObjectId productoId) {
        if (!productoRepository.existsById(productoId)) {
            throw new RecursoNoEncontradoException(MENSAJE_PRODUCTO_NO_ENCONTRADO);
        }
    }

    /**
     * Qué: Comprueba si el cliente ha recibido un producto.
     * Para qué: Determinar si cumple el requisito para valorarlo.
     * Cómo: Busca un pedido finalizado del cliente que contenga el producto.
     */
    private boolean haRecibidoElProducto(ObjectId clienteId, ObjectId productoId) {
        return pedidoRepository.existePedidoDelClienteConProducto(clienteId, EstadoPedido.FINALIZADO, productoId);
    }

    /**
     * Qué: Guarda una valoración.
     * Para qué: Evitar valoraciones duplicadas incluso ante peticiones simultáneas.
     * Cómo: Persiste la valoración y traduce el error de clave duplicada.
     */
    private Valoracion guardar(Valoracion valoracion) {
        try {
            return valoracionRepository.save(valoracion);
        } catch (DuplicateKeyException excepcion) {
            // El índice único (clienteId, productoId) detecta dos valoraciones simultáneas
            // del mismo cliente
            throw new ValoracionDuplicadaException();
        }
    }
}
