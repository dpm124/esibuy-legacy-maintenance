package esibuy.identidad.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import esibuy.tienda.dto.PedidoVendedorDto;
import esibuy.tienda.service.PedidoVendedorService;

/**
 * Prueba de integración de la baja de un cliente (HU-36) contra MongoDB real: inserta los datos de un
 * cliente en todas las colecciones afectadas, ejecuta la baja y comprueba qué se borra, qué se conserva
 * desvinculado y que los datos de otro cliente no se tocan.
 *
 * Como el servicio usa transacciones, necesita MongoDB como replica set: igual que el resto de pruebas de
 * integración con transacciones, solo se ejecuta con la variable de entorno ESIBUY_RUN_MONGO_IT=true.
 */
@SpringBootTest(properties = {
        "spring.mongodb.database=esibuy_hu36_integracion"
})
@EnabledIfEnvironmentVariable(
        named = "ESIBUY_RUN_MONGO_IT",
        matches = "true"
)
class BajaClienteIntegracionTest {

    private static final String PEDIDOS = "pedidos";
    private static final List<String> COLECCIONES_DEL_USUARIO = List.of(
            "clientes", "direcciones", "metodosPago", "listas_productos",
            "configuraciones_totp", "autenticaciones_pendientes", "recuperaciones_contrasena");

    @Autowired
    private BajaClienteService servicio;

    @Autowired
    private SesionService sesiones;

    @Autowired
    private PedidoVendedorService pedidosVendedor;

    @Autowired
    private MongoTemplate mongoTemplate;

    private ObjectId clienteId;
    private String usuarioId;
    private ObjectId otroClienteId;
    private String otroUsuarioId;
    private ObjectId vendedorId;

    /** Ids de los pedidos insertados en cada prueba, para limpiarlos al terminar. */
    private final List<ObjectId> pedidosInsertados = new ArrayList<>();

    @BeforeEach
    void preparar() {
        clienteId = new ObjectId();
        usuarioId = clienteId.toHexString();
        otroClienteId = new ObjectId();
        otroUsuarioId = otroClienteId.toHexString();
        vendedorId = new ObjectId();
        insertarCliente(clienteId);
        insertarCliente(otroClienteId);
    }

    @AfterEach
    void limpiar() {
        for (ObjectId id : List.of(clienteId, otroClienteId)) {
            String texto = id.toHexString();
            mongoTemplate.remove(consulta("_id", id), "usuarios");
            Query delUsuario = Query.query(Criteria.where("usuarioId").in(texto, id));
            COLECCIONES_DEL_USUARIO.forEach(coleccion -> mongoTemplate.remove(delUsuario, coleccion));
            mongoTemplate.remove(delUsuario, "sesiones");
        }
        mongoTemplate.remove(Query.query(Criteria.where("_id").in(pedidosInsertados)), PEDIDOS);
    }

