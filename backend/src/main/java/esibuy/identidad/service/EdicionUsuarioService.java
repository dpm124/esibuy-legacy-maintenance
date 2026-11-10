package esibuy.identidad.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import esibuy.exception.ReglaUsuarioException;
import esibuy.exception.RecursoNoEncontradoException;
import esibuy.exception.UsuarioNoEncontradoException;
import esibuy.identidad.dto.EdicionUsuarioPeticion;
import esibuy.identidad.dto.UsuarioDetalleDto;
import esibuy.identidad.model.Administrador;
import esibuy.identidad.model.Cliente;
import esibuy.identidad.model.RolUsuario;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.model.Vendedor;
import esibuy.identidad.repository.AdministradorRepository;
import esibuy.identidad.repository.ClienteRepository;
import esibuy.identidad.repository.UsuarioRepository;
import esibuy.identidad.repository.VendedorRepository;
import esibuy.tienda.repository.CategoriaRepository;

/** HU-25: consulta y edición de usuarios por parte del administrador. */
@Service
public class EdicionUsuarioService {

    private static final String MENSAJE_DATOS_NO_ENCONTRADOS = "No se han encontrado los datos del usuario";

    private final UsuarioRepository usuarioRepository;
    private final ClienteRepository clienteRepository;
    private final VendedorRepository vendedorRepository;
    private final AdministradorRepository administradorRepository;
    private final CategoriaRepository categoriaRepository;

    public EdicionUsuarioService(
            UsuarioRepository usuarioRepository,
            ClienteRepository clienteRepository,
            VendedorRepository vendedorRepository,
            AdministradorRepository administradorRepository,
            CategoriaRepository categoriaRepository) {
        this.usuarioRepository = usuarioRepository;
        this.clienteRepository = clienteRepository;
        this.vendedorRepository = vendedorRepository;
        this.administradorRepository = administradorRepository;
        this.categoriaRepository = categoriaRepository;
    }

    /**
     * Qué: Devuelve el detalle completo de un usuario según su rol.
     * Para qué: Rellenar el formulario de edición del panel de administración (HU-25).
     * Cómo: Busca el usuario y delega en detalleCliente, detalleVendedor o detalleAdministrador según
     *     su rol.
     */
    public UsuarioDetalleDto obtenerDetalle(String idUsuario) {
        Usuario usuario = buscarUsuario(idUsuario);
        return switch (rolDe(usuario)) {
            case CLIENTE -> detalleCliente(usuario);
            case VENDEDOR -> detalleVendedor(usuario);
            case ADMIN -> detalleAdministrador(usuario);
        };
    }

    /**
     * Qué: Modifica los datos de un usuario (comunes y propios de su rol) y devuelve el detalle
     *     actualizado.
     * Para qué: Que el administrador corrija datos de cualquier cuenta sin poder tocar su contraseña
     *     (HU-25).
     * Cómo: Comprueba que el email no lo use otro usuario (409), actualiza primero la ficha de su rol
     *     (que es la que valida) y al final nombre, apellidos y email con un update parcial; así un
     *     error no deja cambios a medias.
     */
    public UsuarioDetalleDto actualizar(String idUsuario, EdicionUsuarioPeticion peticion) {
        Usuario usuario = buscarUsuario(idUsuario);
        RolUsuario rol = rolDe(usuario);
        String email = peticion.email().trim().toLowerCase(Locale.ROOT);
        if (usuarioRepository.existsByEmailAndIdNot(email, idUsuario)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El email ya está registrado");
        }

        // Primero la ficha (que es la que valida) y al final los datos comunes, para no dejar cambios a medias
        switch (rol) {
            case CLIENTE -> actualizarCliente(usuario, peticion);
            case VENDEDOR -> actualizarVendedor(usuario, peticion);
            case ADMIN -> actualizarAdministrador(usuario, peticion);
        }
        usuarioRepository.actualizarDatosBasicos(
                idUsuario, peticion.nombre().trim(), peticion.apellidos().trim(), email);
        return obtenerDetalle(idUsuario);
    }

