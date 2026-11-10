
package esibuy.identidad.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;

import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest(properties = {
        "spring.mongodb.database=esibuy_hu37_integracion"
})
class BajaVendedorTransaccionIT {

    private static final String COLECCION_USUARIOS =
            "hu37_prueba_usuarios";

    private static final String COLECCION_PRODUCTOS =
            "hu37_prueba_productos";

    @Autowired
    private MongoTemplate mongoTemplate;

    @Autowired
    @Qualifier("mfaMongoTransactionManager")
    private PlatformTransactionManager gestor;

    @Test
    void debeRevertirEliminacionesSiFallaLaTransaccion() {
        String id = UUID.randomUUID().toString();

        Query consulta = Query.query(
                Criteria.where("_id").is(id));

        mongoTemplate.insert(
                new Document("_id", id),
                COLECCION_USUARIOS);

        mongoTemplate.insert(
                new Document("_id", id),
                COLECCION_PRODUCTOS);

        try {
            IllegalStateException error = assertThrows(
                    IllegalStateException.class,
                    () -> ejecutarBorradoFallido(id));

            assertEquals("Fallo simulado", error.getMessage());

            assertTrue(mongoTemplate.exists(
                    consulta, COLECCION_USUARIOS));

            assertTrue(mongoTemplate.exists(
                    consulta, COLECCION_PRODUCTOS));

        } finally {
            mongoTemplate.remove(
                    consulta, COLECCION_USUARIOS);

            mongoTemplate.remove(
                    consulta, COLECCION_PRODUCTOS);
        }
    }

    private void ejecutarBorradoFallido(String id) {
        TransactionTemplate transaccion =
                new TransactionTemplate(gestor);

        Query consulta = Query.query(
                Criteria.where("_id").is(id));

        transaccion.executeWithoutResult(estado -> {
            mongoTemplate.remove(
                    consulta, COLECCION_USUARIOS);

            mongoTemplate.remove(
                    consulta, COLECCION_PRODUCTOS);

            throw new IllegalStateException("Fallo simulado");
        });
    }
}
