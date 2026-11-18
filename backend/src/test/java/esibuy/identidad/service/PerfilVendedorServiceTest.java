package esibuy.identidad.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import esibuy.exception.RecursoNoEncontradoException;
import esibuy.exception.UsuarioNoEncontradoException;
import esibuy.identidad.dto.ModificarPerfilVendedorPeticion;
import esibuy.identidad.dto.PerfilVendedorDto;
import esibuy.identidad.model.EstadoUsuario;
import esibuy.identidad.model.RolUsuario;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.model.Vendedor;
import esibuy.identidad.repository.UsuarioRepository;
import esibuy.identidad.repository.VendedorRepository;
import esibuy.tienda.repository.CategoriaRepository;

@ExtendWith(MockitoExtension.class)
class PerfilVendedorServiceTest {

    private static final String ID = "vendedor-1";

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private VendedorRepository vendedorRepository;

    @Mock
    private CategoriaRepository categoriaRepository;

    @InjectMocks
    private PerfilVendedorService servicio;

    private static Usuario usuario() {
        return new Usuario(ID, "Marta", "Ruiz", "marta@esibuy.com", RolUsuario.VENDEDOR,
                EstadoUsuario.ACTIVO, Instant.parse("2026-01-01T00:00:00Z"));
    }

    private static Vendedor vendedor() {
        Vendedor vendedor = new Vendedor();
        vendedor.setUsuarioId(ID);
        vendedor.setNombreComercial("Tienda Marta");
        vendedor.setCategoria("cat-1");
        vendedor.setDni("12345678Z");
        vendedor.setTelefono("612345678");
        return vendedor;
    }

    private static ModificarPerfilVendedorPeticion peticion(String nombreComercial, String categoriaId,
            String telefono) {
        return new ModificarPerfilVendedorPeticion(" Marta Elena ", "Ruiz Pérez", nombreComercial, categoriaId,
                "87654321x", telefono);
    }

    @Test
    @DisplayName("El perfil reúne los datos de la cuenta y de la ficha del vendedor")
    void obtenerPerfil_devuelveDatosDelVendedor() {
        when(usuarioRepository.findById(ID)).thenReturn(Optional.of(usuario()));
        when(vendedorRepository.findByUsuarioId(ID)).thenReturn(Optional.of(vendedor()));

        PerfilVendedorDto perfil = servicio.obtenerPerfil(ID);

        assertThat(perfil.nombre()).isEqualTo("Marta");
        assertThat(perfil.email()).isEqualTo("marta@esibuy.com");
        assertThat(perfil.nombreComercial()).isEqualTo("Tienda Marta");
        assertThat(perfil.categoriaId()).isEqualTo("cat-1");
        assertThat(perfil.dni()).isEqualTo("12345678Z");
        assertThat(perfil.telefono()).isEqualTo("612345678");
    }

