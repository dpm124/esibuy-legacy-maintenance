package esibuy.identidad.controller;

import esibuy.exception.RespuestaError;
import esibuy.identidad.dto.SesionActiva;
import esibuy.identidad.service.SesionService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Optional;

@RestController
@RequestMapping("/api/sesiones")
public class SesionController {

    private static final String PREFIJO_BEARER = "Bearer ";
    private static final String MENSAJE_SESION_TERMINADA = "La sesión ha terminado. Inicia sesión de nuevo.";

    private final SesionService sesionService;

    public SesionController(SesionService sesionService) {
        this.sesionService = sesionService;
    }

    /**
     * HU-07: cierra la sesión del token enviado en la cabecera Authorization.
     * Responde siempre 204: cerrar sesión nunca debe fallar para el usuario.
     */
    @PostMapping("/cerrar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cerrarSesion(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String autorizacion) {
        extraerToken(autorizacion).ifPresent(sesionService::cerrarSesion);
    }

    /**
     * TDD · HU-07 (ciclo 3): indica si el token sigue sirviendo para entrar.
     * 200 con la sesión si es vigente; 401 si se cerró, caducó o no se envió (hay que iniciar sesión de nuevo).
     */
    @GetMapping("/actual")
    public ResponseEntity<Object> consultarSesionActual(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String autorizacion) {
        return extraerToken(autorizacion)
                .flatMap(sesionService::buscarSesionVigente)
                                .<ResponseEntity<Object>>map(sesion ->
                        ResponseEntity.ok(new SesionActiva(
                                sesion.getUsuarioId(),
                                sesion.getFechaExpiracion(),
                                sesionService.buscarRol(sesion.getUsuarioId()))))
                .orElseGet(SesionController::sesionTerminada);
    }

    /** TDD · HU-07 (refactor del ciclo 3): los dos endpoints leen el token de "Authorization: Bearer <token>". */
    private static Optional<String> extraerToken(String autorizacion) {
            if (autorizacion == null || !autorizacion.startsWith(PREFIJO_BEARER)) {
                return Optional.empty();
            }
            
            String token = autorizacion.substring(PREFIJO_BEARER.length()).trim();
            
            // Si tras limpiar los espacios no hay token, lo devolvemos vacío directamente
            return token.isEmpty() ? Optional.empty() : Optional.of(token);
        }


    /**
     * Qué: Construye la respuesta para una sesión no vigente.
     * Para qué: Indicar al cliente que debe iniciar sesión de nuevo.
     * Cómo: Devuelve el mensaje de sesión terminada con estado 401.
     */
    private static ResponseEntity<Object> sesionTerminada() {
        HttpStatus estado = HttpStatus.UNAUTHORIZED;
        return ResponseEntity.status(estado).body(new RespuestaError(estado.value(), MENSAJE_SESION_TERMINADA));
    }
}
