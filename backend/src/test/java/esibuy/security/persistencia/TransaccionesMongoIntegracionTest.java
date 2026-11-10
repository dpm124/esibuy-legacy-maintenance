
package esibuy.security.persistencia;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;

import org.bson.Document;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Comprueba las transacciones reales contra MongoDB.
 *
 * Utiliza exclusivamente una base de datos de integración
 * y requiere activación explícita mediante variable de entorno.
 */
@SpringBootTest(properties = {
        "spring.mongodb.database=esibuy_mfa_integracion"
})
@EnabledIfEnvironmentVariable(
        named = "ESIBUY_RUN_MONGO_IT",
        matches = "true"
)
class TransaccionesMongoIntegracionTest {

    private static final String BASE_PRUEBA =
            "esibuy_mfa_integracion";

    private static final String COLECCION_PROCESOS =
            "prueba_mfa_procesos";

    private static final String COLECCION_CONFIGURACIONES =
            "prueba_mfa_configuraciones";

    @Autowired
    private MongoTemplate mongoTemplate;

    @Autowired
    @Qualifier("mfaMongoTransactionManager")
    private PlatformTransactionManager gestorTransacciones;

    private TransactionTemplate transacciones;

    @BeforeEach
    void preparar() {
        // Protección para no escribir accidentalmente
        // en la base de datos normal de ESIBuy.
        assertEquals(
                BASE_PRUEBA,
                mongoTemplate.getDb().getName(),
                "La prueba debe usar una base de datos aislada"
        );

        transacciones = new TransactionTemplate(
                gestorTransacciones);

        if (!mongoTemplate.collectionExists(COLECCION_PROCESOS)) {
            mongoTemplate.createCollection(COLECCION_PROCESOS);
        }

        if (!mongoTemplate.collectionExists(
                COLECCION_CONFIGURACIONES)) {
            mongoTemplate.createCollection(
                    COLECCION_CONFIGURACIONES);
        }
    }

    @Test
    void debeConfirmarAmbasOperaciones() {
        String identificador = UUID.randomUUID().toString();

        try {
            transacciones.executeWithoutResult(estado -> {
                insertarDocumentos(identificador);
            });

            assertTrue(existe(
                    COLECCION_PROCESOS, identificador));

            assertTrue(existe(
                    COLECCION_CONFIGURACIONES, identificador));

        } finally {
            limpiar(identificador);
        }
    }

    @Test
    void debeRevertirAmbasOperacionesSiHayError() {
        String identificador = UUID.randomUUID().toString();

        try {
            assertThrows(IllegalStateException.class, () ->
                    transacciones.executeWithoutResult(estado -> {
                        insertarDocumentos(identificador);

                        // Simulamos un fallo antes del commit.
                        throw new IllegalStateException(
                                "Fallo simulado");
                    })
            );

            // Ningún documento debe permanecer en MongoDB.
            assertFalse(existe(
                    COLECCION_PROCESOS, identificador));

            assertFalse(existe(
                    COLECCION_CONFIGURACIONES, identificador));

        } finally {
            limpiar(identificador);
        }
    }

    private void insertarDocumentos(String identificador) {
        mongoTemplate.insert(
                new Document("_id", identificador)
                        .append("estado", "PENDIENTE"),
                COLECCION_PROCESOS);

        mongoTemplate.insert(
                new Document("_id", identificador)
                        .append("activa", true),
                COLECCION_CONFIGURACIONES);
    }

    private boolean existe(
            String coleccion, String identificador) {

        Query consulta = Query.query(
                Criteria.where("_id").is(identificador));

        return mongoTemplate.exists(consulta, coleccion);
    }

    private void limpiar(String identificador) {
        Query consulta = Query.query(
                Criteria.where("_id").is(identificador));

        mongoTemplate.remove(
                consulta, COLECCION_PROCESOS);

        mongoTemplate.remove(
                consulta, COLECCION_CONFIGURACIONES);
    }
}
