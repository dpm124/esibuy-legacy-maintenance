package esibuy.identidad.service;

import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import esibuy.exception.RecursoNoEncontradoException;
import esibuy.exception.UsuarioNoEncontradoException;
import esibuy.identidad.dto.ActualizarFactorDto;
import esibuy.identidad.dto.ConfiguracionSeguridadDto;
import esibuy.identidad.dto.ModificarPerfilPeticion;
import esibuy.identidad.dto.PerfilClienteDto;
import esibuy.identidad.model.Cliente;
import esibuy.identidad.model.ConfiguracionTotp;
import esibuy.identidad.model.TipoCliente;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.ClienteRepository;
import esibuy.identidad.repository.ConfiguracionTotpRepository;
import esibuy.identidad.repository.UsuarioRepository;
import esibuy.security.correo.CorreoService;
import esibuy.tienda.repository.CategoriaRepository;

/** HU-03, HU-35 y HDU 48.1: el cliente consulta y modifica su propio perfil y categorías favoritas. */
@Service
public class PerfilService {

    private final UsuarioRepository usuarioRepository;
    private final ClienteRepository clienteRepository;
    private final CategoriaRepository categoriaRepository;
    private final ClienteService clienteService;
    private final ConfiguracionTotpRepository configuracionesTotp;
    private final PasswordEncoder passwordEncoder;
    private final CorreoService correoService;

    public PerfilService(UsuarioRepository usuarioRepository, ClienteRepository clienteRepository,
            CategoriaRepository categoriaRepository, ClienteService clienteService) {
        this(usuarioRepository, clienteRepository, categoriaRepository, clienteService, null, null, null);
    }

    public PerfilService(UsuarioRepository usuarioRepository, ClienteRepository clienteRepository,
            CategoriaRepository categoriaRepository, ClienteService clienteService,
            ConfiguracionTotpRepository configuracionesTotp) {
        this(usuarioRepository, clienteRepository, categoriaRepository, clienteService, configuracionesTotp, null, null);
    }

    @Autowired
    public PerfilService(UsuarioRepository usuarioRepository, ClienteRepository clienteRepository,
            CategoriaRepository categoriaRepository, ClienteService clienteService,
            ConfiguracionTotpRepository configuracionesTotp,
            PasswordEncoder passwordEncoder,
            CorreoService correoService) {
        this.usuarioRepository = usuarioRepository;
        this.clienteRepository = clienteRepository;
        this.categoriaRepository = categoriaRepository;
        this.clienteService = clienteService;
        this.configuracionesTotp = configuracionesTotp;
        this.passwordEncoder = passwordEncoder;
        this.correoService = correoService;
    }

    /**
     * Qué: Devuelve el perfil del cliente identificado por su id de sesión.
     * Para qué: Que el cliente consulte sus propios datos (HU-03).
     * Cómo: Lee el usuario y su ficha de cliente y los junta en un PerfilClienteDto
     * que nunca incluye
     * la contraseña.
     */
    public PerfilClienteDto obtenerPerfil(String idUsuario) {
        Usuario usuario = buscarUsuario(idUsuario);
        return aPerfil(usuario, buscarCliente(idUsuario));
    }

    /**
     * Qué: Guarda los cambios que el cliente hace en su perfil y devuelve el perfil actualizado.
     * Para qué: Que el cliente mantenga al día sus datos personales (HU-35).
     * Cómo: Actualiza DNI, teléfono y fecha de nacimiento en su ficha, validando que no se intente
     * un cambio no autorizado a cuenta Premium (HDU 329 / Tarea 330).
     */
    public PerfilClienteDto modificarPerfil(String idUsuario, ModificarPerfilPeticion peticion) {
        Usuario usuario = buscarUsuario(idUsuario);
        Cliente cliente = buscarCliente(idUsuario);

        cliente.setDni(peticion.dni().trim().toUpperCase(Locale.ROOT));
        cliente.setTelefono(peticion.telefono());
        cliente.setFechaNacimiento(peticion.fechaNacimiento());

        if (peticion.tipoCliente() != null) {
            clienteService.validarActualizacionTipoCliente(cliente, peticion.tipoCliente());
            cliente.setTipoCliente(peticion.tipoCliente());
        }
        clienteRepository.save(cliente);

        usuario.setNombre(peticion.nombre().trim());
        usuario.setApellidos(peticion.apellidos().trim());
        usuarioRepository.actualizarDatosBasicos(
                idUsuario, usuario.getNombre(), usuario.getApellidos(), usuario.getEmail());

        return aPerfil(usuario, cliente);
    }

