
package esibuy.identidad.controller;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mail.MailException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import esibuy.identidad.dto.ContinuacionMfaSolicitudDTO;
import esibuy.identidad.service.EnvioCodigoCorreoService;
import esibuy.security.correo.FinalidadCodigoCorreo;

/**
 * Permite recuperar el envío del tercer factor
 * cuando ha fallado la entrega por correo.
 *
 * No verifica factores ni crea sesiones.
 */
@RestController
@RequestMapping("/api/autenticacion-mfa/tercer-factor")
public class ReintentoCorreoTercerFactorController {

    private final EnvioCodigoCorreoService envios;

    public ReintentoCorreoTercerFactorController(
            EnvioCodigoCorreoService envios) {
        this.envios = envios;
    }

    /**
     * Qué: Reintenta el envío por correo de un OTP del tercer factor.
     * Para qué: Permitir continuar la autenticación tras un fallo de entrega.
     * Cómo: Valida el token, delega el envío al servicio y traduce los fallos
     * de correo o de estado a respuestas HTTP.
     *
     * @param solicitud token temporal MFA
     * @return 204 cuando el envío ha finalizado
     */
    @PostMapping("/reintentar-envio")
    public ResponseEntity<Void> reintentarEnvio(
            @RequestBody ContinuacionMfaSolicitudDTO solicitud) {

        if (solicitud == null
                || solicitud.tokenProceso() == null
                || solicitud.tokenProceso().isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El token temporal es obligatorio");
        }

        try {
            envios.enviarCodigo(
                    solicitud.tokenProceso(),
                    FinalidadCodigoCorreo.TERCER_FACTOR);

        } catch (MailException error) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "No se pudo enviar el código de correo",
                    error);

        } catch (IllegalStateException error) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "No se puede reintentar el envío para este proceso",
                    error);
        }

        return ResponseEntity.noContent()
                .cacheControl(CacheControl.noStore())
                .build();
    }
}
