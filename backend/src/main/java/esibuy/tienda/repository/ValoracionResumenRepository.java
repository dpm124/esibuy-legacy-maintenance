package esibuy.tienda.repository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.stereotype.Repository;

import esibuy.tienda.dto.ResumenValoracionDto;

/*
Calcula la media y el número de valoraciones de un producto con una agregación de MongoDB, para no
traer todas las valoraciones a memoria (HU-19).
*/
@Repository
public class ValoracionResumenRepository {

    private static final String COLECCION = "valoraciones";
    private static final String CAMPO_ID_GRUPO = "_id";
    private static final String CAMPO_PRODUCTO_ID = "productoId";
    private static final String CAMPO_PUNTUACION = "puntuacion";
    private static final String CAMPO_MEDIA = "media";
    private static final String CAMPO_TOTAL = "total";
    private static final int DECIMALES_MEDIA = 1;

    private final MongoTemplate mongoTemplate;

    public ValoracionResumenRepository(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    /**
     * Qué: Calcula la media de estrellas y el número de valoraciones de un
     * producto.
     * Para qué: Mostrarlas en el detalle del producto (HU-19) y, más adelante, en
     * el catálogo.
     * Cómo: Agrega por producto con avg y count; la media se redondea a un decimal.
     * Sin valoraciones
     * devuelve media null y total 0.
     */
    public ResumenValoracionDto resumenDeProducto(ObjectId productoId) {
        Aggregation agregacion = Aggregation.newAggregation(
                Aggregation.match(Criteria.where(CAMPO_PRODUCTO_ID).is(productoId)),
                Aggregation.group(CAMPO_PRODUCTO_ID)
                        .avg(CAMPO_PUNTUACION).as(CAMPO_MEDIA)
                        .count().as(CAMPO_TOTAL));

        Document resultado = mongoTemplate.aggregate(agregacion, COLECCION, Document.class)
                .getUniqueMappedResult();
        return resultado == null ? new ResumenValoracionDto(null, 0) : aResumen(resultado);
    }

    /**
     * Qué: Calcula la media y el número de valoraciones de un conjunto de productos como un único grupo.
     * Para qué: Obtener la nota media global de un vendedor sobre todas sus valoraciones (PBI 286).
     * Cómo: Una agregación sin clave de grupo con avg y count, así la media se redondea una sola vez y no
     *     arrastra el redondeo de cada producto. Sin valoraciones devuelve media null y total 0.
     */
    public ResumenValoracionDto resumenGlobalDeProductos(Collection<ObjectId> productoIds) {
        if (productoIds.isEmpty()) {
            return new ResumenValoracionDto(null, 0);
        }

        Aggregation agregacion = Aggregation.newAggregation(
                Aggregation.match(Criteria.where(CAMPO_PRODUCTO_ID).in(productoIds)),
                Aggregation.group()
                        .avg(CAMPO_PUNTUACION).as(CAMPO_MEDIA)
                        .count().as(CAMPO_TOTAL));

        Document resultado = mongoTemplate.aggregate(agregacion, COLECCION, Document.class)
                .getUniqueMappedResult();
        return resultado == null ? new ResumenValoracionDto(null, 0) : aResumen(resultado);
    }

    /**
     * Qué: Calcula la media y el número de valoraciones de varios productos a la
     * vez.
     * Para qué: Mostrarlas en las tarjetas del catálogo sin lanzar una consulta por
     * producto.
     * Cómo: Una única agregación agrupa por producto. Los productos sin
     * valoraciones no aparecen en el mapa.
     */
    public Map<ObjectId, ResumenValoracionDto> resumenDeProductos(Collection<ObjectId> productoIds) {
        if (productoIds.isEmpty()) {
            return Map.of();
        }

        Aggregation agregacion = Aggregation.newAggregation(
                Aggregation.match(Criteria.where(CAMPO_PRODUCTO_ID).in(productoIds)),
                Aggregation.group(CAMPO_PRODUCTO_ID)
                        .avg(CAMPO_PUNTUACION).as(CAMPO_MEDIA)
                        .count().as(CAMPO_TOTAL));

        List<Document> resultados = mongoTemplate.aggregate(agregacion, COLECCION, Document.class)
                .getMappedResults();

        Map<ObjectId, ResumenValoracionDto> resumenes = new HashMap<>();
        for (Document resultado : resultados) {
            resumenes.put(resultado.getObjectId(CAMPO_ID_GRUPO), aResumen(resultado));
        }
        return resumenes;
    }

    /**
     * Qué: Convierte un resultado de la agregación en el resumen de valoraciones.
     * Para qué: Compartir la conversión entre la consulta de un producto y la de
     * varios.
     * Cómo: Lee media y total del documento y redondea la media a un decimal.
     */
    private static ResumenValoracionDto aResumen(Document resultado) {
        double media = ((Number) resultado.get(CAMPO_MEDIA)).doubleValue();
        long total = ((Number) resultado.get(CAMPO_TOTAL)).longValue();
        return new ResumenValoracionDto(redondear(media), total);
    }

    /**
     * Qué: Redondea la media de valoraciones.
     * Para qué: Mostrarla con la precisión definida para el resumen.
     * Cómo: Usa BigDecimal con un decimal y redondeo HALF_UP.
     */
    private static double redondear(double media) {
        return BigDecimal.valueOf(media).setScale(DECIMALES_MEDIA, RoundingMode.HALF_UP).doubleValue();
    }
}