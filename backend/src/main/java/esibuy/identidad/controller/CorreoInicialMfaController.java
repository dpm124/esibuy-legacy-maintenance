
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

import esibuy.identidad.dto.ConfirmacionCorreoInicialMfaDTO;
import esibuy.identidad.dto.SolicitudCorreoInicialMfaDTO;
import esibuy.identidad.service.AutenticacionPendienteService;
import esibuy.identidad.service.EnvioCodigoCorreoService;
import esibuy.security.correo.FinalidadCodigoCorreo;

/**
 * Gestiona la confirmación inicial del correo
 * necesaria para configurar TOTP.
 *
 * No concede sesiones autenticadas.
 */
@RestController
@RequestMapping("/api/autenticacion-mfa/correo-inicial")
public class CorreoInicialMfaController {

    private static final FinalidadCodigoCorreo FINALIDAD =
            FinalidadCodigoCorreo.VINCULACION_TOTP;

    private final EnvioCodigoCorreoService envios;
    private final AutenticacionPendienteService procesos;

    public CorreoInicialMfaController(
            EnvioCodigoCorreoService envios,
            AutenticacionPendienteService procesos) {

        this.envios = envios;
        this.procesos = procesos;
    }

    /**
     * Qué: Solicita el envío de un código OTP al correo registrado.
     * Para qué: Confirmar el correo antes de vincular el autenticador TOTP.
     * Cómo: Valida el token, delega la emisión y traduce los fallos de correo
     * o de estado del proceso a respuestas HTTP.
     */
    @PostMapping("/solicitar")
    public ResponseEntity<Void> solicitar(
            @RequestBody SolicitudCorreoInicialMfaDTO solicitud) {

        String token = obtenerToken(
                solicitud == null ? null : solicitud.tokenProceso());

        try {
            envios.enviarCodigo(token, FINALIDAD);

        } catch (MailException excepcion) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "No se pudo enviar el código de verificación");

        } catch (IllegalStateException excepcion) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "No se puede emitir un código para este proceso");
        }

        return ResponseEntity.noContent()
                .cacheControl(CacheControl.noStore())
                .build();
    }

    /**
     * Qué: Comprueba y consume el código inicial de correo.
     * Para qué: Permitir que un proceso verificado avance a la configuración TOTP.
     * Cómo: Valida el token, delega la comprobación y responde 401 si no se verifica.
     */
    @PostMapping("/confirmar")
    public ResponseEntity<Void> confirmar(
            @RequestBody ConfirmacionCorreoInicialMfaDTO solicitud) {

        String token = obtenerToken(
                solicitud == null ? null : solicitud.tokenProceso());

        boolean verificado = procesos.validarYConsumirCodigoCorreo(
                token,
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

    /**
     * Qué: Valida el token temporal recibido en la solicitud.
     * Para qué: Evitar operaciones de correo sin un identificador de proceso.
     * Cómo: Rechaza los valores nulos o vacíos con HTTP 400 y devuelve el token válido.
     */
    private static String obtenerToken(String token) {
        if (token == null || token.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El token temporal es obligatorio");
        }

        return token;
    }
}
