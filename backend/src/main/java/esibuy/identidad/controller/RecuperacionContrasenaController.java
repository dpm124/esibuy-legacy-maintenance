
package esibuy.identidad.controller;

import com.mongodb.MongoException;
import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import esibuy.identidad.dto.SolicitudRecuperacionDTO;
import esibuy.identidad.dto.RestablecimientoContrasenaDTO;
import esibuy.identidad.service.RecuperacionContrasenaService;

/**
 * HU-06: endpoints públicos para recuperar la contraseña.
 *
 * No generan sesiones ni permiten omitir los factores MFA.
 */
@RestController
@RequestMapping("/api/contrasenas/recuperacion")
public class RecuperacionContrasenaController {

    private final RecuperacionContrasenaService servicio;

    public RecuperacionContrasenaController(
            RecuperacionContrasenaService servicio) {
        this.servicio = servicio;
    }

    /**
     * Solicita el envío de un enlace de recuperación.
     *
     * Devuelve siempre la misma respuesta para correos
     * existentes e inexistentes.
     */
    @PostMapping("/solicitar")
    public ResponseEntity<Void> solicitar(
            @RequestBody SolicitudRecuperacionDTO solicitud,
            HttpServletRequest peticion) {

        servicio.solicitarRecuperacion(
                solicitud.email(),
                peticion.getRemoteAddr()
        );

        return ResponseEntity.accepted().build();
    }

    /**
     * Restablece la contraseña mediante un token temporal.
     *
     * Gestiona los conflictos de escritura de MongoDB
     * provocados por solicitudes concurrentes.
     */
    @PostMapping("/restablecer")
    public ResponseEntity<Void> restablecer(
            @RequestBody RestablecimientoContrasenaDTO solicitud) {

        try {
            servicio.restablecerContrasena(
                    solicitud.token(),
                    solicitud.nuevaContrasena()
            );
        } catch (RuntimeException excepcion) {

            if (esConflictoEscritura(excepcion)) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "No se pudo completar el restablecimiento. "
                        + "Inténtalo de nuevo.",
                        excepcion
                );
            }

            throw excepcion;
        }

        return ResponseEntity.noContent().build();
    }

    /**
     * Identifica el error 112 (WriteConflict) incluso
     * cuando Spring lo encapsula en otra excepción.
     */
    private boolean esConflictoEscritura(
            Throwable excepcion) {

        Throwable causa = excepcion;

        while (causa != null) {

            if (causa instanceof MongoException errorMongo
                    && errorMongo.getCode() == 112) {
                return true;
            }

            causa = causa.getCause();
        }

        return false;
    }
}
