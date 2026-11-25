package esibuy.tienda.controller;

import java.security.Principal;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import esibuy.tienda.dto.AlertaProductoNuevoDto;
import esibuy.tienda.service.AlertaProductoNuevoService;
import esibuy.tienda.service.AlertaTiempoRealService;

/**
 * Alertas de producto nuevo del cliente (HDU 292).
 * GET /api/alertas lista las alertas del cliente que ha iniciado sesión y PUT /api/alertas/{id}/leida marca una
 * como leída. El cliente se identifica por su sesión y solo los usuarios con rol CLIENTE pueden usarlas.
 */
@RestController
@RequestMapping("/api/alertas")
@PreAuthorize("hasRole('CLIENTE')")
public class AlertaProductoNuevoController {

    private final AlertaProductoNuevoService alertaService;
    private final AlertaTiempoRealService alertaTiempoRealService;

    public AlertaProductoNuevoController(
            AlertaProductoNuevoService alertaService,
            AlertaTiempoRealService alertaTiempoRealService) {
        this.alertaService = alertaService;
        this.alertaTiempoRealService = alertaTiempoRealService;
    }

    /**
     * Qué: Devuelve las alertas del cliente autenticado.
     * Para qué: Que vea las novedades de sus categorías favoritas.
     * Cómo: Toma el id del usuario de la sesión y delega en el servicio.
     */
    @GetMapping
    public List<AlertaProductoNuevoDto> listar(Principal cliente) {
        return alertaService.listarAlertas(cliente.getName());
    }

    /** Mantiene un canal SSE autenticado para avisar al cliente al insertarse una alerta nueva. */
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter escuchar(Principal cliente) {
        return alertaTiempoRealService.conectar(cliente.getName());
    }

    /**
     * Qué: Marca una alerta como leída.
     * Para qué: Que deje de contar como pendiente.
     * Cómo: Delega en el servicio con el id de la sesión y responde 204 sin contenido.
     */
    @PutMapping("/{id}/leida")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void marcarLeida(@PathVariable String id, Principal cliente) {
        alertaService.marcarLeida(cliente.getName(), id);
    }

    /**
     * Qué: Da de baja lógica una alerta de la bandeja del cliente.
     * Para qué: Retirarla de su vista sin destruir el registro físico en MongoDB.
     * Cómo: Delega en el servicio con el id de la alerta y el id del usuario autenticado, respondiendo 204 sin contenido.
     */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable String id, Principal cliente) {
        alertaService.eliminarAlerta(cliente.getName(), id);
    }

    /**
     * Qué: Da de baja lógica todas las alertas de la bandeja del cliente autenticado.
     * Para qué: Vaciar su bandeja al completo de una sola vez.
     * Cómo: Delega en el servicio con el usuario autenticado y responde 204 sin contenido.
     */
    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminarTodas(Principal cliente) {
        alertaService.eliminarTodasAlertas(cliente.getName());
    }
}
