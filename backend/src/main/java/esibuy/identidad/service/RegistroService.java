package esibuy.identidad.service;

import java.time.Instant;
import java.util.Locale;

import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import esibuy.identidad.dto.RegistroClientePeticion;
import esibuy.identidad.dto.RegistroVendedorPeticion;
import esibuy.identidad.model.Cliente;
import esibuy.identidad.model.RolUsuario;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.model.Vendedor;
import esibuy.identidad.repository.ClienteRepository;
import esibuy.identidad.repository.UsuarioRepository;
import esibuy.identidad.repository.VendedorRepository;
import esibuy.security.contrasenas.PoliticaContrasena;
import esibuy.tienda.repository.CategoriaRepository;
import esibuy.identidad.model.EstadoUsuario;


@Service
public class RegistroService {

    private final UsuarioRepository usuarioRepository;
    private final VendedorRepository vendedorRepository;
    private final ClienteRepository clienteRepository;
    private final CategoriaRepository categoriaRepository;
    private final PoliticaContrasena politicaContrasena;
    private final PasswordEncoder codificadorContrasena;
    private final ImagenPerfilService imagenPerfilService;

    private static final Logger log =
        LoggerFactory.getLogger(RegistroService.class);

    public RegistroService(
            UsuarioRepository usuarioRepository,
            VendedorRepository vendedorRepository,
            ClienteRepository clienteRepository,
            CategoriaRepository categoriaRepository,
            PoliticaContrasena politicaContrasena,
            PasswordEncoder codificadorContrasena,
            ImagenPerfilService imagenPerfilService) {

        this.usuarioRepository = usuarioRepository;
        this.vendedorRepository = vendedorRepository;
        this.clienteRepository = clienteRepository;
        this.categoriaRepository = categoriaRepository;
        this.politicaContrasena = politicaContrasena;
        this.codificadorContrasena = codificadorContrasena;
        this.imagenPerfilService = imagenPerfilService;
    }

