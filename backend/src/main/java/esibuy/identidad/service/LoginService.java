
package esibuy.identidad.service;


import java.util.Locale;
import java.util.Optional;

import java.time.Instant;
import org.springframework.http.HttpHeaders;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;

import org.springframework.web.server.ResponseStatusException;

import esibuy.identidad.model.EstadoUsuario;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.UsuarioRepository;

@Service
public class LoginService {

    static final String MENSAJE_CREDENCIALES = "Credenciales incorrectas";
    static final String MENSAJE_INACTIVO =
            "Su usuario está pendiente de verificación, le llegará un correo cuando ya esté verificado";
    static final String MENSAJE_BLOQUEADO =
            "Su usuario está bloqueado. Póngase en contacto con un administrador de ESIBuy";

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder codificadorContrasena;

    private final ControlIntentosAutenticacionService controlIntentos;

    LoginService(UsuarioRepository usuarioRepository,
                 PasswordEncoder codificadorContrasena,
                 ControlIntentosAutenticacionService controlIntentos) {
        this.usuarioRepository = usuarioRepository;
        this.codificadorContrasena = codificadorContrasena;
        this.controlIntentos = controlIntentos;
    }

    //NO BORRAR: se usa en el filtro de seguridad para validar credenciales y obtener el usuario
    public Usuario validarCredenciales(String correo, String contrasena, String direccionIp) {
        if (correo == null || correo.isBlank()
                || contrasena == null || contrasena.isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    MENSAJE_CREDENCIALES);
        }

        // El registro guarda los correos en minúsculas: se normaliza igual para encontrarlos
        String correoNormalizado = correo.trim().toLowerCase(Locale.ROOT);


        // 1. Evaluamos primero la IP: si está bloqueada, no se consume ni penaliza la cuenta
        boolean permitidoIp = controlIntentos.permitirIntento(
                ControlIntentosAutenticacionService.Factor.CONTRASENA_IP,
                direccionIp);

        if (!permitidoIp) {
            long segundosIp = controlIntentos.obtenerSegundosRestantesBloqueo(
                    ControlIntentosAutenticacionService.Factor.CONTRASENA_IP,
                    direccionIp);
            if (segundosIp <= 0) {
                segundosIp = 30;
            }
            final long finalSegundos = segundosIp;
            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Demasiados intentos. Inténtalo de nuevo en " + finalSegundos + " segundos") {
                @Override
                public HttpHeaders getHeaders() {
                    HttpHeaders headers = new HttpHeaders();
                    headers.set(
                            HttpHeaders.RETRY_AFTER,
                            String.valueOf(finalSegundos));
                    return headers;
                }
            };
        }

        // 2. Evaluamos la cuenta únicamente si la IP no está bloqueada
        boolean permitidoCuenta = controlIntentos.permitirIntento(
                ControlIntentosAutenticacionService.Factor.CONTRASENA,
                correoNormalizado);

        if (!permitidoCuenta) {
            long segundosCuenta = controlIntentos.obtenerSegundosRestantesBloqueo(
                    ControlIntentosAutenticacionService.Factor.CONTRASENA,
                    correoNormalizado);
            if (segundosCuenta <= 0) {
                segundosCuenta = 30;
            }
            final long finalSegundos = segundosCuenta;
            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Demasiados intentos. Inténtalo de nuevo en " + finalSegundos + " segundos") {
                @Override
                public HttpHeaders getHeaders() {
                    HttpHeaders headers = new HttpHeaders();
                    headers.set(
                            HttpHeaders.RETRY_AFTER,
                            String.valueOf(finalSegundos));
                    return headers;
                }
            };
        }



        Optional<Usuario> usuarioOpt = usuarioRepository.findByEmail(correoNormalizado);

        // Seguridad: Mensajería aséptica para no revelar si el correo existe o no
        if (usuarioOpt.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, MENSAJE_CREDENCIALES);
        }

        Usuario usuario = usuarioOpt.get();

        if (usuario.getPasswordHash() == null
                || !codificadorContrasena.matches(contrasena, usuario.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, MENSAJE_CREDENCIALES);
        }

        // Control de usuarios inactivos o bloqueados (credenciales correctas, pero sin acceso a la plataforma)
        if (usuario.getEstado() == EstadoUsuario.BLOQUEADO) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, MENSAJE_BLOQUEADO);
        }
        if (!usuario.estaActivo()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, MENSAJE_INACTIVO);
        }
        // No permitir autenticación sin un rol asignado.
        if (usuario.getRol() == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Tu cuenta no tiene un rol válido asignado");
        }

        // Reiniciar el contador por cuenta tras autenticarse correctamente.
        controlIntentos.reiniciarIntentos(
                ControlIntentosAutenticacionService.Factor.CONTRASENA,
                correoNormalizado);

        return usuario;
    }
}