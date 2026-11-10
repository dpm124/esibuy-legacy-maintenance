package esibuy.identidad.service;

import java.time.Instant;
import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import esibuy.exception.ReglaUsuarioException;
import esibuy.exception.UsuarioNoEncontradoException;
import esibuy.identidad.dto.CrearAdministradorPeticion;
import esibuy.identidad.dto.UsuarioResumenDto;
import esibuy.identidad.mapper.UsuarioMapper;
import esibuy.identidad.model.Administrador;
import esibuy.identidad.model.EstadoUsuario;
import esibuy.identidad.model.RolUsuario;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.AdministradorRepository;
import esibuy.identidad.repository.SesionRepository;
import esibuy.identidad.repository.UsuarioRepository;
import esibuy.security.contrasenas.PoliticaContrasena;

import org.springframework.transaction.annotation.Transactional;

/** Alta (Crear administrador) y baja (HU-38) de cuentas de administrador. */
@Service
public class AdministradorService {

    private static final String IMAGEN_POR_DEFECTO = "/imagenes/usuarios/default-avatar-user.jpg";

    private final UsuarioRepository usuarioRepository;
    private final AdministradorRepository administradorRepository;
    private final SesionRepository sesionRepository;
    private final PoliticaContrasena politicaContrasena;
    private final PasswordEncoder codificadorContrasena;
    private final UsuarioMapper usuarioMapper;

    public AdministradorService(
            UsuarioRepository usuarioRepository,
            AdministradorRepository administradorRepository,
            SesionRepository sesionRepository,
            PoliticaContrasena politicaContrasena,
            PasswordEncoder codificadorContrasena,
            UsuarioMapper usuarioMapper) {
        this.usuarioRepository = usuarioRepository;
        this.administradorRepository = administradorRepository;
        this.sesionRepository = sesionRepository;
        this.politicaContrasena = politicaContrasena;
        this.codificadorContrasena = codificadorContrasena;
        this.usuarioMapper = usuarioMapper;
    }

    /**
     * Qué: Crea una cuenta de administrador nueva y devuelve su resumen.
     * Para qué: Que un administrador pueda dar de alta a otros (HU "Crear
     * administrador"), ya que no
     * se registran solos.
     * Cómo: Normaliza el email, comprueba que no exista (409), valida la política
     * de contraseña (400),
     * guarda el usuario ADMIN y ACTIVO con la contraseña cifrada con BCrypt y
     * después su ficha de
     * administrador.
     */
    public UsuarioResumenDto crearAdministrador(CrearAdministradorPeticion peticion) {
        String email = peticion.email().trim().toLowerCase(Locale.ROOT);
        if (usuarioRepository.existsByEmail(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El email ya está registrado");
        }
        politicaContrasena.validar(
                peticion.password(),
                email,
                peticion.nombre().trim()
        );

        Instant ahora = Instant.now();
        Usuario usuario = new Usuario();
        usuario.setEmail(email);
        usuario.setPasswordHash(codificadorContrasena.encode(peticion.password()));
        usuario.setRol(RolUsuario.ADMIN);
        // Lo crea otro administrador, así que no necesita pasar por la validación
        // pendiente del registro
        usuario.setEstado(EstadoUsuario.ACTIVO);
        usuario.setNombre(peticion.nombre().trim());
        usuario.setApellidos(peticion.apellidos().trim());
        usuario.setImagen(IMAGEN_POR_DEFECTO);
        usuario.setFechaRegistro(ahora);
        Usuario guardado = usuarioRepository.save(usuario);

        guardarFicha(guardado, peticion.sede(), ahora);
        return usuarioMapper.aResumen(guardado);
    }

    /**
     * Qué: Elimina la cuenta de un administrador junto con sus sesiones y su ficha.
     * Para qué: Que un administrador pueda retirar el acceso a otro (HU-38), nunca
     * a sí mismo ni a
     * usuarios de otro rol.
     * Cómo: Rechaza el id propio y los objetivos que no son ADMIN, y borra
     * sesiones, ficha y usuario
     * en ese orden: el usuario va el último para que, si algo falla antes, la
     * cuenta no quede a
     * medias y se pueda reintentar.
     */
    @Transactional(transactionManager = "mfaMongoTransactionManager")
    public void darDeBaja(String idObjetivo, String idSolicitante) {
        if (idObjetivo.equals(idSolicitante)) {
            throw new ReglaUsuarioException("Un administrador no puede darse de baja a sí mismo");
        }
        Usuario objetivo = usuarioRepository.findById(idObjetivo)
                .orElseThrow(() -> new UsuarioNoEncontradoException(idObjetivo));

        if (objetivo.getRol() != RolUsuario.ADMIN) {
            throw new ReglaUsuarioException("Solo se puede dar de baja a administradores");
        }

        // Coordina las operaciones concurrentes sobre administradores.
        usuarioRepository.registrarOperacionAdministrativa();

        if (objetivo.getEstado() == EstadoUsuario.ACTIVO
                && usuarioRepository.countByRolAndEstado(
                        RolUsuario.ADMIN, EstadoUsuario.ACTIVO) <= 1) {
            throw new ReglaUsuarioException(
                    "Debe quedar al menos un administrador activo");
        }


        // El usuario se borra el último: si algo falla antes, la cuenta sigue
        // existiendo y se puede reintentar
        sesionRepository.deleteByUsuarioId(idObjetivo);
        administradorRepository.deleteByUsuarioId(idObjetivo);
        usuarioRepository.deleteById(idObjetivo);
    }

    /**
     * Qué: Guarda la ficha de administrador (sede y fecha de incorporación) de un
     * usuario recién
     * creado.
     * Para qué: Que cada administrador tenga su documento en "administradores" y
     * que no quede un
     * usuario sin ficha.
     * Cómo: Rellena sede (opcional) y fecha automática, la guarda y, si el guardado
     * falla, borra el
     * usuario recién creado y relanza la excepción como compensación (no hay
     * transacciones con
     * MongoDB local).
     */
    private void guardarFicha(Usuario usuario, String sede, Instant fechaIncorporacion) {
        Administrador ficha = new Administrador();
        ficha.setUsuarioId(usuario.getId());
        ficha.setSede(sede == null || sede.isBlank() ? null : sede.trim());
        ficha.setFechaIncorporacion(fechaIncorporacion);
        try {
            administradorRepository.save(ficha);
        } catch (RuntimeException excepcion) {
            usuarioRepository.deleteById(usuario.getId());
            throw excepcion;
        }
    }
}
