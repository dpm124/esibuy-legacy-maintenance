
package esibuy.identidad.controller;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import esibuy.identidad.dto.VerificacionSegundoFactorMfaDTO;
import esibuy.identidad.service.VerificacionTotpService;

/**
 * Gestiona la verificación del segundo factor TOTP
 * durante el inicio de sesión.
 *
 * No crea sesiones definitivas ni concede permisos.
 */
@RestController
@RequestMapping("/api/autenticacion-mfa/totp")
public class VerificacionTotpController {

    private final VerificacionTotpService verificacionTotp;

    public VerificacionTotpController(
            VerificacionTotpService verificacionTotp) {

        this.verificacionTotp = verificacionTotp;
    }

    /**
     * Qué: Comprueba el código TOTP del autenticador.
     * Para qué: Verificar el segundo factor sin crear todavía una sesión.
     * Cómo: Valida el token y delega la comprobación, el control de intentos
     * y la prevención de reutilización en el servicio correspondiente.
     *
     * @param solicitud token temporal y código TOTP
     * @return 204 si se verifica correctamente
     */
    @PostMapping("/verificar")
    public ResponseEntity<Void> verificar(
            @RequestBody VerificacionSegundoFactorMfaDTO solicitud) {

        if (solicitud == null
                || solicitud.tokenProceso() == null
                || solicitud.tokenProceso().isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El token temporal es obligatorio");
        }

        boolean verificado =
                verificacionTotp.verificarSegundoFactor(
                        solicitud.tokenProceso(),
                        solicitud.codigo());

        if (!verificado) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Código o proceso TOTP no válido");
        }

        return ResponseEntity.noContent()
                .cacheControl(CacheControl.noStore())
                .build();
    }
}
