
package esibuy.identidad.controller;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import esibuy.identidad.dto.ConfirmacionVinculacionTotpDTO;
import esibuy.identidad.dto.PreparacionVinculacionTotpDTO;
import esibuy.identidad.dto.VinculacionTotpPreparada;
import esibuy.identidad.service.VinculacionTotpService;

/**
 * Expone las operaciones de vinculación de un
 * autenticador TOTP durante el proceso MFA.
 *
 * No genera sesiones definitivas.
 */
@RestController
@RequestMapping("/api/autenticacion-mfa/totp")
public class VinculacionTotpController {

    private static final Logger LOG =
            LoggerFactory.getLogger(VinculacionTotpController.class);

    private final VinculacionTotpService vinculacion;

    public VinculacionTotpController(
            VinculacionTotpService vinculacion) {

        this.vinculacion = vinculacion;
    }

    /**
     * Qué: Prepara una configuración TOTP pendiente y devuelve su URI.
     * Para qué: Permitir que el usuario vincule una aplicación autenticadora.
     * Cómo: Valida el token, delega la preparación y deshabilita la caché porque
     * la URI contiene el secreto; ante un estado inválido registra un motivo seguro.
     */
    @PostMapping("/preparar")
    public ResponseEntity<VinculacionTotpPreparada> preparar(
            @RequestBody PreparacionVinculacionTotpDTO solicitud) {

        String token = validarToken(
                solicitud == null ? null : solicitud.tokenProceso());

        try {
            VinculacionTotpPreparada resultado =
                    vinculacion.prepararVinculacion(token);

            return ResponseEntity.ok()
                    .cacheControl(CacheControl.noStore())
                    .body(resultado);

        } catch (IllegalStateException excepcion) {
            LOG.warn("No se pudo preparar la vinculacion TOTP: {}",
                    motivoSeguro(excepcion.getMessage()));
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "No se puede preparar la vinculación TOTP");
        }
    }

    /**
     * Qué: Clasifica una excepción de preparación TOTP en una categoría segura.
     * Para qué: Facilitar el diagnóstico sin registrar mensajes desconocidos o sensibles.
     * Cómo: Compara el mensaje con una lista de motivos conocidos y usa una categoría
     * genérica cuando no hay coincidencia.
     */
    static String motivoSeguro(String mensaje) {
        if (mensaje == null) {
            return "causa desconocida";
        }

        return switch (mensaje) {
            case "Proceso de vinculación no válido" -> "proceso no vigente o estado incorrecto";
            case "No se puede configurar el autenticador",
                 "El usuario no tiene un correo válido" -> "usuario no disponible";
            case "La configuración no está disponible para este proceso" ->
                    "configuracion pendiente de otro proceso";
            case "El autenticador ya está configurado" -> "configuracion ya activa";
            case "No se puede recuperar la configuración TOTP",
                 "No se pudo recuperar la configuración TOTP" -> "no se pudo recuperar configuracion pendiente";
            case "La clave de cifrado TOTP no está configurada" -> "clave TOTP no configurada";
            case "No se pudo cifrar el secreto TOTP" -> "fallo al cifrar secreto TOTP";
            case "No se pudo descifrar el secreto TOTP" -> "fallo al descifrar secreto TOTP";
            default -> "causa desconocida";
        };
    }

    /**
     * Qué: Confirma la vinculación del autenticador mediante un código TOTP.
     * Para qué: Activar la configuración solo cuando el usuario puede generar códigos válidos.
     * Cómo: Valida token y código, delega la confirmación y responde 401 si no se verifica.
     */
    @PostMapping("/confirmar")
    public ResponseEntity<Void> confirmar(
            @RequestBody ConfirmacionVinculacionTotpDTO solicitud) {

        String token = validarToken(
                solicitud == null ? null : solicitud.tokenProceso());

        if (solicitud.codigo() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El código TOTP es obligatorio");
        }

        boolean confirmado = vinculacion.confirmarVinculacion(
                token, solicitud.codigo());

        if (!confirmado) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Código o proceso TOTP no válido");
        }

        return ResponseEntity.noContent()
                .cacheControl(CacheControl.noStore())
                .build();
    }

    /**
     * Qué: Valida el token temporal recibido para la vinculación.
     * Para qué: Exigir un identificador de proceso antes de preparar o confirmar TOTP.
     * Cómo: Rechaza los valores nulos o vacíos con HTTP 400 y devuelve el token válido.
     */
    private static String validarToken(String token) {
        if (token == null || token.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El token temporal es obligatorio");
        }

        return token;
    }
}
