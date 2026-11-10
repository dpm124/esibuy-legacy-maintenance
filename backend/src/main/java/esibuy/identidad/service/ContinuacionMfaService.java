
package esibuy.identidad.service;

import org.springframework.stereotype.Service;

import esibuy.identidad.dto.ResultadoContinuacionMfa;
import esibuy.identidad.model.AutenticacionPendiente;
import esibuy.identidad.model.EstadoAutenticacion;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.UsuarioRepository;
import esibuy.security.correo.FinalidadCodigoCorreo;

/**
 * Coordina la autenticación después de verificar TOTP.
 *
 * Determina si debe solicitarse un tercer factor.
 * No crea sesiones ni concede acceso al sistema.
 */
@Service
public class ContinuacionMfaService {

    private final AutenticacionPendienteService procesos;
    private final UsuarioRepository usuarios;
    private final PoliticaTercerFactorService politica;
    private final EnvioCodigoCorreoService envios;

    public ContinuacionMfaService(
            AutenticacionPendienteService procesos,
            UsuarioRepository usuarios,
            PoliticaTercerFactorService politica,
            EnvioCodigoCorreoService envios) {

        this.procesos = procesos;
        this.usuarios = usuarios;
        this.politica = politica;
        this.envios = envios;
    }

    /**
     * Qué: Determina el siguiente paso tras verificar TOTP.
     * Para qué: Exigir un tercer factor cuando corresponda antes de finalizar.
     * Cómo: Comprueba el proceso y el usuario, aplica la política y, si es necesario,
     * inicia el tercer factor y solicita el envío del código.
     *
     * @param tokenProceso token temporal MFA
     * @return siguiente paso de autenticación
     */
    public ResultadoContinuacionMfa continuar(
            String tokenProceso) {

        if (tokenProceso == null || tokenProceso.isBlank()) {
            throw new IllegalArgumentException(
                    "Token de autenticación inválido");
        }

        AutenticacionPendiente proceso = procesos
                .buscarProcesoVigente(tokenProceso)
                .filter(p -> p.getEstado()
                        == EstadoAutenticacion.SEGUNDO_FACTOR_VERIFICADO)
                .orElseThrow(() -> new IllegalStateException(
                        "El segundo factor no está verificado"));

        Usuario usuario = usuarios
                .findById(proceso.getUsuarioId())
                .orElseThrow(() -> new IllegalStateException(
                        "Usuario no disponible"));

        if (!politica.requiereTercerFactor(usuario)) {
            return ResultadoContinuacionMfa.LISTO_PARA_FINALIZAR;
        }

        if (!procesos.iniciarTercerFactor(tokenProceso)) {
            throw new IllegalStateException(
                    "No se pudo iniciar el tercer factor");
        }

        envios.enviarCodigo(
                tokenProceso,
                FinalidadCodigoCorreo.TERCER_FACTOR);

        return ResultadoContinuacionMfa.TERCER_FACTOR_REQUERIDO;
    }
}
