package esibuy.tienda.repository;

import java.util.List;
import java.util.Optional;

import org.bson.types.ObjectId;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import esibuy.tienda.model.EstadoPedido;
import esibuy.tienda.model.Pedido;

import java.util.Collection;

/*
Repositorio de pedidos (HU-39 a HU-46). Spring Data genera las consultas a partir del nombre de cada
método. Sirve a la cesta, a "Mis pedidos" del cliente y a las pantallas de pedidos del vendedor.
*/
public interface PedidoRepository extends MongoRepository<Pedido, ObjectId> {

    /**
     * Qué: Busca los pedidos de un cliente en un estado concreto.
     * Para qué: Obtener todas sus cestas abiertas, que son sus pedidos EN_PROCESO (HU-39).
     * Cómo: Spring Data filtra por clienteId y estado.
     */
    List<Pedido> findByClienteIdAndEstado(ObjectId clienteId, EstadoPedido estado);

    /**
     * Qué: Busca el pedido de un cliente con una tienda en un estado concreto.
     * Para qué: Reutilizar la cesta que ya tiene en esa tienda en lugar de crear otra (HU-39).
     * Cómo: Spring Data filtra por cliente, vendedor y estado; el índice único garantiza que hay uno como máximo.
     */
    Optional<Pedido> findByClienteIdAndVendedorIdAndEstado(ObjectId clienteId, ObjectId vendedorId, EstadoPedido estado);

    /**
     * Qué: Busca un pedido por su id comprobando que es del cliente.
     * Para qué: Que un cliente no pueda ver ni operar pedidos ajenos (HU-40 a HU-45).
     * Cómo: Spring Data filtra por id y clienteId a la vez.
     */
    Optional<Pedido> findByIdAndClienteId(ObjectId id, ObjectId clienteId);

    /**
     * Qué: Lista todos los pedidos de un cliente, los más recientes primero.
     * Para qué: Alimentar "Mis pedidos" con En curso e Historial (HU-42).
     * Cómo: Spring Data filtra por clienteId y ordena por fechaCreacion descendente.
     */
    List<Pedido> findByClienteIdOrderByFechaCreacionDesc(ObjectId clienteId);

    /**
     * Qué: Lista los pedidos pagados o cerrados de un cliente, excluyendo las cestas abiertas.
     * Para qué: Alimentar "Mis pedidos" solo con compras completadas (HDU 79 / HU-42).
     * Cómo: Spring Data filtra por clienteId y estado distinto de EN_PROCESO, ordenando por fechaCreacion descendente.
     */
    List<Pedido> findByClienteIdAndEstadoNotOrderByFechaCreacionDesc(ObjectId clienteId, EstadoPedido estado);

    /**
     * Qué: Lista los pedidos de un vendedor en un estado, del pago más antiguo al más reciente.
     * Para qué: Mostrar los pedidos pagados que debe tramitar, atendiendo antes a los más antiguos (HU-46).
     * Cómo: Spring Data filtra por vendedorId y estado y ordena por fechaPago ascendente.
     */
    List<Pedido> findByVendedorIdAndEstadoOrderByFechaPagoAsc(ObjectId vendedorId, EstadoPedido estado);

    /**
     * Qué: Lista los pedidos de un vendedor en un estado, de la finalización más reciente a la más antigua.
     * Para qué: Mostrar su historial de pedidos finalizados (HU-43).
     * Cómo: Spring Data filtra por vendedorId y estado y ordena por fechaFinalizacion descendente.
     */
    List<Pedido> findByVendedorIdAndEstadoOrderByFechaFinalizacionDesc(ObjectId vendedorId, EstadoPedido estado);

    /**
     * Qué: Busca los pedidos de un vendedor en un estado concreto.
     * Cómo: Spring Data filtra por vendedorId y estado.
     */
    List<Pedido> findByVendedorIdAndEstado(ObjectId vendedorId, EstadoPedido estado);

    /**
     * Qué: Busca los pedidos de un vendedor en varios estados.
     * Para qué: Obtener los pedidos PAGADOS, TRAMITADOS y FINALIZADOS que cuentan para sus estadísticas de ventas (HDU 22.1).
     * Cómo: Spring Data filtra por vendedorId y uno de los estados indicados.
     */
    List<Pedido> findByVendedorIdAndEstadoIn(ObjectId vendedorId, Collection<EstadoPedido> estados);

    /**
     * Comprueba si un vendedor tiene pedidos pendientes
     * de gestionar que impidan su baja (HU-37).
     */
    boolean existsByVendedorIdAndEstadoIn(
            ObjectId vendedorId,
            Collection<EstadoPedido> estados);

    /**
     * Qué: Comprueba si un cliente tiene un pedido en cierto estado que contenga un
     * producto.
     * Para qué: Saber si puede valorar un producto: solo si lo ha recibido, es
     * decir, pedido FINALIZADO (HU-19).
     * Cómo: Consulta por clienteId, estado y el productoId de alguna de las líneas
     * del pedido.
     */
    @Query(value = "{ 'clienteId': ?0, 'estado': ?1, 'lineas.productoId': ?2 }", exists = true)
    boolean existePedidoDelClienteConProducto(ObjectId clienteId, EstadoPedido estado, ObjectId productoId);
}
