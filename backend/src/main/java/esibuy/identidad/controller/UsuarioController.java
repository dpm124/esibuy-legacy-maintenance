
package esibuy.identidad.controller;

import java.security.Principal;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import esibuy.identidad.dto.CambioEstadoUsuarioDto;
import esibuy.identidad.dto.UsuarioResumenDto;
import esibuy.identidad.service.UsuarioService;

@RestController
@RequestMapping("/api/usuarios")
@PreAuthorize("hasRole('ADMIN')")
public class UsuarioController {

    private final UsuarioService usuarioService;

    public UsuarioController(UsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }

    /**
     * Obtiene el listado de usuarios.
     * Solo puede acceder un administrador autenticado.
     */
    @GetMapping
    public ResponseEntity<List<UsuarioResumenDto>> obtenerUsuarios() {
        return ResponseEntity.ok(usuarioService.obtenerTodos());
    }

    /**
     * Cambia el estado de un usuario.
     * La identidad del solicitante se obtiene exclusivamente
     * de la sesión autenticada.
     */
    @PatchMapping("/{idUsuario}/estado")
    public ResponseEntity<UsuarioResumenDto> cambiarEstado(
            @PathVariable String idUsuario,
            Principal solicitante,
            @RequestBody CambioEstadoUsuarioDto cambioEstado) {

        UsuarioResumenDto usuario = usuarioService.cambiarEstado(
                idUsuario,
                solicitante.getName(),
                cambioEstado.estado());

        return ResponseEntity.ok(usuario);
    }
}
