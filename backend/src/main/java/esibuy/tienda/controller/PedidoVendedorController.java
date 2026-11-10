package esibuy.tienda.controller;

import java.security.Principal;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import esibuy.tienda.dto.PedidoVendedorDto;
import esibuy.tienda.service.PedidoVendedorService;

/*
Pedidos del vendedor autenticado: los pagados pendientes de tramitar y su tramitación (HU-46), y el
historial de los ya finalizados (HU-43). El vendedor se identifica por su sesión, igual que en
ProductoController, y solo ve los pedidos de su tienda.
*/
@RestController
@RequestMapping("/api/vendedor/pedidos")
@PreAuthorize("hasRole('VENDEDOR')")
public class PedidoVendedorController {

    private final PedidoVendedorService pedidoVendedorService;

    public PedidoVendedorController(PedidoVendedorService pedidoVendedorService) {
        this.pedidoVendedorService = pedidoVendedorService;
    }

    /**
     * Qué: Lista los pedidos pagados de la tienda que faltan por tramitar.
     * Para qué: Mostrar al vendedor su trabajo pendiente, del pago más antiguo al más reciente (HU-46).
     * Cómo: Obtiene el id de la sesión y delega en PedidoVendedorService.
     */
    @GetMapping
    public List<PedidoVendedorDto> listarPedidosPendientes(Principal vendedor) {
        return pedidoVendedorService.listarPedidosPendientes(vendedor.getName());
    }

     /**
     * Qué: Tramita un pedido pagado de la tienda.
     * Para qué: Avisar de que el pedido sale hacia el cliente, que ya no podrá cancelarlo (HU-46).
     * Cómo: Delega en PedidoVendedorService y responde 204 sin cuerpo.
     */
    @PostMapping("/{pedidoId}/tramitacion")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void tramitarPedido(@PathVariable String pedidoId, Principal vendedor) {
        pedidoVendedorService.tramitarPedido(vendedor.getName(), pedidoId);
    }

    /**
     * Qué: Lista el historial de pedidos finalizados de la tienda.
     * Para qué: Que el vendedor consulte las ventas que el cliente ya ha recibido (HU-43).
     * Cómo: Obtiene el id de la sesión y delega en PedidoVendedorService, con los más recientes primero.
     */
    @GetMapping("/historial")
    public List<PedidoVendedorDto> listarHistorial(Principal vendedor) {
        return pedidoVendedorService.listarHistorial(vendedor.getName());
    }
}