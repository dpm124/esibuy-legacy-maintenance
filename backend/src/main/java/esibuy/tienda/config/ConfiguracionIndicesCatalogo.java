package esibuy.tienda.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

import esibuy.tienda.model.Producto;
import esibuy.tienda.model.Valoracion;
import esibuy.identidad.model.Vendedor;

/**
 * Crea al arrancar los índices de MongoDB que aceleran la paginación y el filtrado del catálogo
 * (incluyendo el $lookup por productoId sobre valoraciones) incluso con decenas de miles de productos.
 * Si MongoDB no está disponible durante el arranque (por ejemplo en tests aislados), registra un aviso
 * sin impedir el inicio.
 */
@Component
public class ConfiguracionIndicesCatalogo implements ApplicationRunner {

    private static final Logger LOGGER = LoggerFactory.getLogger(ConfiguracionIndicesCatalogo.class);

    private static final String CAMPO_DISPONIBLE = "disponible";
    private static final String CAMPO_STOCK = "stock";
    private static final String CAMPO_PRECIO = "precio";
    private static final String CAMPO_CATEGORIAS = "categorias";
    private static final String CAMPO_PRODUCTO_ID = "productoId";
    private static final String CAMPO_USUARIO_ID = "usuarioId";

    private final MongoTemplate mongoTemplate;

    public ConfiguracionIndicesCatalogo(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public void run(ApplicationArguments argumentos) {
        try {
            mongoTemplate.indexOps(Producto.class).createIndex(new Index()
                    .on(CAMPO_DISPONIBLE, Sort.Direction.ASC)
                    .on(CAMPO_STOCK, Sort.Direction.ASC));

            mongoTemplate.indexOps(Producto.class).createIndex(new Index()
                    .on(CAMPO_DISPONIBLE, Sort.Direction.ASC)
                    .on(CAMPO_STOCK, Sort.Direction.ASC)
                    .on(CAMPO_PRECIO, Sort.Direction.ASC));

            mongoTemplate.indexOps(Producto.class).createIndex(new Index()
                    .on(CAMPO_DISPONIBLE, Sort.Direction.ASC)
                    .on(CAMPO_STOCK, Sort.Direction.ASC)
                    .on(CAMPO_CATEGORIAS, Sort.Direction.ASC));

            mongoTemplate.indexOps(Valoracion.class).createIndex(new Index()
                    .on(CAMPO_PRODUCTO_ID, Sort.Direction.ASC));

            mongoTemplate.indexOps(Vendedor.class).createIndex(new Index()
                    .on(CAMPO_USUARIO_ID, Sort.Direction.ASC));
        } catch (DataAccessException excepcion) {
            LOGGER.warn("No se pudieron asegurar los índices del catálogo en MongoDB", excepcion);
        }
    }
}
