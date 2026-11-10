
package esibuy.identidad.controller;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import esibuy.identidad.dto.FinalizacionMfaSolicitudDTO;
import esibuy.identidad.dto.LoginRespuestaDTO;
import esibuy.identidad.service.FinalizacionMfaService;

/**
 * Expone la finalización de la autenticación multifactor.
 *
 * Solo devuelve una sesión cuando el proceso ha superado
 * todos los factores exigidos.
 */
@RestController
@RequestMapping("/api/autenticacion-mfa")
public class FinalizacionMfaController {

    private final FinalizacionMfaService finalizacion;

    public FinalizacionMfaController(
            FinalizacionMfaService finalizacion) {

        this.finalizacion = finalizacion;
    }

    /**
     * Qué: Finaliza un proceso MFA y devuelve la sesión autenticada.
     * Para qué: Conceder acceso solo después de superar los factores exigidos.
     * Cómo: Valida el token, delega la finalización y devuelve la sesión sin caché;
     * si el estado no permite finalizar, responde con un conflicto.
     *
     * @param solicitud token temporal de autenticación
     * @return respuesta con el token de sesión
     */
    @PostMapping("/finalizar")
    public ResponseEntity<LoginRespuestaDTO> finalizar(
            @RequestBody FinalizacionMfaSolicitudDTO solicitud) {

        if (solicitud == null
                || solicitud.tokenProceso() == null
                || solicitud.tokenProceso().isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El token temporal es obligatorio");
        }

        LoginRespuestaDTO respuesta;

        try {
            respuesta = finalizacion.finalizar(
                    solicitud.tokenProceso());

        } catch (IllegalStateException excepcion) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "No se puede finalizar el proceso MFA");
        }

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(respuesta);
    }
}