    @Test
    void debeEliminarLosDatosDelClienteYConservarSusPedidosCerrados() {
        // Datos del cliente, con usuarioId guardado unas veces como String y otras como ObjectId.
        insertar("direcciones", new Document("usuarioId", usuarioId).append("calle", "Calle Prueba"));
        insertar("metodosPago", new Document("usuarioId", clienteId).append("tipo", "Bizum"));
        insertar("listas_productos", new Document("usuarioId", usuarioId).append("nombre", "Favoritos")
                .append("esFavoritos", true));
        insertar("listas_productos", new Document("usuarioId", usuarioId).append("nombre", "Regalos")
                .append("esFavoritos", false));
        insertar("configuraciones_totp", new Document("usuarioId", clienteId));
        insertar("autenticaciones_pendientes", new Document("usuarioId", clienteId));
        insertar("recuperaciones_contrasena", new Document("usuarioId", usuarioId));
        String token = sesiones.iniciarSesion(usuarioId).token();

        ObjectId cesta = insertarPedido(clienteId, "EN_PROCESO");
        ObjectId finalizado = insertarPedido(clienteId, "FINALIZADO");
        ObjectId cancelado = insertarPedido(clienteId, "CANCELADO");

        // Datos de otro cliente, que no deben tocarse.
        insertar("direcciones", new Document("usuarioId", otroUsuarioId).append("calle", "Otra calle"));
        ObjectId pedidoDelOtro = insertarPedido(otroClienteId, "FINALIZADO");

        servicio.darDeBaja(usuarioId);

        // Cuenta y datos personales eliminados.
        assertFalse(mongoTemplate.exists(consulta("_id", clienteId), "usuarios"));
        Query delUsuario = Query.query(Criteria.where("usuarioId").in(usuarioId, clienteId));
        for (String coleccion : COLECCIONES_DEL_USUARIO) {
            assertFalse(mongoTemplate.exists(delUsuario, coleccion), "Quedan datos del cliente en " + coleccion);
        }

        // Sesiones revocadas: el token antiguo ya no sirve.
        assertFalse(mongoTemplate.exists(delUsuario, "sesiones"));
        assertTrue(sesiones.buscarSesionVigente(token).isEmpty());

        // Cesta eliminada; pedidos cerrados conservados pero desvinculados.
        assertFalse(mongoTemplate.exists(consulta("_id", cesta), PEDIDOS));
        assertPedidoDesvinculado(finalizado);
        assertPedidoDesvinculado(cancelado);

        // El vendedor sigue viendo el pedido finalizado en su historial.
        List<String> historial = pedidosVendedor.listarHistorial(vendedorId.toHexString()).stream()
                .map(PedidoVendedorDto::id)
                .toList();
        assertTrue(historial.contains(finalizado.toHexString()));
        assertTrue(mongoTemplate.exists(consulta("_id", otroClienteId), "usuarios"));
        assertTrue(mongoTemplate.exists(consulta("usuarioId", otroUsuarioId), "direcciones"));
        assertTrue(mongoTemplate.exists(consulta("usuarioId", otroUsuarioId), "clientes"));
        Document pedidoOtro = mongoTemplate.findOne(consulta("_id", pedidoDelOtro), Document.class, PEDIDOS);
        assertEquals(otroClienteId, pedidoOtro.getObjectId("clienteId"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"PAGADO", "TRAMITADO"})
    void debeImpedirLaBajaConPedidosEnCursoSinBorrarNada(String estado) {
        insertar("direcciones", new Document("usuarioId", usuarioId).append("calle", "Calle Prueba"));
        sesiones.iniciarSesion(usuarioId);
        ObjectId enCurso = insertarPedido(clienteId, estado);
        ObjectId cesta = insertarPedido(clienteId, "EN_PROCESO");
        ObjectId finalizado = insertarPedido(clienteId, "FINALIZADO");

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> servicio.darDeBaja(usuarioId));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        assertTrue(mongoTemplate.exists(consulta("_id", clienteId), "usuarios"));
        assertTrue(mongoTemplate.exists(consulta("usuarioId", usuarioId), "clientes"));
        assertTrue(mongoTemplate.exists(consulta("usuarioId", usuarioId), "direcciones"));
        assertTrue(mongoTemplate.exists(consulta("usuarioId", clienteId), "sesiones"));
        assertTrue(mongoTemplate.exists(consulta("_id", enCurso), PEDIDOS));
        assertTrue(mongoTemplate.exists(consulta("_id", cesta), PEDIDOS));
        Document pedido = mongoTemplate.findOne(consulta("_id", finalizado), Document.class, PEDIDOS);
        assertEquals(clienteId, pedido.getObjectId("clienteId"));
    }

    private void assertPedidoDesvinculado(ObjectId pedidoId) {
        Document pedido = mongoTemplate.findOne(consulta("_id", pedidoId), Document.class, PEDIDOS);
        assertTrue(pedido != null, "El pedido " + pedidoId + " debe conservarse");
        assertFalse(pedido.containsKey("clienteId"), "El pedido " + pedidoId + " debe quedar sin cliente");
        assertEquals(vendedorId, pedido.getObjectId("vendedorId"));
    }

    private void insertarCliente(ObjectId id) {
        String texto = id.toHexString();
        mongoTemplate.insert(new Document("_id", id)
                .append("email", "hu36-" + texto + "@example.test")
                .append("rol", "CLIENTE")
                .append("estado", "ACTIVO")
                .append("nombre", "Cliente HU36"), "usuarios");
        insertar("clientes", new Document("usuarioId", texto).append("tipoCliente", "NORMAL"));
    }

    private void insertar(String coleccion, Document documento) {
        mongoTemplate.insert(documento.append("_id", new ObjectId()), coleccion);
    }

    private ObjectId insertarPedido(ObjectId cliente, String estado) {
        ObjectId id = new ObjectId();
        Date ahora = Date.from(Instant.now());
        mongoTemplate.insert(new Document("_id", id)
                .append("clienteId", cliente)
                .append("vendedorId", vendedorId)
                .append("estado", estado)
                .append("lineas", List.of())
                .append("total", 10.0)
                .append("fechaCreacion", ahora)
                .append("fechaPago", ahora)
                .append("fechaFinalizacion", ahora), PEDIDOS);
        pedidosInsertados.add(id);
        return id;
    }

    private static Query consulta(String campo, Object valor) {
        return Query.query(Criteria.where(campo).is(valor));
    }
}