    /**
     * Qué: Procesa el alta oficial en la suscripción Premium (HDU 329 / Tarea 330).
     * Para qué: Permitir al cliente autenticado pasar a Premium mediante el flujo oficial.
     * Cómo: Invoca el alta oficial en ClienteService y devuelve el perfil actualizado.
     */
    public PerfilClienteDto suscribirPremium(String idUsuario) {
        Usuario usuario = buscarUsuario(idUsuario);
        Cliente cliente = clienteService.darDeAltaPremium(idUsuario);
        return aPerfil(usuario, cliente);
    }

    /**
     * Qué: Cancela la suscripción Premium del cliente autenticado.
     * Para qué: Devolver su cuenta al estado normal sin alterar los pedidos ya realizados.
     * Cómo: Comprueba que sea Premium, cambia solo su ficha de cliente y devuelve el perfil actualizado.
     */
    public PerfilClienteDto cancelarPremium(String idUsuario) {
        Usuario usuario = buscarUsuario(idUsuario);
        Cliente cliente = buscarCliente(idUsuario);
        if (cliente.getTipoCliente() != TipoCliente.PREMIUM) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Solo los clientes Premium pueden cancelar esta suscripción.");
        }

        cliente.setTipoCliente(TipoCliente.NORMAL);
        clienteRepository.save(cliente);
        return aPerfil(usuario, cliente);
    }

    /**
     * Qué: Obtiene un usuario por su id.
     * Para qué: Reutilizar la comprobación de existencia en consulta y
     * modificación.
     * Cómo: Lanza UsuarioNoEncontradoException (404) si no existe.
     */
    private Usuario buscarUsuario(String idUsuario) {
        return usuarioRepository.findById(idUsuario)
                .orElseThrow(() -> new UsuarioNoEncontradoException(idUsuario));
    }

    /**
     * Qué: Obtiene la ficha de cliente de un usuario.
     * Para qué: Garantizar que la cuenta es de cliente antes de leer o modificar el
     * perfil.
     * Cómo: Consulta por usuarioId y lanza RecursoNoEncontradoException (404) si no
     * hay ficha.
     */
    private Cliente buscarCliente(String idUsuario) {
        return clienteRepository.findByUsuarioId(idUsuario)
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró el perfil del cliente"));
    }

    /**
     * Qué: Convierte usuario y ficha de cliente en el DTO del perfil.
     * Para qué: Dar a HU-03 y HU-35 la misma respuesta y no exponer campos
     * sensibles como el hash.
     * Cómo: Copia solo los campos públicos de ambos documentos al record
     * PerfilClienteDto.
     */
    private PerfilClienteDto aPerfil(Usuario usuario, Cliente cliente) {
        return new PerfilClienteDto(
                usuario.getNombre(),
                usuario.getApellidos(),
                usuario.getEmail(),
                cliente.getDni(),
                cliente.getTelefono(),
                cliente.getFechaNacimiento(),
                cliente.getTipoCliente(),
                usuario.getImagen(),
                usuario.getFechaRegistro(),
                cliente.getCategoriasFavoritas());
    }

    /**
     * Qué: Devuelve las categorías favoritas activas del cliente autenticado (HDU 288 / Tarea 308).
     * Para qué: Permitir la consulta específica de las categorías de interés configuradas por el cliente.
     * Cómo: Busca la ficha de cliente por su usuarioId y devuelve el conjunto de categorías favoritas (o vacío si no tiene).
     */
    public Set<String> obtenerCategoriasFavoritas(String idUsuario) {
        Cliente cliente = buscarCliente(idUsuario);
        Set<String> categoriasFavoritas = cliente.getCategoriasFavoritas();
        if (categoriasFavoritas == null) {
            return Collections.emptySet();
        }
        return categoriasFavoritas;
    }

    /**
     * Qué: Elimina una categoría específica de las favoritas del cliente autenticado (HDU 48.3).
     * Para qué: Permitir desmarcar o quitar una categoría favorita individualmente.
     * Cómo: Busca la ficha del cliente, elimina la categoría del conjunto y persiste en MongoDB.
     */
    public Set<String> eliminarCategoriaFavorita(String idUsuario, String categoria) {
        Cliente cliente = buscarCliente(idUsuario);
        Set<String> favoritas = cliente.getCategoriasFavoritas();
        if (favoritas == null || favoritas.isEmpty() || categoria == null) {
            return Collections.emptySet();
        }

        Set<String> actualizadas = new HashSet<>(favoritas);
        actualizadas.removeIf(cat -> cat.equalsIgnoreCase(categoria.trim()));
        cliente.setCategoriasFavoritas(actualizadas);
        clienteRepository.save(cliente);
        return actualizadas;
    }

    /**
     * Qué: Actualiza las categorías favoritas del cliente autenticado (HDU 48.1).
     * Para qué: Permitir configurar avisos personalizados de productos afines a sus gustos.
     * Cómo: Valida que cada categoría exista en la plataforma (por ID o por nombre),
     *       elimina duplicados automáticamente mediante Set y persiste en MongoDB.
     */
    public Set<String> actualizarCategoriasFavoritas(String idUsuario, Set<String> categoriasFavoritas) {
        Cliente cliente = buscarCliente(idUsuario);

        if (categoriasFavoritas == null || categoriasFavoritas.isEmpty()) {
            cliente.setCategoriasFavoritas(Collections.emptySet());
            clienteRepository.save(cliente);
            return Collections.emptySet();
        }

        Set<String> categoriasValidadas = new HashSet<>();

        // Validar que todas las categorías proporcionadas existan en la tienda
        for (String categoria : categoriasFavoritas) {
            if (categoria == null || categoria.trim().isEmpty()) {
                throw new RecursoNoEncontradoException("El identificador de categoría no puede estar vacío");
            }
            String categoriaLimpia = categoria.trim();

            boolean existe = categoriaRepository.existsById(categoriaLimpia)
                    || categoriaRepository.existsByNombreIgnoreCase(categoriaLimpia);

            if (!existe) {
                throw new RecursoNoEncontradoException(
                        "La categoría '" + categoriaLimpia + "' no existe en la plataforma");
            }
            categoriasValidadas.add(categoriaLimpia);
        }

        cliente.setCategoriasFavoritas(categoriasValidadas);
        clienteRepository.save(cliente);
        return cliente.getCategoriasFavoritas();
    }

    /**
     * Qué: Obtiene la configuración de seguridad (2FA y 3FA) del cliente autenticado.
     * Para qué: Permitir consultar el estado de activación en "Mi cuenta" (HDU 367 / Tarea 372).
     */
    public ConfiguracionSeguridadDto obtenerConfiguracionSeguridad(String idUsuario) {
        Usuario usuario = buscarUsuario(idUsuario);
        boolean totpConfigurado = configuracionesTotp != null && configuracionesTotp
                .findByUsuarioId(idUsuario)
                .filter(ConfiguracionTotp::estaActiva)
                .isPresent();

        return new ConfiguracionSeguridadDto(
                usuario.isSegundoFactorTotpHabilitado(),
                usuario.isTercerFactorCorreoHabilitado(),
                totpConfigurado);
    }

    /**
     * Qué: Conmuta de forma independiente y persistente el estado de 2FA en el documento de MongoDB (sin borrado físico).
     * Para qué: Habilitar o deshabilitar voluntariamente el segundo factor (HDU 367 / Tarea 372 / HM-02).
     * Regla de seguridad (OWASP A01/A02): Rechaza peticiones vacías {} y exige contraseña actual para desactivar.
     * Nota: Si se desactiva 2FA, se desactiva en cascada el 3FA para preservar la jerarquía de factores.
     */
    public ConfiguracionSeguridadDto conmutarSegundoFactor(String idUsuario, ActualizarFactorDto peticion) {
        if (peticion == null || peticion.activo() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El estado del factor es obligatorio");
        }
        Usuario usuario = buscarUsuario(idUsuario);
        boolean activo = peticion.activo();

        if (!activo) {
            validarContrasenaActual(usuario, peticion.contrasenaActual());
            usuario.setSegundoFactorTotpHabilitado(false);
            usuario.setTercerFactorCorreoHabilitado(false);
        } else {
            usuario.setSegundoFactorTotpHabilitado(true);
        }

        usuarioRepository.save(usuario);
        notificarCambioSeguridad(usuario, "segundo factor (2FA)", activo);
        return obtenerConfiguracionSeguridad(idUsuario);
    }

    public ConfiguracionSeguridadDto conmutarSegundoFactor(String idUsuario, boolean activo) {
        return conmutarSegundoFactor(idUsuario, new ActualizarFactorDto(activo));
    }

    /**
     * Qué: Conmuta de forma independiente y persistente el estado de 3FA en el documento de MongoDB (sin borrado físico).
     * Para qué: Habilitar o deshabilitar voluntariamente el tercer factor por correo (HDU 367 / Tarea 372 / HM-02).
     * Regla de negocio: No se puede activar el tercer factor sin tener activo el segundo factor.
     * Regla de seguridad (OWASP A01/A02): Rechaza peticiones vacías {} y exige contraseña actual para desactivar.
     */
    public ConfiguracionSeguridadDto conmutarTercerFactor(String idUsuario, ActualizarFactorDto peticion) {
        if (peticion == null || peticion.activo() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El estado del factor es obligatorio");
        }
        Usuario usuario = buscarUsuario(idUsuario);
        boolean activo = peticion.activo();

        if (activo && !usuario.isSegundoFactorTotpHabilitado()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "No se puede activar el tercer factor sin tener activo el segundo factor");
        }

        if (!activo) {
            validarContrasenaActual(usuario, peticion.contrasenaActual());
            usuario.setTercerFactorCorreoHabilitado(false);
        } else {
            usuario.setTercerFactorCorreoHabilitado(true);
        }

        usuarioRepository.save(usuario);
        notificarCambioSeguridad(usuario, "tercer factor (3FA)", activo);
        return obtenerConfiguracionSeguridad(idUsuario);
    }

    public ConfiguracionSeguridadDto conmutarTercerFactor(String idUsuario, boolean activo) {
        return conmutarTercerFactor(idUsuario, new ActualizarFactorDto(activo));
    }

    private void validarContrasenaActual(Usuario usuario, String contrasenaActual) {
        if (contrasenaActual == null || contrasenaActual.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Es obligatorio confirmar la contraseña actual para desactivar el factor de autenticación");
        }
        if (passwordEncoder != null) {
            if (usuario.getPasswordHash() == null || !passwordEncoder.matches(contrasenaActual, usuario.getPasswordHash())) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "La contraseña actual es incorrecta");
            }
        }
    }

    private void notificarCambioSeguridad(Usuario usuario, String factor, boolean activo) {
        if (correoService != null && usuario.getEmail() != null) {
            try {
                correoService.enviarNotificacionCambioSeguridad(usuario.getEmail(), factor, activo);
            } catch (Exception e) {
                // Silencioso para no romper la operación en entornos sin servidor SMTP local
            }
        }
    }
}
