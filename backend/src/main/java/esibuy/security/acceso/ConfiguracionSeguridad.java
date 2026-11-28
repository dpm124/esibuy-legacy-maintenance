package esibuy.security.acceso;

import static org.springframework.security.config.Customizer.withDefaults;

import java.util.LinkedHashMap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.DelegatingAuthenticationEntryPoint;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

import esibuy.identidad.repository.UsuarioRepository;
import esibuy.identidad.service.SesionService;

/**
 * Única configuración de seguridad de ESIBuy (RBAC).
 *
 * Cómo funciona:
 * 1. El login (POST /api/usuarios/iniciar-sesion) devuelve un token y guarda su
 * hash en la colección "sesiones".
 * 2. El frontend envía ese token en cada petición: "Authorization: Bearer
 * <token>".
 * 3. {@link FiltroAutenticacionSesion} comprueba que la sesión sigue vigente
 * (HU-07) y que el usuario está ACTIVO,
 * y le asigna su rol (ROLE_ADMIN, ROLE_VENDEDOR o ROLE_CLIENTE).
 * 4. Las reglas de abajo deciden qué rol puede usar cada parte de la API.
 * Al cerrar sesión (HU-07) la sesión se marca como inactiva y el token deja de
 * servir aunque alguien lo guarde.
 */
@Configuration
@EnableMethodSecurity
public class ConfiguracionSeguridad {

    private static final String ROLE_VENDEDOR = "VENDEDOR";
    private static final String ROLE_CLIENTE = "CLIENTE";
    private static final String RUTA_VENDEDOR_MI_CUENTA = "/api/vendedores/mi-cuenta";

    /**
     * HDU 399 / Tarea 401: política CSP de la API. Sus respuestas son JSON o imágenes, nunca páginas con scripts,
     * así que no se permite cargar nada desde ningún origen ni incrustar la API en otra página.
     */
    static final String POLITICA_CSP_API =
            "default-src 'none'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'";

