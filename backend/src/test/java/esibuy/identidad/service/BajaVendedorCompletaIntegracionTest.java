
package esibuy.identidad.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import esibuy.identidad.model.Sesion;

@SpringBootTest(properties = {
        "spring.mongodb.database=esibuy_hu37_integracion"
})
@EnabledIfEnvironmentVariable(
        named = "ESIBUY_RUN_MONGO_IT",
        matches = "true"
)
class BajaVendedorCompletaIntegracionTest {

    @Autowired
    private BajaVendedorService servicio;

    @Autowired
    private SesionService sesiones;

    @Autowired
    private MongoTemplate mongoTemplate;

    @Test
    void debeEliminarVendedorYConservarHistorico() {
        ObjectId vendedorId = new ObjectId();
        String usuarioId = vendedorId.toHexString();

        ObjectId perfilId = new ObjectId();
        ObjectId productoId = new ObjectId();
        ObjectId cestaId = new ObjectId();
        ObjectId finalizadoId = new ObjectId();
        ObjectId canceladoId = new ObjectId();

        Query usuario = consulta("_id", vendedorId);
        Query perfil = consulta("_id", perfilId);
        Query producto = consulta("_id", productoId);
        Query cesta = consulta("_id", cestaId);
        Query finalizado = consulta("_id", finalizadoId);
        Query cancelado = consulta("_id", canceladoId);
        Query asociados = consulta("usuarioId", usuarioId);

        try {
            mongoTemplate.insert(
                    new Document("_id", vendedorId)
                            .append("email", "hu37-" + usuarioId + "@example.test")
                            .append("rol", "VENDEDOR")
                            .append("estado", "ACTIVO"),
                    "usuarios");

            mongoTemplate.insert(
                    new Document("_id", perfilId)
                            .append("usuarioId", usuarioId)
                            .append("nombreComercial", "HU37-" + usuarioId),
                    "vendedores");

            mongoTemplate.insert(
                    new Document("_id", productoId)
                            .append("vendedorId", vendedorId)
                            .append("nombre", "Producto de prueba"),
                    "productos");

            insertarPedido(cestaId, vendedorId, "EN_PROCESO");
            insertarPedido(finalizadoId, vendedorId, "FINALIZADO");
            insertarPedido(canceladoId, vendedorId, "CANCELADO");

            mongoTemplate.insert(
                    new Document("_id", new ObjectId())
                            .append("usuarioId", usuarioId),
                    "configuraciones_totp");

            mongoTemplate.insert(
                    new Document("_id", new ObjectId())
                            .append("usuarioId", usuarioId),
                    "autenticaciones_pendientes");

            mongoTemplate.insert(
                    new Document("_id", new ObjectId())
                            .append("usuarioId", usuarioId),
                    "recuperaciones_contrasena");

            sesiones.iniciarSesion(usuarioId);

            // Ejecutar la baja real.
            servicio.darDeBaja(usuarioId);

            // Cuenta y perfil eliminados.
            assertFalse(mongoTemplate.exists(usuario, "usuarios"));
            assertFalse(mongoTemplate.exists(perfil, "vendedores"));

            // Productos y cestas eliminados.
            assertFalse(mongoTemplate.exists(producto, "productos"));
            assertFalse(mongoTemplate.exists(cesta, "pedidos"));

            // Historial conservado.
            assertTrue(mongoTemplate.exists(finalizado, "pedidos"));
            assertTrue(mongoTemplate.exists(cancelado, "pedidos"));

            // Credenciales y sesiones eliminadas.
            assertFalse(mongoTemplate.exists(asociados, Sesion.class));

            assertFalse(mongoTemplate.exists(
                    asociados, "configuraciones_totp"));

            assertFalse(mongoTemplate.exists(
                    asociados, "autenticaciones_pendientes"));

            assertFalse(mongoTemplate.exists(
                    asociados, "recuperaciones_contrasena"));

        } finally {
            mongoTemplate.remove(usuario, "usuarios");
            mongoTemplate.remove(perfil, "vendedores");
            mongoTemplate.remove(producto, "productos");
            mongoTemplate.remove(cesta, "pedidos");
            mongoTemplate.remove(finalizado, "pedidos");
            mongoTemplate.remove(cancelado, "pedidos");

            mongoTemplate.remove(asociados, "sesiones");
            mongoTemplate.remove(asociados, "configuraciones_totp");
            mongoTemplate.remove(asociados, "autenticaciones_pendientes");
            mongoTemplate.remove(asociados, "recuperaciones_contrasena");
        }
    }

    private void insertarPedido(
            ObjectId id,
            ObjectId vendedorId,
            String estado) {

        mongoTemplate.insert(
                new Document("_id", id)
                        .append("vendedorId", vendedorId)
                        .append("estado", estado),
                "pedidos");
    }

    private Query consulta(String campo, Object valor) {
        return Query.query(Criteria.where(campo).is(valor));
    }

    @ParameterizedTest
    @ValueSource(strings = {"PAGADO", "TRAMITADO"})
    void debeImpedirBajaConPedidosPendientes(String estado) {
        ObjectId vendedorId = new ObjectId();
        String usuarioId = vendedorId.toHexString();

        ObjectId productoId = new ObjectId();
        ObjectId pedidoId = new ObjectId();

        Query usuario = consulta("_id", vendedorId);
        Query producto = consulta("_id", productoId);
        Query pedido = consulta("_id", pedidoId);
        Query sesionesUsuario = consulta("usuarioId", usuarioId);

        try {
            mongoTemplate.insert(
                    new Document("_id", vendedorId)
                            .append("email", "hu37-" + usuarioId + "@example.test")
                            .append("rol", "VENDEDOR")
                            .append("estado", "ACTIVO"),
                    "usuarios");

            mongoTemplate.insert(
                    new Document("_id", productoId)
                            .append("vendedorId", vendedorId)
                            .append("nombre", "Producto de prueba"),
                    "productos");

            insertarPedido(pedidoId, vendedorId, estado);

            sesiones.iniciarSesion(usuarioId);

            ResponseStatusException error = assertThrows(
                    ResponseStatusException.class,
                    () -> servicio.darDeBaja(usuarioId));

            assertEquals(HttpStatus.CONFLICT, error.getStatusCode());

            // Ningún dato debe haberse eliminado.
            assertTrue(mongoTemplate.exists(usuario, "usuarios"));
            assertTrue(mongoTemplate.exists(producto, "productos"));
            assertTrue(mongoTemplate.exists(pedido, "pedidos"));
            assertTrue(mongoTemplate.exists(sesionesUsuario, Sesion.class));

        } finally {
            mongoTemplate.remove(usuario, "usuarios");
            mongoTemplate.remove(producto, "productos");
            mongoTemplate.remove(pedido, "pedidos");
            mongoTemplate.remove(sesionesUsuario, "sesiones");
        }
    }

}
