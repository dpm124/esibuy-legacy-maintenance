package esibuy.identidad.service;

import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import esibuy.exception.RecursoNoEncontradoException;
import esibuy.exception.UsuarioNoEncontradoException;
import esibuy.identidad.dto.ActualizarFactorDto;
import esibuy.identidad.dto.ActualizarSeguridadDto;
import esibuy.identidad.dto.ConfiguracionSeguridadDto;
import esibuy.identidad.dto.ModificarPerfilPeticion;
import esibuy.identidad.dto.PerfilClienteDto;
import esibuy.identidad.model.Cliente;
import esibuy.identidad.model.ConfiguracionTotp;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.ClienteRepository;
import esibuy.identidad.repository.ConfiguracionTotpRepository;
import esibuy.identidad.repository.UsuarioRepository;
import esibuy.tienda.repository.CategoriaRepository;

/** HU-03, HU-35 y HDU 48.1: el cliente consulta y modifica su propio perfil y categorías favoritas. */
@Service
public class PerfilService {

    private final UsuarioRepository usuarioRepository;
    private final ClienteRepository clienteRepository;
    private final CategoriaRepository categoriaRepository;
    private final ClienteService clienteService;
    private final ConfiguracionTotpRepository configuracionesTotp;

    public PerfilService(UsuarioRepository usuarioRepository, ClienteRepository clienteRepository,
            CategoriaRepository categoriaRepository, ClienteService clienteService) {
        this(usuarioRepository, clienteRepository, categoriaRepository, clienteService, null);
    }

    public PerfilService(UsuarioRepository usuarioRepository, ClienteRepository clienteRepository,
            CategoriaRepository categoriaRepository, ClienteService clienteService,
            ConfiguracionTotpRepository configuracionesTotp) {
        this.usuarioRepository = usuarioRepository;
        this.clienteRepository = clienteRepository;
        this.categoriaRepository = categoriaRepository;
        this.clienteService = clienteService;
        this.configuracionesTotp = configuracionesTotp;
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
     * Para qué: Habilitar o deshabilitar voluntariamente el segundo factor (HDU 367 / Tarea 372).
     * Nota: Si se desactiva 2FA, se desactiva en cascada el 3FA para preservar la jerarquía de factores.
     */
    public ConfiguracionSeguridadDto conmutarSegundoFactor(String idUsuario, boolean activo) {
        Usuario usuario = buscarUsuario(idUsuario);
        usuario.setSegundoFactorTotpHabilitado(activo);
        if (!activo) {
            usuario.setTercerFactorCorreoHabilitado(false);
        }
        usuarioRepository.save(usuario);
        return obtenerConfiguracionSeguridad(idUsuario);
    }

    /**
     * Qué: Conmuta de forma independiente y persistente el estado de 3FA en el documento de MongoDB (sin borrado físico).
     * Para qué: Habilitar o deshabilitar voluntariamente el tercer factor por correo (HDU 367 / Tarea 372).
     * Regla de negocio: No se puede activar el tercer factor sin tener activo el segundo factor.
     */
    public ConfiguracionSeguridadDto conmutarTercerFactor(String idUsuario, boolean activo) {
        Usuario usuario = buscarUsuario(idUsuario);
        if (activo && !usuario.isSegundoFactorTotpHabilitado()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "No se puede activar el tercer factor sin tener activo el segundo factor");
        }
        usuario.setTercerFactorCorreoHabilitado(activo);
        usuarioRepository.save(usuario);
        return obtenerConfiguracionSeguridad(idUsuario);
    }

    /**
     * Qué: Actualiza la configuración de seguridad del cliente autenticado en MongoDB.
     * Para qué: Permitir actualizar uno o ambos factores de forma flexible (HDU 367 / Tarea 372).
     * Regla de negocio: No se puede activar el tercer factor sin tener activo el segundo factor.
     */
    public ConfiguracionSeguridadDto actualizarConfiguracionSeguridad(String idUsuario, ActualizarSeguridadDto peticion) {
        Usuario usuario = buscarUsuario(idUsuario);
        if (peticion != null) {
            boolean nuevoSegundo = peticion.segundoFactorHabilitado() != null
                    ? peticion.segundoFactorHabilitado()
                    : usuario.isSegundoFactorTotpHabilitado();
            boolean nuevoTercero = peticion.tercerFactorHabilitado() != null
                    ? peticion.tercerFactorHabilitado()
                    : usuario.isTercerFactorCorreoHabilitado();

            if (nuevoTercero && !nuevoSegundo) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "No se puede activar el tercer factor sin tener activo el segundo factor");
            }

            usuario.setSegundoFactorTotpHabilitado(nuevoSegundo);
            usuario.setTercerFactorCorreoHabilitado(nuevoSegundo && nuevoTercero);
            usuarioRepository.save(usuario);
        }
        return obtenerConfiguracionSeguridad(idUsuario);
    }
}
