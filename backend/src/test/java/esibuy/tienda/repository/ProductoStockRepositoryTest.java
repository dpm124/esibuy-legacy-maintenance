package esibuy.tienda.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationUpdate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.UpdateDefinition;

import com.mongodb.client.result.UpdateResult;

import esibuy.tienda.model.Producto;

@ExtendWith(MockitoExtension.class)
class ProductoStockRepositoryTest {

    @Mock
    private MongoTemplate mongoTemplate;

    @InjectMocks
    private ProductoStockRepository productoStockRepository;

    @Test
    void alDescontarLasUltimasUnidadesDesactivaElProductoEnLaMismaOperacion() {
        ObjectId productoId = new ObjectId();
        int cantidad = 3;
        when(mongoTemplate.updateFirst(any(Query.class), any(UpdateDefinition.class), eq(Producto.class)))
                .thenReturn(UpdateResult.acknowledged(1, 1L, null));

        assertTrue(productoStockRepository.descontar(productoId, cantidad));

        ArgumentCaptor<Query> consultaCaptor = ArgumentCaptor.forClass(Query.class);
        ArgumentCaptor<UpdateDefinition> cambioCaptor = ArgumentCaptor.forClass(UpdateDefinition.class);
        verify(mongoTemplate).updateFirst(consultaCaptor.capture(), cambioCaptor.capture(), eq(Producto.class));

        assertEquals(productoId, consultaCaptor.getValue().getQueryObject().getObjectId("_id"));
        assertEquals(new Document("$gte", cantidad),
                consultaCaptor.getValue().getQueryObject().get("stock"));
        assertEquals(true, consultaCaptor.getValue().getQueryObject().get("disponible"));

        AggregationUpdate cambio = (AggregationUpdate) cambioCaptor.getValue();
        List<Document> pipeline = cambio.toPipeline(Aggregation.DEFAULT_CONTEXT);
        assertEquals(2, pipeline.size());
        assertEquals(
                new Document("$subtract", List.of("$stock", cantidad)),
                ((Document) pipeline.get(0).get("$set")).get("stock"));
        assertEquals(
                new Document("$gt", List.of("$stock", 0)),
                ((Document) pipeline.get(1).get("$set")).get("disponible"));
    }

    @Test
    void siElDescuentoNoModificaElProductoDevuelveFalse() {
        when(mongoTemplate.updateFirst(any(Query.class), any(UpdateDefinition.class), eq(Producto.class)))
                .thenReturn(UpdateResult.acknowledged(0, 0L, null));

        assertFalse(productoStockRepository.descontar(new ObjectId(), 1));
    }

    @Test
    void alRevertirUnaReservaRestauraElStockYLaDisponibilidadAtomicamente() {
        when(mongoTemplate.updateFirst(any(Query.class), any(UpdateDefinition.class), eq(Producto.class)))
                .thenReturn(UpdateResult.acknowledged(1, 1L, null));
        ObjectId productoId = new ObjectId();

        productoStockRepository.revertirDescuento(productoId, 2);

        ArgumentCaptor<Query> consultaCaptor = ArgumentCaptor.forClass(Query.class);
        ArgumentCaptor<UpdateDefinition> cambioCaptor = ArgumentCaptor.forClass(UpdateDefinition.class);
        verify(mongoTemplate).updateFirst(consultaCaptor.capture(), cambioCaptor.capture(), eq(Producto.class));
        assertEquals(productoId, consultaCaptor.getValue().getQueryObject().getObjectId("_id"));

        Document cambio = cambioCaptor.getValue().getUpdateObject();
        assertEquals(2, ((Document) cambio.get("$inc")).get("stock"));
        assertEquals(true, ((Document) cambio.get("$set")).get("disponible"));
    }

    @Test
    void reponerSoloIncrementaElStock() {
        when(mongoTemplate.updateFirst(any(Query.class), any(UpdateDefinition.class), eq(Producto.class)))
                .thenReturn(UpdateResult.acknowledged(1, 1L, null));

        productoStockRepository.reponer(new ObjectId(), 4);

        ArgumentCaptor<UpdateDefinition> cambioCaptor = ArgumentCaptor.forClass(UpdateDefinition.class);
        verify(mongoTemplate).updateFirst(any(Query.class), cambioCaptor.capture(), eq(Producto.class));
        assertEquals(4, ((Document) cambioCaptor.getValue().getUpdateObject().get("$inc")).get("stock"));
        assertFalse(cambioCaptor.getValue().getUpdateObject().containsKey("$set"));
    }
}
