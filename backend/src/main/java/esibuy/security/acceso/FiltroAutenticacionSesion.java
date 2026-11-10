package esibuy.security.acceso;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.UsuarioRepository;
import esibuy.identidad.service.SesionService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Identifica al usuario de cada petición a partir de "Authorization: Bearer &lt;token&gt;".
 *
 * Solo autentica si la sesión del token está activa y sin caducar (HU-07: tras cerrar sesión ya no vale)
 * y si el usuario sigue ACTIVO (un usuario bloqueado pierde el acceso aunque tuviera sesión abierta).
 * El nombre de la autenticación es el id del usuario y la autoridad es su rol: ROLE_ADMIN, ROLE_VENDEDOR, ROLE_CLIENTE.
 *
 * No es un @Component a propósito: así Spring Boot no lo registra dos veces como filtro y
 * los tests @WebMvcTest no necesitan sus dependencias.
 */
public class FiltroAutenticacionSesion extends OncePerRequestFilter {

    private static final String PREFIJO_BEARER = "Bearer ";
    private static final String PREFIJO_ROL = "ROLE_";

    private final SesionService sesionService;
    private final UsuarioRepository usuarioRepository;

    public FiltroAutenticacionSesion(SesionService sesionService, UsuarioRepository usuarioRepository) {
        this.sesionService = sesionService;
        this.usuarioRepository = usuarioRepository;
    }

    /**
     * Los endpoints públicos de sesiones gestionan
     * directamente su token desde SesionController.
     *
     * Evita validar y renovar dos veces la actividad.
     */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest peticion) {
        String ruta = peticion.getServletPath();

        return "/api/sesiones/actual".equals(ruta)
                || "/api/sesiones/cerrar".equals(ruta);
    }

    /**
     * Qué: Procesa la autenticación de una petición.
     * Para qué: Asociar al contexto de seguridad una sesión válida de un usuario activo.
     * Cómo: Extrae el token, busca sesión y usuario, comprueba estado y rol y continúa la cadena.
     */
    @Override
    protected void doFilterInternal(HttpServletRequest peticion, HttpServletResponse respuesta, FilterChain cadena)
            throws ServletException, IOException {
        extraerToken(peticion.getHeader(HttpHeaders.AUTHORIZATION))
                .flatMap(sesionService::buscarSesionVigente)
                .flatMap(sesion -> usuarioRepository.findById(sesion.getUsuarioId()))
                .filter(Usuario::estaActivo)
                .filter(usuario -> usuario.getRol() != null)
                .ifPresent(FiltroAutenticacionSesion::autenticar);

        cadena.doFilter(peticion, respuesta);
    }

    /**
     * Qué: Establece la autenticación del usuario.
     * Para qué: Permitir a Spring Security aplicar las reglas basadas en roles.
     * Cómo: Crea una autenticación con su identificador y autoridad y la guarda en el contexto.
     */
    private static void autenticar(Usuario usuario) {
        UsernamePasswordAuthenticationToken autenticacion = new UsernamePasswordAuthenticationToken(
                usuario.getId(),
                null,
                List.of(new SimpleGrantedAuthority(PREFIJO_ROL + usuario.getRol().name())));
        SecurityContextHolder.getContext().setAuthentication(autenticacion);
    }

    /**
     * Qué: Extrae el token de la cabecera de autorización.
     * Para qué: Consultar la sesión asociada a un token Bearer.
     * Cómo: Comprueba el prefijo, elimina espacios y devuelve vacío si no hay token.
     */
    private static Optional<String> extraerToken(String cabecera) {
        if (cabecera == null || !cabecera.startsWith(PREFIJO_BEARER)) {
            return Optional.empty();
        }
        String token = cabecera.substring(PREFIJO_BEARER.length()).trim();
        return token.isEmpty() ? Optional.empty() : Optional.of(token);
    }
}