    /**
     * Qué: Configura la cadena de seguridad HTTP.
     * Para qué: Proteger los endpoints según la sesión y el rol requerido.
     * Cómo: Define rutas públicas y reglas de autorización, usa sesiones sin estado e incorpora el filtro de sesión.
     * HDU 399 / Tarea 401: añade HSTS (solo en respuestas por HTTPS) y la política CSP de la API a todas las respuestas.
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   SesionService sesionService,
                                                   UsuarioRepository usuarioRepository,
                                                   @Value("${esibuy.seguridad.hsts-max-age}") long hstsMaxAge){
        LinkedHashMap<RequestMatcher, AuthenticationEntryPoint> puntosEntrada = new LinkedHashMap<>();
        puntosEntrada.put(
                PathPatternRequestMatcher.withDefaults().matcher("/api/admin/estadisticas/**"),
                new HttpStatusEntryPoint(HttpStatus.FORBIDDEN));
        DelegatingAuthenticationEntryPoint puntoEntrada = new DelegatingAuthenticationEntryPoint(puntosEntrada);
        puntoEntrada.setDefaultEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED));

        http
            .cors(withDefaults())
            .csrf(AbstractHttpConfigurer::disable)
            .formLogin(AbstractHttpConfigurer::disable)
            .httpBasic(AbstractHttpConfigurer::disable)
            .sessionManagement(sesion -> sesion.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .headers(cabeceras -> cabeceras
                .httpStrictTransportSecurity(hsts -> hsts
                    .includeSubDomains(true)
                    .maxAgeInSeconds(hstsMaxAge))
                .contentSecurityPolicy(csp -> csp.policyDirectives(POLITICA_CSP_API)))
            .authorizeHttpRequests(auth -> auth
                // Inicio de sesión antiguo: prohibido.
                .requestMatchers(HttpMethod.POST, "/api/usuarios/iniciar-sesion").denyAll()
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                // Públicas: entrar, registrarse, cerrar/consultar sesión y la lista de categorías del registro
                .requestMatchers("/api/registro/**").permitAll()
                // HU-06: recuperación de contraseña.
                .requestMatchers(
                        HttpMethod.POST,
                        "/api/contrasenas/recuperacion/solicitar",
                        "/api/contrasenas/recuperacion/restablecer"
                ).permitAll()
                .requestMatchers("/imagenes/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/imagenes/perfiles/**", "/api/imagenes/productos/**").permitAll()
                // HU-07: cerrar sesión y consultar la sesión actual funcionan con el propio token (o sin él).
                .requestMatchers(HttpMethod.POST, "/api/sesiones/cerrar").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/sesiones/actual").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/categorias/publicas").permitAll()
                .requestMatchers("/actuator/health", "/error").permitAll()
                // Perfil del cliente y categorías favoritas (HU-03, HU-35, HDU 48.1)
                .requestMatchers("/api/perfil", "/api/perfil/**").hasRole(ROLE_CLIENTE)
                // Administración: usuarios, categorías (HU-26) y consulta de productos en solo lectura
                .requestMatchers("/api/usuarios/**", "/api/categorias/**", "/api/admin/**").hasRole("ADMIN")
                // Valoración de productos (HU-19): consultar y valorar desde el detalle del catálogo
                .requestMatchers("/api/productos/catalogo/{id}/valoracion").hasRole(ROLE_CLIENTE)
                // HU-16: búsqueda y filtrado del catálogo.
                .requestMatchers(
                        HttpMethod.GET,
                        "/api/productos/catalogo/buscar")
                .hasRole(ROLE_CLIENTE)
                // Catálogo de cliente (HU-15)
                .requestMatchers(HttpMethod.GET, "/api/productos/catalogo").hasRole(ROLE_CLIENTE)
                // Detalle de producto desde el catálogo (HU-17)
                .requestMatchers(HttpMethod.GET, "/api/productos/catalogo/{id}").hasRole(ROLE_CLIENTE)
                // Detalle de producto propio del vendedor (HU-18)
                .requestMatchers(HttpMethod.GET, "/api/productos/mis-productos/{id}").hasRole(ROLE_VENDEDOR)
                // Modificación de producto propio del vendedor (HU-47)
                .requestMatchers(HttpMethod.PUT, "/api/productos/mis-productos/{id}").hasRole(ROLE_VENDEDOR)
                // Cambio de disponibilidad de producto propio (HU-48)
                .requestMatchers(
                        HttpMethod.PATCH,
                        "/api/productos/mis-productos/{id}/disponibilidad"
                ).hasRole(ROLE_VENDEDOR)
                // Vendedor: sus productos
                .requestMatchers("/api/productos/**").hasRole(ROLE_VENDEDOR)
                // HU-37: baja de la cuenta del vendedor autenticado.
                .requestMatchers(
                        HttpMethod.DELETE,
                        RUTA_VENDEDOR_MI_CUENTA
                ).hasRole(ROLE_VENDEDOR)
                // HDU 332: consulta y edición del perfil del vendedor autenticado.
                .requestMatchers(
                        HttpMethod.GET,
                        RUTA_VENDEDOR_MI_CUENTA
                ).hasRole(ROLE_VENDEDOR)
                .requestMatchers(
                        HttpMethod.PUT,
                        RUTA_VENDEDOR_MI_CUENTA
                ).hasRole(ROLE_VENDEDOR)
                .requestMatchers(HttpMethod.POST, "/api/autenticacion-mfa/iniciar").permitAll()
                .requestMatchers(HttpMethod.POST,
                        "/api/autenticacion-mfa/correo-inicial/solicitar",
                        "/api/autenticacion-mfa/correo-inicial/confirmar"
                    ).permitAll()
                .requestMatchers(HttpMethod.POST,
                        "/api/autenticacion-mfa/totp/preparar",
                        "/api/autenticacion-mfa/totp/confirmar"
                    ).permitAll()
                .requestMatchers(HttpMethod.POST, "/api/autenticacion-mfa/totp/verificar").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/autenticacion-mfa/continuar").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/autenticacion-mfa/tercer-factor/confirmar").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/autenticacion-mfa/finalizar").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/autenticacion-mfa/tercer-factor/reintentar-envio").permitAll()

                // Listas de favoritos del cliente.
                .requestMatchers("/api/listas/**").hasRole(ROLE_CLIENTE)

                // Alertas de producto nuevo en categorías favoritas (PBI 292).
                .requestMatchers("/api/alertas", "/api/alertas/**").hasRole(ROLE_CLIENTE)

                // Direcciones, métodos de pago, cesta y pedidos del cliente.
                .requestMatchers(
                        "/api/direcciones", "/api/direcciones/**",
                        "/api/metodos-pago", "/api/metodos-pago/**",
                        "/api/cesta", "/api/cesta/**",
                        "/api/pedidos", "/api/pedidos/**"
                ).hasRole(ROLE_CLIENTE)

                // Gestión de pedidos del vendedor.
                .requestMatchers(
                        "/api/vendedor/pedidos",
                        "/api/vendedor/pedidos/**"
                ).hasRole(ROLE_VENDEDOR)

                // Estadísticas de la tienda del vendedor (HDU 22.1).
                .requestMatchers("/api/vendedor/estadisticas/**").hasRole(ROLE_VENDEDOR)

                // Valoraciones de los productos del vendedor (PBI 286).
                .requestMatchers(HttpMethod.GET, "/api/vendedor/valoraciones").hasRole(ROLE_VENDEDOR)

                // Cualquier otra ruta queda prohibida.
                .anyRequest().denyAll())
            .exceptionHandling(errores -> errores
                // HDU 45.1 requiere 403 en el ranking anónimo; el resto de rutas conserva el 401.
                .authenticationEntryPoint(puntoEntrada))
            .addFilterBefore(new FiltroAutenticacionSesion(sesionService, usuarioRepository),
                    UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