    /**
     * Qué: Registra la cuenta y la ficha de un vendedor.
     * Para qué: Permitir que solicite su incorporación a la plataforma.
     * Cómo: Valida nombre comercial y categoría, crea el usuario base y guarda su ficha.
     */
    public void registrarVendedor(RegistroVendedorPeticion solicitud, MultipartFile imagen) {
        if (solicitud == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Datos de registro requeridos");
        }

        // 1. Validaciones específicas de vendedor
        String nombreComercial = solicitud.nombreComercial().trim();
        if (vendedorRepository.existsByNombreComercial(nombreComercial)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El nombre comercial ya está registrado");
        }

        if (!categoriaRepository.existsById(solicitud.categoriaId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La categoría seleccionada no existe");
        }

        // 2. Creación de la cuenta base (Usuario)
        Usuario usuarioGuardado = crearUsuarioBase(
                solicitud.email(), solicitud.password(), solicitud.nombre(), solicitud.apellidos(), imagen,
                RolUsuario.VENDEDOR);

        // 3. Crear y guardar ficha específica
        Vendedor vendedor = new Vendedor();
        vendedor.setUsuarioId(usuarioGuardado.getId());
        vendedor.setNombreComercial(nombreComercial);
        vendedor.setDni(solicitud.dni().trim().toUpperCase(Locale.ROOT));
        vendedor.setTelefono(solicitud.telefono());
        vendedor.setCategoria(solicitud.categoriaId());

        guardarFicha(usuarioGuardado, () -> vendedorRepository.save(vendedor));
    }

    /**
     * Qué: Registra la cuenta y la ficha de un cliente.
     * Para qué: Permitir que solicite su incorporación a la plataforma.
     * Cómo: Crea el usuario base y guarda una ficha con los datos específicos del cliente.
     */
    public void registrarCliente(RegistroClientePeticion solicitud, MultipartFile imagen) {
        if (solicitud == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Datos de registro requeridos");
        }

        // 1. Creación de la cuenta base (Usuario)
        Usuario usuarioGuardado = crearUsuarioBase(
                solicitud.email(), solicitud.password(), solicitud.nombre(), solicitud.apellidos(), imagen,
                RolUsuario.CLIENTE);

        // 2. Crear y guardar ficha específica
        Cliente cliente = new Cliente();
        cliente.setUsuarioId(usuarioGuardado.getId());
        cliente.setFechaNacimiento(solicitud.fechaNacimiento());
        cliente.setDni(solicitud.dni().trim().toUpperCase(Locale.ROOT));
        cliente.setTelefono(solicitud.telefono());
        cliente.setTipoCliente(solicitud.tipoCliente());

        guardarFicha(usuarioGuardado, () -> clienteRepository.save(cliente));

    }

    /**
     * Qué: Crea los datos comunes de una cuenta nueva.
     * Para qué: Compartir las validaciones y la preparación del usuario entre tipos de registro.
     * Cómo: Normaliza el correo, valida y cifra la contraseña, guarda la imagen y persiste el usuario;
     * si falla la persistencia intenta limpiar la imagen.
     */
    private Usuario crearUsuarioBase(String correoRecibido, String contrasenaRecibida, String nombreRecibido,
            String apellidosRecibidos, MultipartFile imagen, RolUsuario rol) {

        String email = normalizarCorreo(correoRecibido);

        // Utilizamos una respuesta genérica para no revelar si el correo ya existe.
        if (usuarioRepository.existsByEmail(email)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No se ha podido completar el registro. Comprueba los datos introducidos.");
        }

        politicaContrasena.validar(contrasenaRecibida, email, nombreRecibido);
        String contrasenaHasheada = codificadorContrasena.encode(contrasenaRecibida);

        Usuario usuario = new Usuario();
        usuario.setEmail(email);
        usuario.setPasswordHash(contrasenaHasheada);
        usuario.setRol(rol);
        usuario.setEstado(EstadoUsuario.INACTIVO);
        usuario.setNombre(nombreRecibido != null ? nombreRecibido.trim() : "");
        usuario.setApellidos(apellidosRecibidos != null ? apellidosRecibidos.trim() : "");
        usuario.setFechaRegistro(Instant.now());

        // Guardar imagen personalizada o asignar la predeterminada
        String rutaImagen = imagenPerfilService.guardarImagen(imagen);
        usuario.setImagen(rutaImagen);

        try {
            return usuarioRepository.save(usuario);
        } catch (RuntimeException excepcion) {
            limpiarImagenTrasError(rutaImagen, excepcion);
            throw excepcion;
        }
    }

    /**
     * Qué: Guarda la ficha específica de una cuenta recién creada.
     * Para qué: Evitar dejar una cuenta y su imagen si falla el registro de la ficha.
     * Cómo: Ejecuta el guardado y, ante un error, intenta borrar el usuario y limpiar la imagen.
     */
    private void guardarFicha(Usuario usuarioGuardado, Runnable guardado) {
        try {
            guardado.run();
        } catch (RuntimeException excepcion) {
            try {
                usuarioRepository.deleteById(usuarioGuardado.getId());
            } catch (RuntimeException errorLimpiezaUsuario) {
                excepcion.addSuppressed(errorLimpiezaUsuario);
                log.error(
                        "No se pudo revertir el usuario tras fallar el registro",
                        errorLimpiezaUsuario
                );
            }

            limpiarImagenTrasError(usuarioGuardado.getImagen(), excepcion);

            throw excepcion;
        }
    }

    /**
     * Intenta eliminar una imagen creada durante un registro fallido.
     *
     * <p>Si la limpieza falla, conserva la excepción original
     * y registra el error para su diagnóstico.</p>
     *
     * @param rutaImagen ruta pública de la imagen
     * @param excepcionOriginal error que provocó la cancelación del registro
     */
    private void limpiarImagenTrasError(
            String rutaImagen,
            RuntimeException excepcionOriginal) {

        try {
            imagenPerfilService.eliminarImagen(rutaImagen);
        } catch (IOException | RuntimeException errorLimpieza) {
            excepcionOriginal.addSuppressed(errorLimpieza);

            log.error(
                    "No se pudo eliminar la imagen de un registro fallido",
                    errorLimpieza
            );
        }
    }

    /**
     * Qué: Normaliza un correo de registro.
     * Para qué: Comparar y almacenar los correos con un formato uniforme.
     * Cómo: Elimina espacios exteriores, convierte a minúsculas y trata null como texto vacío.
     */
    private String normalizarCorreo(String correo) {
        if (correo == null) {
            return "";
        }
        return correo.trim().toLowerCase(Locale.ROOT);
    }
}