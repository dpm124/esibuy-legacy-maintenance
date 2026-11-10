package esibuy.identidad.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import esibuy.identidad.dto.EdicionUsuarioPeticion;
import esibuy.identidad.dto.UsuarioDetalleDto;
import esibuy.identidad.model.Cliente;
import esibuy.identidad.model.EstadoUsuario;
import esibuy.identidad.model.RolUsuario;
import esibuy.identidad.model.TipoCliente;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.model.Vendedor;
import esibuy.identidad.repository.AdministradorRepository;
import esibuy.identidad.repository.ClienteRepository;
import esibuy.identidad.repository.UsuarioRepository;
import esibuy.identidad.repository.VendedorRepository;
import esibuy.tienda.repository.CategoriaRepository;

class EdicionUsuarioServiceTest {

    private static final String ID_CLIENTE = "cliente-1";
    private static final String ID_VENDEDOR = "vendedor-1";

    private UsuarioRepository usuarioRepository;
    private ClienteRepository clienteRepository;
    private VendedorRepository vendedorRepository;
    private CategoriaRepository categoriaRepository;
    private EdicionUsuarioService servicio;

    @BeforeEach
    void preparar() {
        usuarioRepository = mock(UsuarioRepository.class);
        clienteRepository = mock(ClienteRepository.class);
        vendedorRepository = mock(VendedorRepository.class);
        categoriaRepository = mock(CategoriaRepository.class);
        servicio = new EdicionUsuarioService(usuarioRepository, clienteRepository, vendedorRepository,
                mock(AdministradorRepository.class), categoriaRepository);
    }

    private static Usuario usuario(String id, RolUsuario rol) {
        return new Usuario(id, "Laura", "García", id + "@esibuy.com", rol, EstadoUsuario.ACTIVO, Instant.now());
    }

    private static Cliente cliente() {
        Cliente cliente = new Cliente();
        cliente.setUsuarioId(ID_CLIENTE);
        cliente.setFechaNacimiento(LocalDate.of(1998, 5, 14));
        cliente.setTipoCliente(TipoCliente.NORMAL);
        cliente.setDni("12345678Z");
        cliente.setTelefono("612345678");
        return cliente;
    }

    private static EdicionUsuarioPeticion edicionCliente(LocalDate nacimiento, TipoCliente tipo) {
        return new EdicionUsuarioPeticion("Laura", "García", "Laura@Esibuy.com", "600111222", "87654321x",
                nacimiento, tipo, null, null, null);
    }

    private static EdicionUsuarioPeticion edicionVendedor(String nombreComercial, String categoriaId) {
        return new EdicionUsuarioPeticion("Carlos", "Ruiz", "carlos@esibuy.com", null, null,
                null, null, nombreComercial, categoriaId, null);
    }

    @Test
    @DisplayName("El detalle de un cliente incluye los datos de su ficha")
    void obtenerDetalle_cliente_devuelveDatosDeLaFicha() {
        when(usuarioRepository.findById(ID_CLIENTE)).thenReturn(Optional.of(usuario(ID_CLIENTE, RolUsuario.CLIENTE)));
        when(clienteRepository.findByUsuarioId(ID_CLIENTE)).thenReturn(Optional.of(cliente()));

        UsuarioDetalleDto detalle = servicio.obtenerDetalle(ID_CLIENTE);

        assertThat(detalle.rol()).isEqualTo("CLIENTE");
        assertThat(detalle.telefono()).isEqualTo("612345678");
        assertThat(detalle.tipoCliente()).isEqualTo(TipoCliente.NORMAL);
        assertThat(detalle.nombreComercial()).isNull();
    }

