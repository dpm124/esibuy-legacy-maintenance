
package esibuy.identidad.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doThrow;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

@SpringBootTest(properties = {
        "spring.mongodb.database=esibuy_hu37_integracion"
})


@EnabledIfEnvironmentVariable(
        named = "ESIBUY_RUN_MONGO_IT",
        matches = "true"
)

class BajaVendedorServiceIntegracionTest {

    @Autowired
    private BajaVendedorService servicio;

    @Autowired
    private MongoTemplate mongoTemplate;

    @MockitoBean
    private SesionService sesiones;

    @Test
    void debeRevertirBajaCuandoFallaLaRevocacion() {
        ObjectId vendedorId = new ObjectId();
        String usuarioId = vendedorId.toHexString();

        Query usuario = consulta("_id", vendedorId);
        Query asociados = consulta("usuarioId", usuarioId);
        Query productos = consulta("vendedorId", vendedorId);

        try {
            mongoTemplate.insert(
                    new Document("_id", vendedorId)
                            .append("email", "hu37-" + usuarioId + "@example.test")
                            .append("rol", "VENDEDOR")
                            .append("estado", "ACTIVO"),
                    "usuarios");

            mongoTemplate.insert(
                    new Document("_id", new ObjectId())
                            .append("usuarioId", usuarioId)
                            .append("nombreComercial", "HU37-" + usuarioId),
                    "vendedores");

            mongoTemplate.insert(
                    new Document("_id", new ObjectId())
                            .append("vendedorId", vendedorId)
                            .append("nombre", "Producto de prueba"),
                    "productos");

            mongoTemplate.insert(
                    new Document("_id", new ObjectId())
                            .append("vendedorId", vendedorId)
                            .append("estado", "EN_PROCESO"),
                    "pedidos");

            doThrow(new IllegalStateException("Fallo simulado"))
                    .when(sesiones)
                    .revocarSesionesUsuario(usuarioId);

            assertThrows(
                    IllegalStateException.class,
                    () -> servicio.darDeBaja(usuarioId));

            // La transacción debe haber restaurado los documentos.
            assertTrue(mongoTemplate.exists(usuario, "usuarios"));
            assertTrue(mongoTemplate.exists(asociados, "vendedores"));
            assertTrue(mongoTemplate.exists(productos, "productos"));
            assertTrue(mongoTemplate.exists(productos, "pedidos"));

        } finally {
            mongoTemplate.remove(usuario, "usuarios");
            mongoTemplate.remove(asociados, "vendedores");
            mongoTemplate.remove(productos, "productos");
            mongoTemplate.remove(productos, "pedidos");
        }
    }

    private Query consulta(String campo, Object valor) {
        return Query.query(Criteria.where(campo).is(valor));
    }
}
