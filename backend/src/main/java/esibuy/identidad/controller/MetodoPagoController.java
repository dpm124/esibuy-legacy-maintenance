package esibuy.identidad.controller;

import java.security.Principal;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import esibuy.identidad.dto.MetodoPagoPeticion;
import esibuy.identidad.dto.MetodoPagoRespuesta;
import esibuy.identidad.dto.TipoMetodoPagoRespuesta;
import esibuy.identidad.service.MetodoPagoService;
import jakarta.validation.Valid;

/**
 * Métodos de pago del cliente que ha iniciado sesión.
 *
 * GET /api/metodos-pago (HU-10: consultar métodos de pago) devuelve sus métodos guardados.
 * GET /api/metodos-pago/tipos (HU-11) devuelve los métodos que ofrece la plataforma, para el desplegable.
 * POST /api/metodos-pago (HU-11: añadir método de pago) guarda un método nuevo y responde 201.
 * PUT /api/metodos-pago/{id} (HU-13: modificar método de pago) cambia sus datos y responde 200.
 * DELETE /api/metodos-pago/{id} (HU-14: eliminar método de pago) lo borra y responde 204.
 * Las dos últimas responden 404 si el método no es del cliente.
 *
 * La seguridad funciona igual que en DireccionController:
 *  - Sin sesión: 401 (lo decide ConfiguracionSeguridad, que no se ha tocado).
 *  - Con sesión pero sin rol CLIENTE: @PreAuthorize responde 403 (vendedores y administradores no tienen métodos de pago).
 */
@RestController
@RequestMapping("/api/metodos-pago")
public class MetodoPagoController {

    private final MetodoPagoService metodoPagoService;

    /**
     * Spring llama a este constructor y le pasa el servicio (inyección de dependencias).
     *
     * @param metodoPagoService lógica de los métodos de pago
     */
    public MetodoPagoController(MetodoPagoService metodoPagoService) {
        this.metodoPagoService = metodoPagoService;
    }

    /**
     * HU-10: lista los métodos de pago del cliente que hace la petición, con los datos sensibles ocultos.
     *
     * @param cliente usuario de la sesión; Spring lo rellena solo y su nombre es el id del usuario
     * @return 200 con sus métodos, del más reciente al más antiguo (vacía si no tiene)
     */
    @GetMapping
    @PreAuthorize("hasRole('CLIENTE')")
    public List<MetodoPagoRespuesta> listarMisMetodosPago(Principal cliente) {
        // El id se toma de la sesión y no de la URL: así nadie puede pedir los métodos de pago de otro cliente
        return metodoPagoService.listarMetodosPagoDelCliente(cliente.getName());
    }

    /**
     * HU-11: lista los métodos de pago que ofrece la plataforma (los que se pueden elegir al añadir uno).
     * Son los mismos para todos los clientes, pero solo los clientes pueden añadir métodos de pago.
     *
     * @return 200 con los tipos activos, en su orden (Visa, Mastercard, Bizum…)
     */
    @GetMapping("/tipos")
    @PreAuthorize("hasRole('CLIENTE')")
    public List<TipoMetodoPagoRespuesta> listarTiposDisponibles() {
        return metodoPagoService.listarTiposDisponibles();
    }

    /**
     * HU-11: guarda un método de pago nuevo en la cuenta del cliente que hace la petición.
     *
     * {@code @Valid} comprueba las reglas de MetodoPagoPeticion antes de entrar al método (tipo elegido y
     * tamaños máximos); el servicio comprueba después que estén los datos de la familia elegida.
     * En los dos casos, si algo falla, responde 400 con el motivo y no se guarda nada.
     *
     * @param peticion datos del formulario (JSON del cuerpo de la petición)
     * @param cliente  usuario de la sesión; su nombre es el id del usuario
     * @return 201 (creado) con el método guardado, ya con su id y con los datos ocultos
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('CLIENTE')")
    public MetodoPagoRespuesta crearMetodoPago(@Valid @RequestBody MetodoPagoPeticion peticion, Principal cliente) {
        // Igual que al listar: el método se guarda siempre a nombre del cliente de la sesión
        return metodoPagoService.crearMetodoPago(cliente.getName(), peticion);
    }

    /**
     * HU-13: cambia los datos de un método de pago del cliente que hace la petición.
     * {@code @Valid} comprueba el formato de cada dato como al añadir; los datos ocultos que lleguen vacíos se
     * mantienen como estaban.
     *
     * @param id       id del método de pago (de la URL)
     * @param peticion datos del formulario (su codigoTipo tiene que ser el que ya tenía)
     * @param cliente  usuario de la sesión; su nombre es el id del usuario
     * @return 200 con el método modificado y los datos ocultos (400 con el motivo, 404 si no es suyo)
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('CLIENTE')")
    public MetodoPagoRespuesta modificarMetodoPago(@PathVariable String id,
            @Valid @RequestBody MetodoPagoPeticion peticion, Principal cliente) {
        // El método se busca entre los del cliente de la sesión: el id de la URL solo dice cuál de ellos
        return metodoPagoService.modificarMetodoPago(cliente.getName(), id, peticion);
    }

    /**
     * HU-14: elimina un método de pago del cliente que hace la petición.
     *
     * @param id      id del método de pago (de la URL)
     * @param cliente usuario de la sesión; su nombre es el id del usuario
     */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('CLIENTE')")
    public void eliminarMetodoPago(@PathVariable String id, Principal cliente) {
        // 204 (sin contenido) si se borra; 404 si no es suyo
        metodoPagoService.eliminarMetodoPago(cliente.getName(), id);
    }
}