    @Test
    @DisplayName("Sin cuenta de usuario no hay perfil")
    void obtenerPerfil_usuarioInexistente_lanzaNoEncontrado() {
        when(usuarioRepository.findById(ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.obtenerPerfil(ID)).isInstanceOf(UsuarioNoEncontradoException.class);
    }

    @Test
    @DisplayName("Sin ficha de vendedor no hay perfil")
    void obtenerPerfil_sinFicha_lanzaNoEncontrado() {
        when(usuarioRepository.findById(ID)).thenReturn(Optional.of(usuario()));
        when(vendedorRepository.findByUsuarioId(ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.obtenerPerfil(ID)).isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    @DisplayName("Modificar el perfil guarda la ficha y el nombre sin tocar el email")
    void modificarPerfil_guardaFichaYDatosBasicos() {
        when(usuarioRepository.findById(ID)).thenReturn(Optional.of(usuario()));
        when(vendedorRepository.findByUsuarioId(ID)).thenReturn(Optional.of(vendedor()));
        when(categoriaRepository.existsById("cat-2")).thenReturn(true);
        when(vendedorRepository.existsByNombreComercialAndUsuarioIdNot("Tienda Marta Hogar", ID)).thenReturn(false);

        PerfilVendedorDto perfil = servicio.modificarPerfil(ID, peticion(" Tienda Marta Hogar ", "cat-2", "600111222"));

        ArgumentCaptor<Vendedor> captor = ArgumentCaptor.forClass(Vendedor.class);
        verify(vendedorRepository).save(captor.capture());
        assertThat(captor.getValue().getNombreComercial()).isEqualTo("Tienda Marta Hogar");
        assertThat(captor.getValue().getCategoria()).isEqualTo("cat-2");
        assertThat(captor.getValue().getDni()).isEqualTo("87654321X");
        assertThat(captor.getValue().getTelefono()).isEqualTo("600111222");
        verify(usuarioRepository).actualizarDatosBasicos(ID, "Marta Elena", "Ruiz Pérez", "marta@esibuy.com");
        assertThat(perfil.nombre()).isEqualTo("Marta Elena");
        assertThat(perfil.email()).isEqualTo("marta@esibuy.com");
    }

    @Test
    @DisplayName("El teléfono es opcional: si no llega se guarda vacío")
    void modificarPerfil_sinTelefono_guardaNulo() {
        when(usuarioRepository.findById(ID)).thenReturn(Optional.of(usuario()));
        when(vendedorRepository.findByUsuarioId(ID)).thenReturn(Optional.of(vendedor()));
        when(categoriaRepository.existsById("cat-1")).thenReturn(true);
        when(vendedorRepository.existsByNombreComercialAndUsuarioIdNot("Tienda Marta", ID)).thenReturn(false);

        servicio.modificarPerfil(ID, peticion("Tienda Marta", "cat-1", null));

        ArgumentCaptor<Vendedor> captor = ArgumentCaptor.forClass(Vendedor.class);
        verify(vendedorRepository).save(captor.capture());
        assertThat(captor.getValue().getTelefono()).isNull();
    }

    @Test
    @DisplayName("Si otro vendedor ya usa el nombre comercial responde 409 y no guarda nada")
    void modificarPerfil_nombreComercialRepetido_lanzaConflicto() {
        when(usuarioRepository.findById(ID)).thenReturn(Optional.of(usuario()));
        when(vendedorRepository.findByUsuarioId(ID)).thenReturn(Optional.of(vendedor()));
        when(categoriaRepository.existsById("cat-1")).thenReturn(true);
        when(vendedorRepository.existsByNombreComercialAndUsuarioIdNot("Tienda Repetida", ID)).thenReturn(true);

        assertThatThrownBy(() -> servicio.modificarPerfil(ID, peticion("Tienda Repetida", "cat-1", null)))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        excepcion -> assertThat(excepcion.getStatusCode().value()).isEqualTo(409));

        verify(vendedorRepository, never()).save(any());
        verify(usuarioRepository, never()).actualizarDatosBasicos(any(), any(), any(), any());
    }

    @Test
    @DisplayName("Si la categoría no existe responde 400 y no guarda nada")
    void modificarPerfil_categoriaInexistente_lanzaPeticionIncorrecta() {
        when(usuarioRepository.findById(ID)).thenReturn(Optional.of(usuario()));
        when(vendedorRepository.findByUsuarioId(ID)).thenReturn(Optional.of(vendedor()));
        when(categoriaRepository.existsById("cat-x")).thenReturn(false);

        assertThatThrownBy(() -> servicio.modificarPerfil(ID, peticion("Tienda Marta", "cat-x", null)))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        excepcion -> assertThat(excepcion.getStatusCode().value()).isEqualTo(400));

        verify(vendedorRepository, never()).save(any());
        verify(usuarioRepository, never()).actualizarDatosBasicos(any(), any(), any(), any());
    }

    @Test
    @DisplayName("Sin ficha de vendedor no se puede modificar el perfil")
    void modificarPerfil_sinFicha_lanzaNoEncontrado() {
        when(usuarioRepository.findById(ID)).thenReturn(Optional.of(usuario()));
        when(vendedorRepository.findByUsuarioId(ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.modificarPerfil(ID, peticion("Tienda Marta", "cat-1", null)))
                .isInstanceOf(RecursoNoEncontradoException.class);

        verify(usuarioRepository, never()).actualizarDatosBasicos(any(), any(), any(), any());
    }
}