package esibuy.identidad.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.UpdateDefinition;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import esibuy.identidad.model.RolUsuario;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.UsuarioRepository;

/**
 * Pruebas unitarias de BajaClienteService (HU-36). MongoTemplate está simulado: se comprueba qué consultas
 * se lanzan, sobre qué colecciones y en qué orden.
 */
@ExtendWith(MockitoExtension.class)
class BajaClienteServiceTest {

    private static final String USUARIO_ID = "507f1f77bcf86cd799439011";
    private static final String PEDIDOS = "pedidos";
    private static final String IMAGEN = "/imagenes/usuarios/foto.jpg";

    @Mock
    private UsuarioRepository usuarios;

    @Mock
    private SesionService sesiones;

    @Mock
    private ImagenPerfilService imagenes;

    @Mock
    private MongoTemplate mongoTemplate;

    @InjectMocks
    private BajaClienteService servicio;

    private Usuario crearUsuario(RolUsuario rol, String imagen) {
        Usuario usuario = new Usuario();
        usuario.setId(USUARIO_ID);
        usuario.setRol(rol);
        usuario.setImagen(imagen);
        return usuario;
    }

    private Usuario prepararCliente(String imagen) {
        Usuario cliente = crearUsuario(RolUsuario.CLIENTE, imagen);
        when(usuarios.findById(USUARIO_ID)).thenReturn(Optional.of(cliente));
        return cliente;
    }

    /** Devuelve los valores de un filtro {campo: {$in: [...]}} de una consulta. */
    private static List<Object> valoresIn(Query consulta, String campo) {
        Document condicion = consulta.getQueryObject().get(campo, Document.class);
        return new ArrayList<>((Collection<?>) condicion.get("$in"));
    }

    private static final List<Object> IDS_DEL_CLIENTE = List.of(USUARIO_ID, new ObjectId(USUARIO_ID));

