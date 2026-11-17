package esibuy.identidad.dto;

import esibuy.identidad.model.RolUsuario;

import java.time.Instant;

/** TDD · HU-07 (ciclo 3): respuesta de GET /api/sesiones/actual cuando el token sigue siendo válido. */
public record SesionActiva(String usuarioId, Instant fechaExpiracion, RolUsuario rol) {
}