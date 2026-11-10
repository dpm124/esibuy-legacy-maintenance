
package esibuy.identidad.controller;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import esibuy.identidad.dto.InicioMfaSolicitudDTO;
import esibuy.identidad.dto.ProcesoAutenticacionCreado;
import esibuy.identidad.service.InicioAutenticacionMfaService;

/**
 * Controlador REST de autenticación multifactor.
 *
 * Los procesos temporales no constituyen sesiones
 * autenticadas y no conceden permisos sobre ESIBuy.
 */
@RestController
@RequestMapping("/api/autenticacion-mfa")
public class AutenticacionMfaController {

    private final InicioAutenticacionMfaService inicioMfa;

    public AutenticacionMfaController(
            InicioAutenticacionMfaService inicioMfa) {

        this.inicioMfa = inicioMfa;
    }

    /**
     * Qué: Inicia un proceso de autenticación multifactor.
     * Para qué: Verificar el primer factor sin conceder una sesión definitiva.
     * Cómo: Valida las credenciales recibidas, delega el inicio en el servicio
     * y devuelve el proceso temporal con la caché deshabilitada.
     *
     * @param solicitud credenciales del usuario
     * @return identificador temporal y estado del proceso
     */
        @PostMapping("/iniciar")
        public ResponseEntity<ProcesoAutenticacionCreado> iniciar(
                @RequestBody InicioMfaSolicitudDTO solicitud,
                HttpServletRequest request) {

        if (solicitud == null
                || solicitud.correo() == null
                || solicitud.correo().isBlank()
                || solicitud.contrasena() == null
                || solicitud.contrasena().isBlank()) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Correo y contraseña son obligatorios");
        }

        ProcesoAutenticacionCreado proceso =
                inicioMfa.iniciarAutenticacion(
                        solicitud.correo(),
                        solicitud.contrasena(),
                        request.getRemoteAddr());

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(proceso);
        }

}