    @Test
    void debeRechazarUsuarioInexistente() {
        when(usuarios.findById(USUARIO_ID)).thenReturn(Optional.empty());

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> servicio.darDeBaja(USUARIO_ID));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        verifyNoInteractions(mongoTemplate, sesiones, imagenes);
    }

    @Test
    void debeRechazarUnVendedor() {
        when(usuarios.findById(USUARIO_ID)).thenReturn(Optional.of(crearUsuario(RolUsuario.VENDEDOR, null)));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> servicio.darDeBaja(USUARIO_ID));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
        verifyNoInteractions(mongoTemplate, sesiones, imagenes);
        verify(usuarios, never()).delete(any(Usuario.class));
    }

    @Test
    void debeRechazarUnAdministrador() {
        when(usuarios.findById(USUARIO_ID)).thenReturn(Optional.of(crearUsuario(RolUsuario.ADMIN, null)));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> servicio.darDeBaja(USUARIO_ID));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
        verifyNoInteractions(mongoTemplate, sesiones, imagenes);
    }

    @Test
    void debeBloquearLaBajaConPedidosEnCursoSinBorrarNada() {
        prepararCliente(IMAGEN);
        when(mongoTemplate.exists(any(Query.class), eq(PEDIDOS))).thenReturn(true);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> servicio.darDeBaja(USUARIO_ID));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        assertEquals(BajaClienteService.MENSAJE_PEDIDOS_EN_CURSO, error.getReason());
        verify(mongoTemplate, never()).remove(any(Query.class), anyString());
        verify(mongoTemplate, never()).updateMulti(any(Query.class), any(UpdateDefinition.class), anyString());
        verifyNoInteractions(sesiones, imagenes);
        verify(usuarios, never()).delete(any(Usuario.class));
    }

    @Test
    void laComprobacionDePedidosEnCursoBuscaPagadosYTramitadosDelCliente() {
        prepararCliente(null);
        when(mongoTemplate.exists(any(Query.class), eq(PEDIDOS))).thenReturn(true);

        assertThrows(ResponseStatusException.class, () -> servicio.darDeBaja(USUARIO_ID));

        ArgumentCaptor<Query> consulta = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).exists(consulta.capture(), eq(PEDIDOS));
        assertEquals(IDS_DEL_CLIENTE, valoresIn(consulta.getValue(), "clienteId"));
        assertEquals(List.of("PAGADO", "TRAMITADO"), valoresIn(consulta.getValue(), "estado"));
    }

    @Test
    void debeBorrarSoloLasCestasYComprasSinPagar() {
        prepararCliente(null);

        servicio.darDeBaja(USUARIO_ID);

        ArgumentCaptor<Query> consulta = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).remove(consulta.capture(), eq(PEDIDOS));
        assertEquals(IDS_DEL_CLIENTE, valoresIn(consulta.getValue(), "clienteId"));
        assertEquals(List.of("EN_PROCESO"), valoresIn(consulta.getValue(), "estado"));
    }

    @Test
    void debeDesvincularLosPedidosCerradosSinBorrarlos() {
        prepararCliente(null);

        servicio.darDeBaja(USUARIO_ID);

        ArgumentCaptor<Query> consulta = ArgumentCaptor.forClass(Query.class);
        ArgumentCaptor<UpdateDefinition> cambio = ArgumentCaptor.forClass(UpdateDefinition.class);
        verify(mongoTemplate).updateMulti(consulta.capture(), cambio.capture(), eq(PEDIDOS));

        assertEquals(IDS_DEL_CLIENTE, valoresIn(consulta.getValue(), "clienteId"));
        assertEquals(List.of("FINALIZADO", "CANCELADO"), valoresIn(consulta.getValue(), "estado"));
        Document unset = cambio.getValue().getUpdateObject().get("$unset", Document.class);
        assertTrue(unset.containsKey("clienteId"));
    }

    @Test
    void debeBorrarLosDatosDelClienteEnTodasSusColecciones() {
        prepararCliente(null);

        servicio.darDeBaja(USUARIO_ID);

        for (String coleccion : List.of("clientes", "direcciones", "metodosPago", "listas_productos",
                "configuraciones_totp", "autenticaciones_pendientes", "recuperaciones_contrasena")) {
            ArgumentCaptor<Query> consulta = ArgumentCaptor.forClass(Query.class);
            verify(mongoTemplate).remove(consulta.capture(), eq(coleccion));
            assertEquals(IDS_DEL_CLIENTE, valoresIn(consulta.getValue(), "usuarioId"),
                    "Debe buscar por el id como String y como ObjectId en " + coleccion);
        }
    }

    @Test
    void debeRevocarLasSesionesYBorrarElUsuarioElUltimo() {
        Usuario cliente = prepararCliente(null);

        servicio.darDeBaja(USUARIO_ID);

        InOrder orden = inOrder(mongoTemplate, sesiones, usuarios);
        orden.verify(mongoTemplate).exists(any(Query.class), eq(PEDIDOS));
        orden.verify(mongoTemplate).remove(any(Query.class), eq(PEDIDOS));
        orden.verify(mongoTemplate).updateMulti(any(Query.class), any(UpdateDefinition.class), eq(PEDIDOS));
        orden.verify(mongoTemplate).remove(any(Query.class), eq("recuperaciones_contrasena"));
        orden.verify(sesiones).revocarSesionesUsuario(USUARIO_ID);
        orden.verify(usuarios).delete(cliente);
    }

    @Test
    void conUnIdQueNoEsObjectIdBuscaSoloPorElTexto() {
        String idTexto = "cliente-antiguo";
        Usuario cliente = crearUsuario(RolUsuario.CLIENTE, null);
        when(usuarios.findById(idTexto)).thenReturn(Optional.of(cliente));

        servicio.darDeBaja(idTexto);

        ArgumentCaptor<Query> consulta = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).remove(consulta.capture(), eq("direcciones"));
        assertEquals(List.of(idTexto), valoresIn(consulta.getValue(), "usuarioId"));
        verify(usuarios).delete(cliente);
    }

    @Test
    void debeBorrarLaFotoDePerfil() throws IOException {
        prepararCliente(IMAGEN);

        servicio.darDeBaja(USUARIO_ID);

        verify(imagenes).eliminarImagen(IMAGEN);
    }

    @Test
    void sinFotoDePerfilNoIntentaBorrarNingunFichero() {
        prepararCliente(null);

        servicio.darDeBaja(USUARIO_ID);

        verifyNoInteractions(imagenes);
    }

    @Test
    void unFalloAlBorrarLaFotoNoDeshaceLaBaja() throws IOException {
        Usuario cliente = prepararCliente(IMAGEN);
        doThrow(new IOException("disco")).when(imagenes).eliminarImagen(IMAGEN);

        assertDoesNotThrow(() -> servicio.darDeBaja(USUARIO_ID));

        verify(usuarios).delete(cliente);
    }
}
