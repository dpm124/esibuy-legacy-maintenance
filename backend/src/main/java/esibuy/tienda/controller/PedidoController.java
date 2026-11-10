package esibuy.tienda.controller;

import java.security.Principal;
import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import esibuy.tienda.dto.OpcionesPedidoDto;
import esibuy.tienda.dto.PedidoRespuestaDto;
import esibuy.tienda.dto.RealizarPedidoDto;
import esibuy.tienda.service.CancelarPedidoService;
import esibuy.tienda.service.PagoPedidoService;
import esibuy.tienda.service.PedidoService;
import esibuy.tienda.service.RecepcionPedidoService;
import jakarta.validation.Valid;

/*
Controlador de los pedidos del cliente: sus direcciones y métodos de pago guardados, el listado de
pedidos, confirmar el pedido de una tienda (HU-40), pagarlo (HU-41), cancelarlo (HU-44) y confirmar
su recepción (HU-45).

El listado de pedidos alimenta las dos pestañas de "Mis pedidos": En curso e Historial (HU-42).
El cliente se identifica por su sesión y solo puede ver y operar sus propios pedidos.
*/
@RestController
@RequestMapping("/api/pedidos")
@PreAuthorize("hasRole('CLIENTE')")
public class PedidoController {

    private final PedidoService pedidoService;
    private final PagoPedidoService pagoPedidoService;
    private final CancelarPedidoService cancelarPedidoService;
    private final RecepcionPedidoService recepcionPedidoService;

    public PedidoController(
            PedidoService pedidoService,
            PagoPedidoService pagoPedidoService,
            CancelarPedidoService cancelarPedidoService,
            RecepcionPedidoService recepcionPedidoService) {
        this.pedidoService = pedidoService;
        this.pagoPedidoService = pagoPedidoService;
        this.cancelarPedidoService = cancelarPedidoService;
        this.recepcionPedidoService = recepcionPedidoService;
    }

    /**
     * Qué: Lista los pedidos del cliente, sin incluir las cestas abiertas.
     * Para qué: Que "Mis pedidos" muestre los pedidos en curso y el historial (HU-42).
     * Cómo: Obtiene el id de la sesión y delega en PedidoService.
     */
    @GetMapping
    public List<PedidoRespuestaDto> listarPedidos(Principal cliente) {
        return pedidoService.listarPedidos(cliente.getName());
    }

    /**
     * Qué: Devuelve las direcciones y métodos de pago guardados del cliente.
     * Para qué: Rellenar los desplegables de "Detalles del pedido" (HU-40).
     * Cómo: Obtiene el id de la sesión y delega en PedidoService.
     */
    @GetMapping("/opciones")
    public OpcionesPedidoDto obtenerOpciones(Principal cliente) {
        return pedidoService.obtenerOpciones(cliente.getName());
    }

    /**
     * Qué: Devuelve un pedido concreto del cliente.
     * Para qué: Mostrar la pantalla de pago (HU-41) con sus datos y el logo del método elegido.
     * Cómo: Busca el pedido por id y cliente, de modo que un pedido ajeno se trata como inexistente.
     */
    @GetMapping("/{pedidoId}")
    public PedidoRespuestaDto obtenerPedido(@PathVariable String pedidoId, Principal cliente) {
        return pedidoService.obtenerPedido(cliente.getName(), pedidoId);
    }

    /**
     * Qué: Confirma el pedido de una tienda con la dirección y el método de pago elegidos.
     * Para qué: Pasar de la cesta al pedido listo para pagar (HU-40).
     * Cómo: Valida la petición con @Valid y delega en PedidoService, que recalcula los precios.
     */
    @PostMapping("/{pedidoId}/confirmacion")
    public PedidoRespuestaDto realizarPedido(
            @PathVariable String pedidoId,
            @Valid @RequestBody RealizarPedidoDto peticion,
            Principal cliente) {
        return pedidoService.realizarPedido(cliente.getName(), pedidoId, peticion);
    }

    /**
     * Qué: Paga un pedido confirmado.
     * Para qué: Completar la compra y reservar el stock (HU-41).
     * Cómo: Delega en PagoPedidoService, que simula un pago siempre aprobado.
     */
    @PostMapping("/{pedidoId}/pago")
    public PedidoRespuestaDto pagarPedido(@PathVariable String pedidoId, Principal cliente) {
        return pagoPedidoService.pagarPedido(cliente.getName(), pedidoId);
    }

    /**
     * Qué: Cancela un pedido que el vendedor todavía no ha tramitado.
     * Para qué: Dejar que el cliente se arrepienta y recuperar el stock si ya estaba pagado (HU-44).
     * Cómo: Delega en CancelarPedidoService, que cambia el estado con una operación atómica.
     */
    @PostMapping("/{pedidoId}/cancelacion")
    public PedidoRespuestaDto cancelarPedido(@PathVariable String pedidoId, Principal cliente) {
        return cancelarPedidoService.cancelarPedido(cliente.getName(), pedidoId);
    }

    /**
     * Qué: Confirma que el cliente ha recibido un pedido tramitado.
     * Para qué: Cerrar la compra pasando el pedido a FINALIZADO e incluirlo en el historial (HU-45).
     * Cómo: Delega en RecepcionPedidoService, que cambia el estado con una operación atómica.
     */
    @PostMapping("/{pedidoId}/recepcion")
    public PedidoRespuestaDto confirmarRecepcion(@PathVariable String pedidoId, Principal cliente) {
        return recepcionPedidoService.confirmarRecepcion(cliente.getName(), pedidoId);
    }
}