
package esibuy.identidad.service;

import org.springframework.stereotype.Service;

import esibuy.identidad.model.AutenticacionPendiente;
import esibuy.identidad.model.EstadoAutenticacion;
import esibuy.identidad.model.EstadoUsuario;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.UsuarioRepository;
import esibuy.security.correo.CorreoService;
import esibuy.security.correo.FinalidadCodigoCorreo;

/**
 * Coordina la generación y el envío de códigos OTP
 * asociados a procesos de autenticación multifactor.
 *
 * Los códigos nunca se devuelven al cliente.
 */
@Service
public class EnvioCodigoCorreoService {

    private final AutenticacionPendienteService procesos;
    private final UsuarioRepository usuarios;
    private final CorreoService correos;
    private final LimiteEnvioCodigoCorreoService limiteEnvios;

    public EnvioCodigoCorreoService(
            AutenticacionPendienteService procesos,
            UsuarioRepository usuarios,
            CorreoService correos,
            LimiteEnvioCodigoCorreoService limiteEnvios) {

        this.procesos = procesos;
        this.usuarios = usuarios;
        this.correos = correos;
        this.limiteEnvios = limiteEnvios;
    }

    /**
     * Qué: Genera y envía un OTP al correo registrado del usuario.
     * Para qué: Verificar por correo una finalidad autorizada del proceso MFA.
     * Cómo: Comprueba el proceso y el usuario, reserva el límite, prepara el código
     * y lo envía; si el envío falla, intenta anular el código antes de propagar
     * el error.
     *
     * @param tokenProceso token temporal del proceso MFA
     * @param finalidad finalidad de la verificación
     */
    public void enviarCodigo(
            String tokenProceso,
            FinalidadCodigoCorreo finalidad) {

        if (tokenProceso == null
                || tokenProceso.isBlank()
                || finalidad == null) {

            throw new IllegalArgumentException(
                    "Solicitud de código OTP inválida");
        }

        AutenticacionPendiente proceso = procesos
                .buscarProcesoVigente(tokenProceso)
                .orElseThrow(() -> new IllegalStateException(
                        "Proceso de autenticación no disponible"));

        Usuario usuario = usuarios
                .findById(proceso.getUsuarioId())
                .orElseThrow(() -> new IllegalStateException(
                        "Usuario no disponible"));

        if (usuario.getEstado() != EstadoUsuario.ACTIVO
                || usuario.getEmail() == null
                || usuario.getEmail().isBlank()) {

            throw new IllegalStateException(
                    "El usuario no puede recibir códigos OTP");
        }

        EstadoAutenticacion estadoEsperado = switch (finalidad) {
            case VINCULACION_TOTP ->
                    EstadoAutenticacion
                            .CONFIRMACION_CORREO_CONFIGURACION_PENDIENTE;
            case TERCER_FACTOR ->
                    EstadoAutenticacion.TERCER_FACTOR_PENDIENTE;
        };
        if (proceso.getEstado() != estadoEsperado
                || proceso.isCodigoCorreoConsumido()) {
            throw new IllegalStateException(
                    "No se puede emitir un código para este proceso");
        }

        limiteEnvios.reservarEnvio(usuario.getId());

        String codigo = procesos.prepararCodigoCorreo(tokenProceso, finalidad)
                .orElseThrow(() -> new IllegalStateException(
                        "No se puede emitir un código para este proceso"));

        try {
            correos.enviarCodigoAutenticacion(usuario.getEmail(), codigo);
        } catch (RuntimeException errorEnvio) {
            try {
                procesos.anularCodigoCorreoNoEnviado(tokenProceso, finalidad, codigo);
            } catch (RuntimeException errorAnulacion) {
                errorEnvio.addSuppressed(errorAnulacion);
            }

            throw errorEnvio;
        }
    }
}