    /**
     * Qué: Valida y guarda los datos propios de un cliente: fecha de nacimiento, tipo, teléfono y DNI.
     * Para qué: Aplicar las reglas de negocio del cliente al editarlo (obligatorios y mayoría de
     *     edad).
     * Cómo: Lanza 400 si falta fecha o tipo o si es menor de 18 años, carga su ficha, copia los campos
     *     y la guarda.
     */
    private void actualizarCliente(Usuario usuario, EdicionUsuarioPeticion peticion) {
        if (peticion.fechaNacimiento() == null || peticion.tipoCliente() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La fecha de nacimiento y el tipo de cliente son obligatorios");
        }
        if (peticion.fechaNacimiento().isAfter(LocalDate.now(ZoneId.systemDefault()).minusYears(18))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El cliente debe ser mayor de edad");
        }
        Cliente cliente = buscarCliente(usuario);
        cliente.setFechaNacimiento(peticion.fechaNacimiento());
        cliente.setTipoCliente(peticion.tipoCliente());
        cliente.setTelefono(normalizarOpcional(peticion.telefono()));
        cliente.setDni(normalizarDni(peticion.dni()));
        clienteRepository.save(cliente);
    }

        /**
     * Qué: Valida y guarda los datos propios de un vendedor: nombre comercial, categoría, teléfono y
     *     DNI.
     * Para qué: Mantener único el nombre comercial y que la categoría exista al editar un vendedor.
     * Cómo: Lanza 400 si falta nombre o categoría o la categoría no existe, 409 si otro vendedor usa
     *     el nombre, y si los datos son válidos los copia a su ficha y la guarda.
     */
    private void actualizarVendedor(Usuario usuario, EdicionUsuarioPeticion peticion) {
        String nombreComercial = peticion.nombreComercial() == null ? "" : peticion.nombreComercial().trim();
        String categoriaId = peticion.categoriaId();
        if (nombreComercial.isEmpty() || categoriaId == null || categoriaId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "El nombre comercial y la categoría son obligatorios");
        }
        if (!categoriaRepository.existsById(categoriaId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La categoría seleccionada no existe");
        }
        if (vendedorRepository.existsByNombreComercialAndUsuarioIdNot(nombreComercial, usuario.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El nombre comercial ya está registrado");
        }
        Vendedor vendedor = buscarVendedor(usuario);
        vendedor.setNombreComercial(nombreComercial);
        vendedor.setCategoria(categoriaId);
        vendedor.setTelefono(normalizarOpcional(peticion.telefono()));
        vendedor.setDni(normalizarDni(peticion.dni()));
        vendedorRepository.save(vendedor);
    }

    /**
     * Qué: Guarda la sede de un administrador.
     * Para qué: Permitir editar el único dato propio de este rol (HU-25).
     * Cómo: Busca su ficha y, si no existe (administradores anteriores a la colección), crea una
     *     nueva; asigna la sede y guarda.
     */
    private void actualizarAdministrador(Usuario usuario, EdicionUsuarioPeticion peticion) {
        // Los administradores creados antes de existir la colección pueden no tener ficha: se crea al editar
        Administrador ficha = administradorRepository.findByUsuarioId(usuario.getId())
                .orElseGet(() -> nuevaFichaAdministrador(usuario));
        ficha.setSede(normalizarOpcional(peticion.sede()));
        administradorRepository.save(ficha);
    }

    /**
     * Qué: Construye una ficha de administrador vacía para un usuario que no la tenía.
     * Para qué: Poder editar la sede de administradores creados antes de que existiera la colección.
     * Cómo: Asocia el usuarioId y usa como fecha de incorporación la de registro del usuario (o ahora
     *     si no la tiene).
     */
    private Administrador nuevaFichaAdministrador(Usuario usuario) {
        Administrador ficha = new Administrador();
        ficha.setUsuarioId(usuario.getId());
        ficha.setFechaIncorporacion(
                usuario.getFechaRegistro() == null ? Instant.now() : usuario.getFechaRegistro());
        return ficha;
    }

    /**
     * Qué: Compone el detalle de un cliente con sus datos comunes y los de su ficha.
     * Para qué: Mostrar en el formulario de edición teléfono, DNI, fecha de nacimiento y tipo de
     *     cliente.
     * Cómo: Lee la ficha de cliente y construye el DTO dejando a null los campos de vendedor y
     *     administrador.
     */
    private UsuarioDetalleDto detalleCliente(Usuario usuario) {
        Cliente cliente = buscarCliente(usuario);
        return new UsuarioDetalleDto(usuario.getId(), usuario.getRol().name(), nombreEstado(usuario),
                usuario.getNombre(), usuario.getApellidos(), usuario.getEmail(),
                cliente.getTelefono(), cliente.getDni(), cliente.getFechaNacimiento(), cliente.getTipoCliente(),
                null, null, null);
    }

    /**
     * Qué: Compone el detalle de un vendedor con sus datos comunes y los de su ficha.
     * Para qué: Mostrar en el formulario de edición nombre comercial, categoría, teléfono y DNI.
     * Cómo: Lee la ficha de vendedor y construye el DTO dejando a null los campos de cliente y
     *     administrador.
     */
    private UsuarioDetalleDto detalleVendedor(Usuario usuario) {
        Vendedor vendedor = buscarVendedor(usuario);
        return new UsuarioDetalleDto(usuario.getId(), usuario.getRol().name(), nombreEstado(usuario),
                usuario.getNombre(), usuario.getApellidos(), usuario.getEmail(),
                vendedor.getTelefono(), vendedor.getDni(), null, null,
                vendedor.getNombreComercial(), vendedor.getCategoria(), null);
    }

    /**
     * Qué: Compone el detalle de un administrador con sus datos comunes y su sede.
     * Para qué: Mostrar en el formulario de edición la sede de un administrador.
     * Cómo: Busca la ficha (si no existe, la sede queda a null) y construye el DTO sin campos de otros
     *     roles.
     */
    private UsuarioDetalleDto detalleAdministrador(Usuario usuario) {
        String sede = administradorRepository.findByUsuarioId(usuario.getId())
                .map(Administrador::getSede)
                .orElse(null);
        return new UsuarioDetalleDto(usuario.getId(), usuario.getRol().name(), nombreEstado(usuario),
                usuario.getNombre(), usuario.getApellidos(), usuario.getEmail(),
                null, null, null, null, null, null, sede);
    }

    /**
     * Qué: Obtiene un usuario por su id.
     * Para qué: Reutilizar la misma comprobación de existencia en detalle y edición.
     * Cómo: Consulta el repositorio y lanza UsuarioNoEncontradoException (404) si no existe.
     */
    private Usuario buscarUsuario(String idUsuario) {
        return usuarioRepository.findById(idUsuario)
                .orElseThrow(() -> new UsuarioNoEncontradoException(idUsuario));
    }

    /**
     * Qué: Obtiene la ficha de cliente de un usuario.
     * Para qué: Evitar repetir la comprobación en el detalle y en la edición.
     * Cómo: Consulta por usuarioId y lanza RecursoNoEncontradoException (404) si no hay ficha.
     */
    private Cliente buscarCliente(Usuario usuario) {
        return clienteRepository.findByUsuarioId(usuario.getId())
                .orElseThrow(() -> new RecursoNoEncontradoException(MENSAJE_DATOS_NO_ENCONTRADOS));
    }

    /**
     * Qué: Obtiene la ficha de vendedor de un usuario.
     * Para qué: Evitar repetir la comprobación en el detalle y en la edición.
     * Cómo: Consulta por usuarioId y lanza RecursoNoEncontradoException (404) si no hay ficha.
     */
    private Vendedor buscarVendedor(Usuario usuario) {
        return vendedorRepository.findByUsuarioId(usuario.getId())
                .orElseThrow(() -> new RecursoNoEncontradoException(MENSAJE_DATOS_NO_ENCONTRADOS));
    }

    /**
     * Qué: Devuelve el rol de un usuario garantizando que no es nulo.
     * Para qué: Poder elegir con seguridad qué ficha leer o editar según el rol.
     * Cómo: Si el rol es null lanza ReglaUsuarioException (409); si no, lo devuelve.
     */
    private static RolUsuario rolDe(Usuario usuario) {
        if (usuario.getRol() == null) {
            throw new ReglaUsuarioException("El usuario no tiene un rol válido asignado");
        }
        return usuario.getRol();
    }

    /**
     * Qué: Devuelve el nombre del estado del usuario como texto.
     * Para qué: Rellenar el DTO de detalle sin fallar con usuarios sin estado guardado.
     * Cómo: Devuelve null si el estado es null y estado.name() en otro caso.
     */
    private static String nombreEstado(Usuario usuario) {
        return usuario.getEstado() == null ? null : usuario.getEstado().name();
    }

    /**
     * Qué: Limpia un texto opcional.
     * Para qué: Guardar null en lugar de cadenas vacías o con espacios en teléfono y sede.
     * Cómo: Devuelve null si es nulo o está en blanco y, si no, el texto sin espacios en los extremos.
     */
    private static String normalizarOpcional(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }

    /**
     * Qué: Normaliza un DNI opcional.
     * Para qué: Guardar siempre los DNI con el mismo formato (letra en mayúscula).
     * Cómo: Aplica normalizarOpcional y pasa el resultado a mayúsculas.
     */
    private static String normalizarDni(String dni) {
        String normalizado = normalizarOpcional(dni);
        return normalizado == null ? null : normalizado.toUpperCase(Locale.ROOT);
    }
}
