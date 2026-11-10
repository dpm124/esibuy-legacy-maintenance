package esibuy.identidad.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;

import java.util.List;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/**
 * Comprueba que la baja de un cliente (HU-36) no deja la cuenta a medias: se hace fallar el penúltimo paso
 * (revocar las sesiones), cuando ya se han borrado la cesta, los datos y desvinculado los pedidos.
 * Necesita que MongoDB sea un replica set, así que solo se ejecuta con la variable de entorno ESIBUY_RUN_MONGO_IT=true.
 */

@SpringBootTest(properties = {
        "spring.mongodb.database=esibuy_hu36_integracion"
})
@EnabledIfEnvironmentVariable(
        named = "ESIBUY_RUN_MONGO_IT",
        matches = "true"
)
class BajaClienteTransaccionIntegracionTest {

    private static final String PEDIDOS = "pedidos";

    @Autowired
    private BajaClienteService servicio;

    @Autowired
    private MongoTemplate mongoTemplate;

    @MockitoSpyBean
    private SesionService sesiones;

    private final ObjectId clienteId = new ObjectId();
    private final String usuarioId = clienteId.toHexString();
    private final ObjectId cesta = new ObjectId();
    private final ObjectId finalizado = new ObjectId();

    @AfterEach
    void limpiar() {
        mongoTemplate.remove(consulta("_id", clienteId), "usuarios");
        Query delUsuario = Query.query(Criteria.where("usuarioId").in(usuarioId, clienteId));
        for (String coleccion : List.of("clientes", "direcciones", "listas_productos", "sesiones")) {
            mongoTemplate.remove(delUsuario, coleccion);
        }
        mongoTemplate.remove(Query.query(Criteria.where("_id").in(cesta, finalizado)), PEDIDOS);
    }

    @Test
    void siFallaUnPasoNoSeBorraNiSeDesvinculaNada() {
        mongoTemplate.insert(new Document("_id", clienteId)
                .append("email", "hu36-tx-" + usuarioId + "@example.test")
                .append("rol", "CLIENTE")
                .append("estado", "ACTIVO"), "usuarios");
        mongoTemplate.insert(new Document("usuarioId", usuarioId), "clientes");
        mongoTemplate.insert(new Document("usuarioId", usuarioId).append("calle", "Calle Prueba"), "direcciones");
        mongoTemplate.insert(new Document("usuarioId", usuarioId).append("esFavoritos", true), "listas_productos");
        mongoTemplate.insert(new Document("_id", cesta).append("clienteId", clienteId)
                .append("estado", "EN_PROCESO"), PEDIDOS);
        mongoTemplate.insert(new Document("_id", finalizado).append("clienteId", clienteId)
                .append("estado", "FINALIZADO"), PEDIDOS);

        doThrow(new IllegalStateException("Fallo simulado")).when(sesiones).revocarSesionesUsuario(anyString());

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> servicio.darDeBaja(usuarioId));
        assertEquals("Fallo simulado", error.getMessage());

        assertTrue(mongoTemplate.exists(consulta("_id", clienteId), "usuarios"));
        assertTrue(mongoTemplate.exists(consulta("usuarioId", usuarioId), "clientes"));
        assertTrue(mongoTemplate.exists(consulta("usuarioId", usuarioId), "direcciones"));
        assertTrue(mongoTemplate.exists(consulta("usuarioId", usuarioId), "listas_productos"));
        assertTrue(mongoTemplate.exists(consulta("_id", cesta), PEDIDOS));
        Document pedido = mongoTemplate.findOne(consulta("_id", finalizado), Document.class, PEDIDOS);
        assertEquals(clienteId, pedido.getObjectId("clienteId"));
    }

    private static Query consulta(String campo, Object valor) {
        return Query.query(Criteria.where(campo).is(valor));
    }
}
