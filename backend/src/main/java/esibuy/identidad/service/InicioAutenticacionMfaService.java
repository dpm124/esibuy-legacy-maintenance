package esibuy.identidad.service;

import org.springframework.stereotype.Service;

import esibuy.identidad.dto.ProcesoAutenticacionCreado;
import esibuy.identidad.dto.SesionCreada;
import esibuy.identidad.model.ConfiguracionTotp;
import esibuy.identidad.model.EstadoAutenticacion;
import esibuy.identidad.model.RolUsuario;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.ConfiguracionTotpRepository;
import esibuy.security.correo.FinalidadCodigoCorreo;

/**
 * Coordina el comienzo de un proceso de autenticación MFA o expedición directa de JWT.
 *
 * Si el cliente tiene los factores adicionales inactivos, expide la sesión definitiva directamente.
 * Si los tiene activos, requiere la verificación adicional.
 */
@Service
public class InicioAutenticacionMfaService {

    private final LoginService loginService;
    private final ConfiguracionTotpRepository configuracionesTotp;
    private final AutenticacionPendienteService procesos;
    private final SesionService sesionService;
    private final PoliticaTercerFactorService politica;
    private final EnvioCodigoCorreoService envios;

    public InicioAutenticacionMfaService(
            LoginService loginService,
            ConfiguracionTotpRepository configuracionesTotp,
            AutenticacionPendienteService procesos,
            SesionService sesionService,
            PoliticaTercerFactorService politica,
            EnvioCodigoCorreoService envios) {

        this.loginService = loginService;
        this.configuracionesTotp = configuracionesTotp;
        this.procesos = procesos;
        this.sesionService = sesionService;
        this.politica = politica;
        this.envios = envios;
    }

    /**
     * Valida credenciales e inicia el acceso.
     *
     * Si es CLIENTE y tiene los factores adicionales desactivados, expide la sesión directamente.
     * Si los tiene activos, inicia el proceso MFA correspondiente.
     */
    public ProcesoAutenticacionCreado iniciarAutenticacion(
            String correo,
            String contrasena,
            String direccionIp) {

        Usuario usuario =
                loginService.validarCredenciales(correo, contrasena, direccionIp);

        // Los usuarios con rol CLIENTE eligen voluntariamente si activan 2FA y 3FA
        if (usuario.getRol() == RolUsuario.CLIENTE) {
            boolean segundoFactorActivo = usuario.isSegundoFactorTotpHabilitado();
            boolean tercerFactorActivo = politica.requiereTercerFactor(usuario);

            // Si ambos factores están inactivos, expedir el token JWT directamente
            if (!segundoFactorActivo && !tercerFactorActivo) {
                SesionCreada sesion = sesionService.iniciarSesion(usuario.getId());
                String nombre = (usuario.getNombre() != null && !usuario.getNombre().isBlank())
                        ? usuario.getNombre()
                        : usuario.getEmail();

                return new ProcesoAutenticacionCreado(
                        sesion.token(),
                        usuario.getRol().name(),
                        usuario.getEmail(),
                        nombre,
                        usuario.getImagen());
            }

            // Si el segundo factor está activo, solicitar TOTP (o configuración si no lo ha configurado)
            if (segundoFactorActivo) {
                boolean totpActivo = configuracionesTotp
                        .findByUsuarioId(usuario.getId())
                        .filter(ConfiguracionTotp::estaActiva)
                        .isPresent();

                EstadoAutenticacion estadoInicial = totpActivo
                        ? EstadoAutenticacion.SEGUNDO_FACTOR_PENDIENTE
                        : EstadoAutenticacion
                                .CONFIRMACION_CORREO_CONFIGURACION_PENDIENTE;

                return procesos.iniciarProceso(
                        usuario.getId(),
                        estadoInicial);
            }

            // Si 2FA está inactivo pero 3FA está activo, pasar directamente al tercer factor
            ProcesoAutenticacionCreado proceso = procesos.iniciarProceso(
                    usuario.getId(),
                    EstadoAutenticacion.TERCER_FACTOR_PENDIENTE);

            envios.enviarCodigo(
                    proceso.tokenProceso(),
                    FinalidadCodigoCorreo.TERCER_FACTOR);

            return proceso;
        }

        // Para administradores y otros roles con MFA obligatorio:
        boolean totpActivo = configuracionesTotp
                .findByUsuarioId(usuario.getId())
                .filter(ConfiguracionTotp::estaActiva)
                .isPresent();

        EstadoAutenticacion estadoInicial = totpActivo
                ? EstadoAutenticacion.SEGUNDO_FACTOR_PENDIENTE
                : EstadoAutenticacion
                        .CONFIRMACION_CORREO_CONFIGURACION_PENDIENTE;

        return procesos.iniciarProceso(
                usuario.getId(),
                estadoInicial);
    }
}
