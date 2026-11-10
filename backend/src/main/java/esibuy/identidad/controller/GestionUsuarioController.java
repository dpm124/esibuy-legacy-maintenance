package esibuy.identidad.controller;

import java.security.Principal;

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

import esibuy.identidad.dto.CrearAdministradorPeticion;
import esibuy.identidad.dto.EdicionUsuarioPeticion;
import esibuy.identidad.dto.UsuarioDetalleDto;
import esibuy.identidad.dto.UsuarioResumenDto;
import esibuy.identidad.service.AdministradorService;
import esibuy.identidad.service.EdicionUsuarioService;
import jakarta.validation.Valid;

/**
 * Gestión de usuarios por el administrador: crear administrador, darlo de baja
 * (HU-38) y consultar/editar
 * usuarios (HU-25). Todos los endpoints exigen rol ADMIN: lo comprueba
 * ConfiguracionSeguridad
 * (/api/usuarios/**) y, por seguridad en profundidad, @PreAuthorize. El
 * solicitante sale de la sesión,
 * nunca de una cabecera que el cliente pueda falsificar.
 */
@RestController
@RequestMapping("/api/usuarios")
public class GestionUsuarioController {

    private final AdministradorService administradorService;
    private final EdicionUsuarioService edicionUsuarioService;

    public GestionUsuarioController(AdministradorService administradorService,
            EdicionUsuarioService edicionUsuarioService) {
        this.administradorService = administradorService;
        this.edicionUsuarioService = edicionUsuarioService;
    }

    /**
     * Qué: Endpoint POST /api/usuarios/administradores: crea un administrador.
     * Para qué: Atender el botón "Crear admin" del panel de usuarios.
     * Cómo: Valida el cuerpo con @Valid (400 si es inválido), exige rol ADMIN y
     * delega en
     * AdministradorService; responde 201.
     */
    @PostMapping("/administradores")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public UsuarioResumenDto crearAdministrador(@Valid @RequestBody CrearAdministradorPeticion peticion) {
        return administradorService.crearAdministrador(peticion);
    }

    /**
     * Qué: Endpoint DELETE /api/usuarios/administradores/{id}: da de baja a un
     * administrador.
     * Para qué: Atender la baja de administradores desde el panel (HU-38).
     * Cómo: Exige rol ADMIN y pasa al servicio el id del objetivo y el de la sesión
     * (Principal, no una
     * cabecera falsificable) para impedir que alguien se dé de baja a sí mismo;
     * responde 204.
     */
    @DeleteMapping("/administradores/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('ADMIN')")
    public void darDeBajaAdministrador(@PathVariable String id, Principal solicitante) {
        administradorService.darDeBaja(id, solicitante.getName());
    }

    /**
     * Qué: Endpoint GET /api/usuarios/{id}: devuelve el detalle de un usuario.
     * Para qué: Cargar el formulario de edición del panel (HU-25).
     * Cómo: Exige rol ADMIN y delega en EdicionUsuarioService.obtenerDetalle.
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public UsuarioDetalleDto obtenerDetalle(@PathVariable String id) {
        return edicionUsuarioService.obtenerDetalle(id);
    }

    /**
     * Qué: Endpoint PUT /api/usuarios/{id}: modifica un usuario.
     * Para qué: Guardar los cambios del formulario de edición del panel (HU-25).
     * Cómo: Valida el cuerpo con @Valid, exige rol ADMIN y delega en
     * EdicionUsuarioService.actualizar.
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public UsuarioDetalleDto actualizarUsuario(@PathVariable String id,
            @Valid @RequestBody EdicionUsuarioPeticion peticion) {
        return edicionUsuarioService.actualizar(id, peticion);
    }
}
