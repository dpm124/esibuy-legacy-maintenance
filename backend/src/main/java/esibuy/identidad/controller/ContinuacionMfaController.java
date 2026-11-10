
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

import esibuy.identidad.dto.ContinuacionMfaRespuestaDTO;
import esibuy.identidad.dto.ContinuacionMfaSolicitudDTO;
import esibuy.identidad.dto.ResultadoContinuacionMfa;
import esibuy.identidad.service.ContinuacionMfaService;

/**
 * Expone la continuación del proceso de autenticación
 * después de verificar el segundo factor TOTP.
 *
 * No crea sesiones definitivas.
 */
@RestController
@RequestMapping("/api/autenticacion-mfa")
public class ContinuacionMfaController {

    private final ContinuacionMfaService continuacion;

    public ContinuacionMfaController(
            ContinuacionMfaService continuacion) {

        this.continuacion = continuacion;
    }

    /**
     * Qué: Determina el siguiente paso del proceso MFA tras verificar TOTP.
     * Para qué: Indicar si se necesita un tercer factor o se puede finalizar.
     * Cómo: Valida el token, consulta el servicio y traduce los errores de envío
     * o de estado a respuestas HTTP.
     *
     * @param solicitud token temporal del proceso MFA
     * @return siguiente paso de autenticación
     */
    @PostMapping("/continuar")
    public ResponseEntity<ContinuacionMfaRespuestaDTO> continuar(
            @RequestBody ContinuacionMfaSolicitudDTO solicitud) {

        if (solicitud == null
                || solicitud.tokenProceso() == null
                || solicitud.tokenProceso().isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El token temporal es obligatorio");
        }

        ResultadoContinuacionMfa resultado;

        try {
            resultado = continuacion.continuar(
                    solicitud.tokenProceso());

        } catch (MailException excepcion) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "No se pudo enviar el código del tercer factor");

        } catch (IllegalStateException excepcion) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "No se puede continuar este proceso MFA");
        }

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(new ContinuacionMfaRespuestaDTO(resultado));
    }
}
