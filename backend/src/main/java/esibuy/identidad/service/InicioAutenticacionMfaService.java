
package esibuy.identidad.service;

import org.springframework.stereotype.Service;

import esibuy.identidad.dto.ProcesoAutenticacionCreado;
import esibuy.identidad.model.ConfiguracionTotp;
import esibuy.identidad.model.EstadoAutenticacion;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.ConfiguracionTotpRepository;

/**
 * Coordina el comienzo de un proceso de autenticación MFA.
 *
 * Valida el primer factor y determina el siguiente paso.
 * No crea sesiones definitivas ni concede permisos.
 */
@Service
public class InicioAutenticacionMfaService {

    private final LoginService loginService;
    private final ConfiguracionTotpRepository configuracionesTotp;
    private final AutenticacionPendienteService procesos;

    public InicioAutenticacionMfaService(
            LoginService loginService,
            ConfiguracionTotpRepository configuracionesTotp,
            AutenticacionPendienteService procesos) {

        this.loginService = loginService;
        this.configuracionesTotp = configuracionesTotp;
        this.procesos = procesos;
    }

    /**
     * Valida la contraseña y crea un proceso temporal MFA.
     *
     * Si el usuario tiene TOTP activado, deberá introducir
     * el código de su autenticador.
     *
     * Si no tiene TOTP activado, deberá confirmar su correo
     * antes de configurar un autenticador.
     *
     * @return proceso temporal sin permisos de acceso
     */
    public ProcesoAutenticacionCreado iniciarAutenticacion(
            String correo,
            String contrasena,
            String direccionIp) {

        Usuario usuario =
                loginService.validarCredenciales(correo, contrasena, direccionIp);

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
