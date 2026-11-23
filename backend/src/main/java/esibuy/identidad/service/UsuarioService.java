
package esibuy.identidad.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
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

    public static final int TAMANO_PAGINA_DEFECTO = 12;
    public static final int TAMANO_PAGINA_MAXIMO = 100;

    private static final String ESTADO_ACTIVO = "ACTIVO";
    private static final String ESTADO_BLOQUEADO = "BLOQUEADO";
    private static final String CAMPO_NOMBRE = "nombre";
    private static final Set<String> CAMPOS_ORDEN_PERMITIDOS =
            Set.of(CAMPO_NOMBRE, "apellidos", "email", "rol", "estado", "fechaRegistro", "_id");

    private final UsuarioRepository usuarioRepository;
    private final UsuarioMapper usuarioMapper;
    private final MongoTemplate mongoTemplate;

    public UsuarioService(
            UsuarioRepository usuarioRepository,
            UsuarioMapper usuarioMapper,
            MongoTemplate mongoTemplate) {
        this.usuarioRepository = usuarioRepository;
        this.usuarioMapper = usuarioMapper;
        this.mongoTemplate = mongoTemplate;
    }

    /**
     * Devuelve los usuarios exclusivamente a un ADMIN autenticado.
     * La autorización no depende de cabeceras proporcionadas
     * por el cliente.
     */
    @PreAuthorize("hasRole('ADMIN')")
    public Page<UsuarioResumenDto> obtenerTodos(
            RolUsuario rol,
            EstadoUsuario estado,
            String busqueda,
            Pageable pageable) {
        Pageable paginacion = normalizarPaginacion(pageable);
        Criteria criterio = construirCriterio(rol, estado, busqueda);
        Query consultaConteo = new Query(criterio);
        long total = mongoTemplate.count(consultaConteo, Usuario.class);

        if (total == 0) {
            return new PageImpl<>(List.of(), paginacion, 0);
        }

        Query consultaPagina = new Query(criterio)
                .with(paginacion.getSort())
                .skip(paginacion.getOffset())
                .limit(paginacion.getPageSize());
        consultaPagina.fields()
                .exclude("passwordHash")
                .exclude("tercerFactorCorreoHabilitado");

        List<UsuarioResumenDto> contenido = mongoTemplate.find(consultaPagina, Usuario.class).stream()
                .map(usuarioMapper::aResumen)
                .toList();
        return new PageImpl<>(contenido, paginacion, total);
    }

    private static Criteria construirCriterio(RolUsuario rol, EstadoUsuario estado, String busqueda) {
        List<Criteria> filtros = new ArrayList<>();
        if (rol != null) {
            filtros.add(Criteria.where("rol").is(rol));
        }
        if (estado != null) {
            filtros.add(Criteria.where("estado").is(estado));
        }
        if (busqueda != null && !busqueda.isBlank()) {
            String patron = Pattern.quote(busqueda.trim());
            filtros.add(new Criteria().orOperator(
                    Criteria.where(CAMPO_NOMBRE).regex(patron, "i"),
                    Criteria.where("apellidos").regex(patron, "i"),
                    Criteria.where("email").regex(patron, "i")));
        }
        return filtros.isEmpty()
                ? new Criteria()
                : new Criteria().andOperator(filtros.toArray(Criteria[]::new));
    }

    private static Pageable normalizarPaginacion(Pageable pageable) {
        Sort ordenPorDefecto = Sort.by(Sort.Direction.ASC, CAMPO_NOMBRE).and(Sort.by("_id"));
        if (pageable == null || pageable.isUnpaged()) {
            return PageRequest.of(0, TAMANO_PAGINA_DEFECTO, ordenPorDefecto);
        }

        int tamano = Math.clamp(pageable.getPageSize(), 1, TAMANO_PAGINA_MAXIMO);
        List<Sort.Order> ordenes = pageable.getSort().stream()
                .filter(orden -> CAMPOS_ORDEN_PERMITIDOS.contains(orden.getProperty()))
                .toList();
        Sort orden = ordenes.isEmpty() ? ordenPorDefecto : Sort.by(ordenes).and(Sort.by("_id"));
        return PageRequest.of(Math.max(0, pageable.getPageNumber()), tamano, orden);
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
