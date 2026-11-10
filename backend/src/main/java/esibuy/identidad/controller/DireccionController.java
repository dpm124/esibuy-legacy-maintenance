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

import esibuy.identidad.dto.DireccionPeticion;
import esibuy.identidad.dto.DireccionRespuesta;
import esibuy.identidad.service.DireccionService;
import jakarta.validation.Valid;

/**
 * Direcciones de envío del cliente que ha iniciado sesión.
 *
 * GET /api/direcciones (HU-04: consultar direcciones) devuelve sus direcciones guardadas.
 * POST /api/direcciones (HU-05: añadir dirección) guarda una dirección nueva y responde 201.
 * PUT /api/direcciones/{id} (HU-08: modificar dirección) cambia sus datos y responde 200.
 * DELETE /api/direcciones/{id} (HU-09: eliminar dirección) la borra y responde 204.
 * Las dos últimas responden 404 si la dirección no es del cliente y 409 si está en un pedido pagado sin finalizar.
 *
 * Cómo se sabe quién es el cliente: el frontend envía en cada petición la cabecera
 * "Authorization: Bearer &lt;token&gt;". El filtro FiltroAutenticacionSesion (ya existía, HU-07)
 * comprueba el token y deja apuntado el id del usuario y su rol.
 *  - Sin sesión: la API responde 401 (lo decide ConfiguracionSeguridad, que no se ha tocado).
 *  - Con sesión pero sin rol CLIENTE: @PreAuthorize responde 403 (vendedores y administradores no tienen direcciones).
 *
 * {@code @RestController}: sus métodos responden a peticiones HTTP y lo que devuelven se convierte en JSON.
 * {@code @RequestMapping}: todas las rutas de esta clase empiezan por /api/direcciones.
 */
@RestController
@RequestMapping("/api/direcciones")
public class DireccionController {

    private final DireccionService direccionService;

    /**
     * Spring llama a este constructor y le pasa el servicio (inyección de dependencias).
     *
     * @param direccionService lógica de las direcciones
     */
    public DireccionController(DireccionService direccionService) {
        this.direccionService = direccionService;
    }

    /**
     * HU-04: lista las direcciones de envío del cliente que hace la petición.
     *
     * @param cliente usuario de la sesión; Spring lo rellena solo y su nombre es el id del usuario
     * @return 200 con sus direcciones, de la más reciente a la más antigua (vacía si no tiene)
     */
    @GetMapping
    @PreAuthorize("hasRole('CLIENTE')")
    public List<DireccionRespuesta> listarMisDirecciones(Principal cliente) {
        // El id se toma de la sesión y no de la URL: así nadie puede pedir las direcciones de otro cliente
        return direccionService.listarDireccionesDelCliente(cliente.getName());
    }

    /**
     * HU-05: guarda una dirección nueva en la cuenta del cliente que hace la petición.
     *
     * {@code @Valid} comprueba las reglas de DireccionPeticion antes de entrar al método:
     * si algún dato no es válido responde 400 con el mensaje del error y no se guarda nada.
     *
     * @param peticion datos del formulario (JSON del cuerpo de la petición)
     * @param cliente  usuario de la sesión; su nombre es el id del usuario
     * @return 201 (creada) con la dirección guardada, ya con su id
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('CLIENTE')")
    public DireccionRespuesta crearDireccion(@Valid @RequestBody DireccionPeticion peticion, Principal cliente) {
        // Igual que al listar: la dirección se guarda siempre a nombre del cliente de la sesión
        return direccionService.crearDireccion(cliente.getName(), peticion);
    }

    /**
     * HU-08: cambia los datos de una dirección del cliente que hace la petición.
     * {@code @Valid} aplica las mismas reglas que al añadir (400 si algún dato no vale).
     *
     * @param id       id de la dirección (de la URL)
     * @param peticion datos nuevos del formulario
     * @param cliente  usuario de la sesión; su nombre es el id del usuario
     * @return 200 con la dirección modificada (404 si no es suya, 409 si está en un pedido pagado sin finalizar)
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('CLIENTE')")
    public DireccionRespuesta modificarDireccion(@PathVariable String id,
            @Valid @RequestBody DireccionPeticion peticion, Principal cliente) {
        // La dirección se busca entre las del cliente de la sesión: el id de la URL solo dice cuál de ellas
        return direccionService.modificarDireccion(cliente.getName(), id, peticion);
    }

    /**
     * HU-09: elimina una dirección del cliente que hace la petición.
     *
     * @param id      id de la dirección (de la URL)
     * @param cliente usuario de la sesión; su nombre es el id del usuario
     */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('CLIENTE')")
    public void eliminarDireccion(@PathVariable String id, Principal cliente) {
        // 204 (sin contenido) si se borra; 404 si no es suya; 409 si está en un pedido pagado sin finalizar
        direccionService.eliminarDireccion(cliente.getName(), id);
    }
}