    @Test
    @DisplayName("Editar un cliente actualiza su ficha y los datos comunes con el email normalizado")
    void actualizar_cliente_guardaFichaYDatosBasicos() {
        when(usuarioRepository.findById(ID_CLIENTE)).thenReturn(Optional.of(usuario(ID_CLIENTE, RolUsuario.CLIENTE)));
        when(clienteRepository.findByUsuarioId(ID_CLIENTE)).thenReturn(Optional.of(cliente()));

        servicio.actualizar(ID_CLIENTE, edicionCliente(LocalDate.of(1990, 1, 1), TipoCliente.PREMIUM));

        ArgumentCaptor<Cliente> captor = ArgumentCaptor.forClass(Cliente.class);
        verify(clienteRepository).save(captor.capture());
        assertThat(captor.getValue().getTipoCliente()).isEqualTo(TipoCliente.PREMIUM);
        assertThat(captor.getValue().getDni()).isEqualTo("87654321X");
        verify(usuarioRepository).actualizarDatosBasicos(ID_CLIENTE, "Laura", "García", "laura@esibuy.com");
    }

    @Test
    @DisplayName("Un email de otro usuario se rechaza con 409")
    void actualizar_emailDeOtroUsuario_devuelveConflicto() {
        when(usuarioRepository.findById(ID_CLIENTE)).thenReturn(Optional.of(usuario(ID_CLIENTE, RolUsuario.CLIENTE)));
        when(usuarioRepository.existsByEmailAndIdNot("laura@esibuy.com", ID_CLIENTE)).thenReturn(true);
        EdicionUsuarioPeticion peticion = edicionCliente(LocalDate.of(1990, 1, 1), TipoCliente.NORMAL);

        assertThatThrownBy(() -> servicio.actualizar(ID_CLIENTE, peticion))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        excepcion -> assertThat(excepcion.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
        verify(usuarioRepository, never()).actualizarDatosBasicos(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("Un cliente menor de edad se rechaza con 400 y no se modifica nada")
    void actualizar_clienteMenorDeEdad_devuelveBadRequest() {
        when(usuarioRepository.findById(ID_CLIENTE)).thenReturn(Optional.of(usuario(ID_CLIENTE, RolUsuario.CLIENTE)));
        EdicionUsuarioPeticion peticion = edicionCliente(LocalDate.now().minusYears(10), TipoCliente.NORMAL);

        assertThatThrownBy(() -> servicio.actualizar(ID_CLIENTE, peticion))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        excepcion -> assertThat(excepcion.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        verify(clienteRepository, never()).save(any());
        verify(usuarioRepository, never()).actualizarDatosBasicos(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("Un nombre comercial usado por otro vendedor se rechaza con 409")
    void actualizar_vendedorNombreComercialRepetido_devuelveConflicto() {
        when(usuarioRepository.findById(ID_VENDEDOR))
                .thenReturn(Optional.of(usuario(ID_VENDEDOR, RolUsuario.VENDEDOR)));
        when(categoriaRepository.existsById("cat-1")).thenReturn(true);
        when(vendedorRepository.existsByNombreComercialAndUsuarioIdNot("TechStore", ID_VENDEDOR)).thenReturn(true);
        EdicionUsuarioPeticion peticion = edicionVendedor("TechStore", "cat-1");

        assertThatThrownBy(() -> servicio.actualizar(ID_VENDEDOR, peticion))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        excepcion -> assertThat(excepcion.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
        verify(vendedorRepository, never()).save(any(Vendedor.class));
    }

    @Test
    @DisplayName("Una categoría inexistente se rechaza con 400")
    void actualizar_vendedorCategoriaInexistente_devuelveBadRequest() {
        when(usuarioRepository.findById(ID_VENDEDOR))
                .thenReturn(Optional.of(usuario(ID_VENDEDOR, RolUsuario.VENDEDOR)));
        when(categoriaRepository.existsById("cat-x")).thenReturn(false);
        EdicionUsuarioPeticion peticion = edicionVendedor("TechStore", "cat-x");

        assertThatThrownBy(() -> servicio.actualizar(ID_VENDEDOR, peticion))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        excepcion -> assertThat(excepcion.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
    }
}
