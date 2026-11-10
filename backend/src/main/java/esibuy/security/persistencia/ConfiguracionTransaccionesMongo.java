
package esibuy.security.persistencia;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.MongoDatabaseFactory;
import org.springframework.data.mongodb.MongoTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/**
 * Configura las transacciones MongoDB utilizadas por ESIBuy.
 *
 * Permite realizar operaciones atómicas sobre varios
 * documentos mediante un replica set MongoDB.
 */
@Configuration
@EnableTransactionManagement
public class ConfiguracionTransaccionesMongo {

    /**
     * Gestor de transacciones para operaciones MongoDB.
     *
     * @param databaseFactory conexión configurada con MongoDB
     * @return gestor de transacciones
     */
    @Bean("mfaMongoTransactionManager")
    public MongoTransactionManager gestorTransaccionesMongo(
            MongoDatabaseFactory databaseFactory) {

        return new MongoTransactionManager(databaseFactory);
    }
}
