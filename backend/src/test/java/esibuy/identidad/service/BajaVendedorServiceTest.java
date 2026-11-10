
package esibuy.identidad.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import esibuy.identidad.model.RolUsuario;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.UsuarioRepository;
import esibuy.tienda.model.Pedido;
import esibuy.tienda.model.Producto;

@ExtendWith(MockitoExtension.class)
class BajaVendedorServiceTest {

    private static final String USUARIO_ID =
            "507f1f77bcf86cd799439011";

    @Mock
    private UsuarioRepository usuarios;

    @Mock
    private SesionService sesiones;

    @Mock
    private MongoTemplate mongoTemplate;

    @InjectMocks
    private BajaVendedorService servicio;

    private Usuario crearUsuario(RolUsuario rol) {
        Usuario usuario = new Usuario();
        usuario.setId(USUARIO_ID);
        usuario.setRol(rol);
        return usuario;
    }

    @Test
    void debeRechazarUsuarioInexistente() {
        when(usuarios.findById(USUARIO_ID))
                .thenReturn(Optional.empty());

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> servicio.darDeBaja(USUARIO_ID));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        verifyNoInteractions(mongoTemplate, sesiones);
    }

    @Test
    void debeRechazarUsuarioQueNoEsVendedor() {
        Usuario cliente = crearUsuario(RolUsuario.CLIENTE);

        when(usuarios.findById(USUARIO_ID))
                .thenReturn(Optional.of(cliente));

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> servicio.darDeBaja(USUARIO_ID));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
        verifyNoInteractions(mongoTemplate, sesiones);
        verify(usuarios, never()).delete(any(Usuario.class));
    }

    @Test
    void debeRechazarIdentificadorInvalido() {
        String identificador = "id-invalido";
        Usuario vendedor = crearUsuario(RolUsuario.VENDEDOR);

        when(usuarios.findById(identificador))
                .thenReturn(Optional.of(vendedor));

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> servicio.darDeBaja(identificador));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verifyNoInteractions(mongoTemplate, sesiones);
    }

    @Test
    void debeBloquearBajaConPedidosPendientes() {
        Usuario vendedor = crearUsuario(RolUsuario.VENDEDOR);

        when(usuarios.findById(USUARIO_ID))
                .thenReturn(Optional.of(vendedor));

        when(mongoTemplate.exists(
                any(Query.class), eq(Pedido.class)))
                .thenReturn(true);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> servicio.darDeBaja(USUARIO_ID));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(usuarios, never()).delete(any(Usuario.class));
        verifyNoInteractions(sesiones);
        verify(mongoTemplate, never()).remove(
                any(Query.class), eq(Producto.class));
    }

    @Test
    void debeEliminarVendedorSinPedidosPendientes() {
        Usuario vendedor = crearUsuario(RolUsuario.VENDEDOR);

        when(usuarios.findById(USUARIO_ID))
                .thenReturn(Optional.of(vendedor));

        when(mongoTemplate.exists(
                any(Query.class), eq(Pedido.class)))
                .thenReturn(false);

        servicio.darDeBaja(USUARIO_ID);

        verify(mongoTemplate).remove(
                any(Query.class), eq(Pedido.class));

        verify(mongoTemplate).remove(
                any(Query.class), eq(Producto.class));

        verify(mongoTemplate).remove(
                any(Query.class), eq("vendedores"));

        verify(mongoTemplate).remove(
                any(Query.class), eq("configuraciones_totp"));

        verify(mongoTemplate).remove(
                any(Query.class), eq("autenticaciones_pendientes"));

        verify(mongoTemplate).remove(
                any(Query.class), eq("recuperaciones_contrasena"));

        verify(sesiones).revocarSesionesUsuario(USUARIO_ID);
        verify(usuarios).delete(vendedor);
    }
}
