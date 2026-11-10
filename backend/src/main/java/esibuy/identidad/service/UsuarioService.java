
package esibuy.identidad.service;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import esibuy.exception.ReglaUsuarioException;
import esibuy.exception.UsuarioNoEncontradoException;
import esibuy.identidad.dto.UsuarioResumenDto;
import esibuy.identidad.mapper.UsuarioMapper;
import esibuy.identidad.model.EstadoUsuario;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.model.RolUsuario;
import esibuy.identidad.repository.UsuarioRepository;

@Service
public class UsuarioService {

    private static final String ESTADO_ACTIVO = "ACTIVO";
    private static final String ESTADO_BLOQUEADO = "BLOQUEADO";

    private final UsuarioRepository usuarioRepository;
    private final UsuarioMapper usuarioMapper;

    public UsuarioService(
            UsuarioRepository usuarioRepository,
            UsuarioMapper usuarioMapper) {
        this.usuarioRepository = usuarioRepository;
        this.usuarioMapper = usuarioMapper;
    }

    /**
     * Devuelve los usuarios exclusivamente a un ADMIN autenticado.
     * La autorización no depende de cabeceras proporcionadas
     * por el cliente.
     */
    @PreAuthorize("hasRole('ADMIN')")
    public List<UsuarioResumenDto> obtenerTodos() {
        return usuarioRepository.findAll().stream()
                .map(usuarioMapper::aResumen)
                .toList();
    }

    /**
     * Cambia el estado de una cuenta.
     *
     * idSolicitante procede del Principal autenticado,
     * nunca de una cabecera o del cuerpo de la petición.
     */
    @Transactional(transactionManager = "mfaMongoTransactionManager")
    @PreAuthorize("hasRole('ADMIN')")
    public UsuarioResumenDto cambiarEstado(
            String idUsuario,
            String idSolicitante,
            String estado) {

        verificarEstadoPermitido(estado);

        Usuario usuario = usuarioRepository.findById(idUsuario)
                .orElseThrow(() ->
                        new UsuarioNoEncontradoException(idUsuario));


        if (ESTADO_BLOQUEADO.equals(estado)) {

            if (usuario.getRol() == RolUsuario.ADMIN
                    && usuario.getEstado() == EstadoUsuario.ACTIVO) {
                usuarioRepository.registrarOperacionAdministrativa();
            }

            verificarPuedeBloquear(usuario, idSolicitante);
        }


        if (!usuarioRepository.actualizarEstado(idUsuario, estado)) {
            throw new UsuarioNoEncontradoException(idUsuario);
        }

        usuario.setEstado(EstadoUsuario.valueOf(estado));
        return usuarioMapper.aResumen(usuario);
    }

    /**
     * Solo permite activar o bloquear usuarios.
     */
    private void verificarEstadoPermitido(String estado) {
        if (!ESTADO_ACTIVO.equals(estado)
                && !ESTADO_BLOQUEADO.equals(estado)) {
            throw new ReglaUsuarioException(
                    "El estado solicitado no está permitido para esta operación");
        }
    }

    /**
     * Impide que un administrador se bloquee a sí mismo.
     * Compara identificadores internos, no correos electrónicos.
     */
    private void verificarPuedeBloquear(
            Usuario usuario,
            String idSolicitante) {

        if (usuario.getId().equals(idSolicitante)) {
            throw new ReglaUsuarioException(
                    "Un administrador no puede bloquearse a sí mismo");
        }


        if (usuario.getRol() == RolUsuario.ADMIN
                && usuario.getEstado() == EstadoUsuario.ACTIVO
                && usuarioRepository.countByRolAndEstado(
                        RolUsuario.ADMIN, EstadoUsuario.ACTIVO) <= 1) {
            throw new ReglaUsuarioException(
                    "Debe quedar al menos un administrador activo");
        }

    }
}
