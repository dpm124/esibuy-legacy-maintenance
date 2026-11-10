package esibuy.tienda.repository;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

/*
Lee el nombre comercial de las tiendas por nombre de colección, para no depender de las clases de
vendedores. Acepta el usuarioId como texto o como ObjectId porque hay datos guardados de las dos formas.
*/
@Repository
public class TiendaRepository {

    private static final String COLECCION_VENDEDORES = "vendedores";
    private static final String CAMPO_USUARIO_ID = "usuarioId";
    private static final String CAMPO_NOMBRE_COMERCIAL = "nombreComercial";

    private final MongoTemplate mongoTemplate;

    public TiendaRepository(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    /**
     * Qué: Obtiene los nombres comerciales de varios vendedores.
     * Para qué: Asociar los productos con sus tiendas.
     * Cómo: Consulta las dos representaciones de usuarioId y crea un mapa por ObjectId.
     */
    public Map<ObjectId, String> obtenerNombresComerciales(Collection<ObjectId> vendedoresIds) {
        List<Object> identificadores = new ArrayList<>();
        vendedoresIds.forEach(id -> {
            identificadores.add(id.toHexString());
            identificadores.add(id);
        });
        Query consulta = Query.query(Criteria.where(CAMPO_USUARIO_ID).in(identificadores));

        return mongoTemplate.find(consulta, Document.class, COLECCION_VENDEDORES).stream()
                .collect(Collectors.toMap(
                        vendedor -> aObjectId(vendedor.get(CAMPO_USUARIO_ID)),
                        vendedor -> vendedor.getString(CAMPO_NOMBRE_COMERCIAL),
                        (primero, segundo) -> primero));
    }

    /**
     * Qué: Convierte una referencia de usuario a ObjectId.
     * Para qué: Unificar las claves del mapa de tiendas.
     * Cómo: Conserva los ObjectId y transforma las demás referencias desde texto.
     */
    private ObjectId aObjectId(Object usuarioId) {
        return usuarioId instanceof ObjectId id ? id : new ObjectId(usuarioId.toString());
    }
}