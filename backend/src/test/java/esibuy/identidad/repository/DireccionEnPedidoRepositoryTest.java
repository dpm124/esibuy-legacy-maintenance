package esibuy.identidad.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;

/**
 * HU-08 y HU-09: pruebas del repositorio que lee las direcciones de los pedidos pagados y sin finalizar.
 *
 * MongoTemplate es un mock: se comprueba qué consulta se hace a la colección "pedidos" y qué se devuelve con lo
 * que responde, sin necesitar MongoDB. Cada prueba sigue tres pasos: preparación, acción y comprobación.
 */
@ExtendWith(MockitoExtension.class)
class DireccionEnPedidoRepositoryTest {

    private static final String ID_CLIENTE = "6650f1a2b3c4d5e6f7a8b9c0";

    @Mock
    private MongoTemplate mongoTemplate;

    @InjectMocks
    private DireccionEnPedidoRepository repositorio;

    @Test
    @DisplayName("Busca en «pedidos» los del cliente que están pagados o tramitados (no los en proceso ni los finalizados)")
    void direccionesDePedidosSinFinalizar_consultaLosPedidosPagadosYTramitadosDelCliente() {
        // Preparación
        when(mongoTemplate.find(any(Query.class), eq(Document.class), eq("pedidos"))).thenReturn(List.of());

        // Acción
        repositorio.direccionesDePedidosSinFinalizar(ID_CLIENTE);

        // Comprobación: la consulta filtra por el cliente (como ObjectId y como texto) y por los dos estados
        ArgumentCaptor<Query> consulta = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).find(consulta.capture(), eq(Document.class), eq("pedidos"));
        Document filtro = consulta.getValue().getQueryObject();
        assertThat(filtro.get("clienteId", Document.class).getList("$in", Object.class))
                .containsExactly(new ObjectId(ID_CLIENTE), ID_CLIENTE);
        assertThat(filtro.get("estado", Document.class).getList("$in", Object.class))
                .containsExactly("PAGADO", "TRAMITADO");
    }

    @Test
    @DisplayName("Devuelve la copia de la dirección de cada pedido y se salta los que no tienen")
    void direccionesDePedidosSinFinalizar_devuelveLasDireccionesDeEnvio() {
        // Preparación: dos pedidos con dirección y uno sin ella
        Document casa = new Document("calle", "Calle Toledo");
        Document trabajo = new Document("calle", "Calle Mayor");
        when(mongoTemplate.find(any(Query.class), eq(Document.class), eq("pedidos"))).thenReturn(List.of(
                new Document("estado", "PAGADO").append("direccionEnvio", casa),
                new Document("estado", "PAGADO"),
                new Document("estado", "TRAMITADO").append("direccionEnvio", trabajo)));

        // Acción y comprobación
        assertThat(repositorio.direccionesDePedidosSinFinalizar(ID_CLIENTE)).containsExactly(casa, trabajo);
    }
}
