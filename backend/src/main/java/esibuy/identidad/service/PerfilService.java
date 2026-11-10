package esibuy.identidad.service;

import java.util.Locale;

import org.springframework.stereotype.Service;

import esibuy.exception.RecursoNoEncontradoException;
import esibuy.exception.UsuarioNoEncontradoException;
import esibuy.identidad.dto.ModificarPerfilPeticion;
import esibuy.identidad.dto.PerfilClienteDto;
import esibuy.identidad.model.Cliente;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.ClienteRepository;
import esibuy.identidad.repository.UsuarioRepository;

/** HU-03 y HU-35: el cliente consulta y modifica su propio perfil. */
@Service
public class PerfilService {

    private final UsuarioRepository usuarioRepository;
    private final ClienteRepository clienteRepository;

    public PerfilService(UsuarioRepository usuarioRepository, ClienteRepository clienteRepository) {
        this.usuarioRepository = usuarioRepository;
        this.clienteRepository = clienteRepository;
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
     * Qué: Guarda los cambios que el cliente hace en su perfil y devuelve el perfil
     * actualizado.
     * Para qué: Que el cliente mantenga al día sus datos y cambie entre Normal y
     * Premium (HU-35).
     * Cómo: Actualiza DNI, teléfono, fecha de nacimiento y tipo en su ficha, y
     * nombre y apellidos con
     * un update parcial del usuario; el email no se toca. El catálogo lee el tipo
     * en cada
     * petición, así que el cambio se aplica solo.
     */
    public PerfilClienteDto modificarPerfil(String idUsuario, ModificarPerfilPeticion peticion) {
        Usuario usuario = buscarUsuario(idUsuario);
        Cliente cliente = buscarCliente(idUsuario);

        cliente.setDni(peticion.dni().trim().toUpperCase(Locale.ROOT));
        cliente.setTelefono(peticion.telefono());
        cliente.setFechaNacimiento(peticion.fechaNacimiento());
        // El catálogo lee el tipo en cada petición, así que el cambio se aplica desde
        // la siguiente consulta
        cliente.setTipoCliente(peticion.tipoCliente());
        clienteRepository.save(cliente);

        usuario.setNombre(peticion.nombre().trim());
        usuario.setApellidos(peticion.apellidos().trim());
        usuarioRepository.actualizarDatosBasicos(
                idUsuario, usuario.getNombre(), usuario.getApellidos(), usuario.getEmail());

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
                usuario.getFechaRegistro());
    }
}
