package esibuy.security.mfa;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;

@SpringBootTest(properties = "spring.mongodb.database=esibuy_mfa_integracion")
@EnabledIfEnvironmentVariable(named = "ESIBUY_RUN_MONGO_IT", matches = "true")
class IndicesMfaIntegracionTest {

    @Autowired
    private MongoTemplate mongoTemplate;

    @Test
    void creaIndicesDeCaducidadYUnicidadDeRecuperacionYContadores() {
        Document expiracionContador = indice("contadores_intentos_autenticacion", "fechaEliminacion");
        Document expiracionRecuperacion = indice("recuperaciones_contrasena", "fechaExpiracion");
        Document hashRecuperacion = indice("recuperaciones_contrasena", "hashToken");

        assertEquals(0L, ((Number) expiracionContador.get("expireAfterSeconds")).longValue());
        assertEquals(0L, ((Number) expiracionRecuperacion.get("expireAfterSeconds")).longValue());
        assertTrue(hashRecuperacion.getBoolean("unique"));
        assertNotNull(indice("recuperaciones_contrasena", "usuarioId"));
    }

    private Document indice(String coleccion, String campo) {
        for (Document indice : mongoTemplate.getCollection(coleccion).listIndexes()) {
            Document claves = indice.get("key", Document.class);
            if (claves != null && claves.size() == 1 && claves.containsKey(campo)) {
                return indice;
            }
        }
        throw new AssertionError("Falta índice " + campo + " en " + coleccion);
    }
}
