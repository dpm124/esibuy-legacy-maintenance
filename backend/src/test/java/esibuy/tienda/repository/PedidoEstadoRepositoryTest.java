package esibuy.tienda.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import esibuy.tienda.model.LineaPedido;
import esibuy.tienda.model.Pedido;

@ExtendWith(MockitoExtension.class)
class PedidoEstadoRepositoryTest {

    @Mock
    private MongoTemplate mongoTemplate;

    @InjectMocks
    private PedidoEstadoRepository pedidoEstadoRepository;

    @Test
    void reclamarPagoFiltraPorPedidoClienteYEstadoYActualizaEnUnaOperacion() {
        ObjectId pedidoId = new ObjectId();
        ObjectId clienteId = new ObjectId();
        List<LineaPedido> lineas = List.of(new LineaPedido(
                new ObjectId(), new ObjectId(), "Teclado", null,
                new BigDecimal("20.00"), new BigDecimal("10"), 2));
        BigDecimal total = new BigDecimal("36.00");
        Pedido pedidoActualizado = org.mockito.Mockito.mock(Pedido.class);
        when(mongoTemplate.findAndModify(
                any(Query.class), any(Update.class), any(FindAndModifyOptions.class), eq(Pedido.class)))
                .thenReturn(pedidoActualizado);

        Optional<Pedido> resultado =
                pedidoEstadoRepository.marcarComoPagadoSiEstaEnProceso(pedidoId, clienteId, lineas, total);

        assertTrue(resultado.isPresent());
        assertEquals(pedidoActualizado, resultado.get());
        ArgumentCaptor<Query> consulta = ArgumentCaptor.forClass(Query.class);
        ArgumentCaptor<Update> cambio = ArgumentCaptor.forClass(Update.class);
        ArgumentCaptor<FindAndModifyOptions> opciones = ArgumentCaptor.forClass(FindAndModifyOptions.class);
        verify(mongoTemplate).findAndModify(
                consulta.capture(), cambio.capture(), opciones.capture(), eq(Pedido.class));

        Document criterios = consulta.getValue().getQueryObject();
        assertEquals(pedidoId, criterios.getObjectId("_id"));
        assertEquals(clienteId, criterios.getObjectId("clienteId"));
        assertEquals("EN_PROCESO", criterios.getString("estado"));
        Document campos = cambio.getValue().getUpdateObject().get("$set", Document.class);
        assertEquals("PAGADO", campos.getString("estado"));
        assertEquals(lineas, campos.get("lineas"));
        assertEquals(total, campos.get("total"));
        assertTrue(opciones.getValue().isReturnNew());
    }

    @Test
    void liberarPagoSoloModificaUnPedidoDelClienteQueSiguePagado() {
        ObjectId pedidoId = new ObjectId();
        ObjectId clienteId = new ObjectId();
        when(mongoTemplate.updateFirst(any(Query.class), any(Update.class), eq(Pedido.class)))
                .thenReturn(com.mongodb.client.result.UpdateResult.acknowledged(1, 1L, null));

        assertTrue(pedidoEstadoRepository.devolverAProcesoSiSiguePagado(pedidoId, clienteId));

        ArgumentCaptor<Query> consulta = ArgumentCaptor.forClass(Query.class);
        ArgumentCaptor<Update> cambio = ArgumentCaptor.forClass(Update.class);
        verify(mongoTemplate).updateFirst(consulta.capture(), cambio.capture(), eq(Pedido.class));
        Document criterios = consulta.getValue().getQueryObject();
        assertEquals(pedidoId, criterios.getObjectId("_id"));
        assertEquals(clienteId, criterios.getObjectId("clienteId"));
        assertEquals("PAGADO", criterios.getString("estado"));
        Document set = cambio.getValue().getUpdateObject().get("$set", Document.class);
        assertEquals("EN_PROCESO", set.getString("estado"));
        assertTrue(cambio.getValue().getUpdateObject().containsKey("$unset"));
    }
}
