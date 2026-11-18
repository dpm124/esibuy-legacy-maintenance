package esibuy.identidad.service;

import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import esibuy.exception.RecursoNoEncontradoException;
import esibuy.exception.UsuarioNoEncontradoException;
import esibuy.identidad.dto.ModificarPerfilVendedorPeticion;
import esibuy.identidad.dto.PerfilVendedorDto;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.model.Vendedor;
import esibuy.identidad.repository.UsuarioRepository;
import esibuy.identidad.repository.VendedorRepository;
import esibuy.tienda.repository.CategoriaRepository;

/** HDU 332: consulta y edición del perfil por parte del propio vendedor. */
@Service
public class PerfilVendedorService {

    private final UsuarioRepository usuarioRepository;
    private final VendedorRepository vendedorRepository;
    private final CategoriaRepository categoriaRepository;

    public PerfilVendedorService(
            UsuarioRepository usuarioRepository,
            VendedorRepository vendedorRepository,
            CategoriaRepository categoriaRepository) {
        this.usuarioRepository = usuarioRepository;
        this.vendedorRepository = vendedorRepository;
        this.categoriaRepository = categoriaRepository;
    }

    /**
     * Qué: Devuelve el perfil del vendedor con sesión.
     * Para qué: Rellenar el formulario de "Mi cuenta" del vendedor (HDU 332).
     * Cómo: Lee la cuenta y la ficha de vendedor y las combina en un PerfilVendedorDto.
     */
    public PerfilVendedorDto obtenerPerfil(String idUsuario) {
        Usuario usuario = buscarUsuario(idUsuario);
        Vendedor vendedor = buscarVendedor(idUsuario);
        return aPerfil(usuario, vendedor);
    }

    /**
     * Qué: Guarda los datos editados del perfil del vendedor.
     * Para qué: Permitir que el vendedor corrija sus datos sin pasar por el administrador (HDU 332).
     * Cómo: Lanza 400 si la categoría no existe y 409 si otro vendedor usa ese nombre comercial; si
     *     todo es válido guarda primero la ficha (donde puede saltar el índice único), después el
     *     nombre y apellidos de la cuenta (el email no se toca) y devuelve el perfil actualizado.
     */
    public PerfilVendedorDto modificarPerfil(String idUsuario, ModificarPerfilVendedorPeticion peticion) {
        Usuario usuario = buscarUsuario(idUsuario);
        Vendedor vendedor = buscarVendedor(idUsuario);

        String nombre = peticion.nombre().trim();
        String apellidos = peticion.apellidos().trim();
        String nombreComercial = peticion.nombreComercial().trim();
        String categoriaId = peticion.categoriaId().trim();

        if (!categoriaRepository.existsById(categoriaId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La categoría seleccionada no existe");
        }
        if (vendedorRepository.existsByNombreComercialAndUsuarioIdNot(nombreComercial, idUsuario)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El nombre comercial ya está registrado");
        }

        vendedor.setNombreComercial(nombreComercial);
        vendedor.setCategoria(categoriaId);
        vendedor.setDni(peticion.dni().trim().toUpperCase(Locale.ROOT));
        vendedor.setTelefono(limpiarTelefono(peticion.telefono()));
        vendedorRepository.save(vendedor);

        usuarioRepository.actualizarDatosBasicos(idUsuario, nombre, apellidos, usuario.getEmail());
        usuario.setNombre(nombre);
        usuario.setApellidos(apellidos);
        return aPerfil(usuario, vendedor);
    }

    /**
     * Qué: Obtiene la cuenta de un usuario por su id.
     * Para qué: Reutilizar la misma comprobación de existencia al consultar y al editar.
     * Cómo: Consulta el repositorio y lanza UsuarioNoEncontradoException (404) si no existe.
     */
    private Usuario buscarUsuario(String idUsuario) {
        return usuarioRepository.findById(idUsuario)
                .orElseThrow(() -> new UsuarioNoEncontradoException(idUsuario));
    }

    /**
     * Qué: Obtiene la ficha de vendedor de un usuario.
     * Para qué: Reutilizar la misma comprobación al consultar y al editar.
     * Cómo: Consulta por usuarioId y lanza RecursoNoEncontradoException (404) si no hay ficha.
     */
    private Vendedor buscarVendedor(String idUsuario) {
        return vendedorRepository.findByUsuarioId(idUsuario)
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró el perfil del vendedor"));
    }

    /**
     * Qué: Normaliza el teléfono opcional.
     * Para qué: No guardar cadenas vacías como si fueran un teléfono.
     * Cómo: Devuelve null si viene vacío o nulo y, si no, el teléfono sin espacios alrededor.
     */
    private static String limpiarTelefono(String telefono) {
        if (telefono == null || telefono.isBlank()) {
            return null;
        }
        return telefono.trim();
    }

    /**
     * Qué: Compone el perfil con los datos de la cuenta y de la ficha.
     * Para qué: Devolver el mismo formato en la consulta y tras guardar.
     * Cómo: Copia los campos de Usuario y Vendedor en un PerfilVendedorDto.
     */
    private PerfilVendedorDto aPerfil(Usuario usuario, Vendedor vendedor) {
        return new PerfilVendedorDto(
                usuario.getNombre(),
                usuario.getApellidos(),
                usuario.getEmail(),
                vendedor.getNombreComercial(),
                vendedor.getCategoria(),
                vendedor.getDni(),
                vendedor.getTelefono(),
                usuario.getImagen(),
                usuario.getFechaRegistro());
    }
}