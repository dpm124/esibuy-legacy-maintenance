
package esibuy.identidad.controller;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import esibuy.identidad.dto.VerificacionTercerFactorMfaDTO;
import esibuy.identidad.service.AutenticacionPendienteService;
import esibuy.security.correo.FinalidadCodigoCorreo;

/**
 * Gestiona la confirmación del tercer factor MFA.
 *
 * La verificación se realiza sobre un proceso temporal.
 * Este controlador no crea sesiones definitivas.
 */
@RestController
@RequestMapping("/api/autenticacion-mfa/tercer-factor")
public class TercerFactorMfaController {

    private static final FinalidadCodigoCorreo FINALIDAD =
            FinalidadCodigoCorreo.TERCER_FACTOR;

    private final AutenticacionPendienteService procesos;

    public TercerFactorMfaController(
            AutenticacionPendienteService procesos) {

        this.procesos = procesos;
    }

    /**
     * Qué: Verifica y consume un OTP del tercer factor.
     * Para qué: Confirmar el factor adicional antes de finalizar la autenticación.
     * Cómo: Valida el token y delega la comprobación del estado, caducidad,
     * intentos fallidos y uso único; devuelve 401 si no se verifica.
     *
     * @param solicitud token temporal y código OTP
     * @return 204 si el tercer factor queda verificado
     */
    @PostMapping("/confirmar")
    public ResponseEntity<Void> confirmar(
            @RequestBody VerificacionTercerFactorMfaDTO solicitud) {

        if (solicitud == null
                || solicitud.tokenProceso() == null
                || solicitud.tokenProceso().isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El token temporal es obligatorio");
        }

        boolean verificado =
                procesos.validarYConsumirCodigoCorreo(
                        solicitud.tokenProceso(),
                        FINALIDAD,
                        solicitud.codigo());

        if (!verificado) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Código o proceso de verificación no válido");
        }

        return ResponseEntity.noContent()
                .cacheControl(CacheControl.noStore())
                .build();
    }
}
