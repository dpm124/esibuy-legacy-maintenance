package esibuy.tienda.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationResults;

import esibuy.tienda.dto.ProductoAdminResumenDto;

class ProductoAdminServiceTest {

    @Mock
    private MongoTemplate mongoTemplate;

    private ProductoAdminService servicio;

    @BeforeEach
    void preparar() {
        MockitoAnnotations.openMocks(this);
        servicio = new ProductoAdminService(mongoTemplate);
    }

    @Test
    void obtenerProductos_filtraAntesDeLaFacetaYpaginaElResultadoEnMongo() {
        Document fila = new Document("id", "producto-1")
                .append("nombre", "Teclado")
                .append("precio", 29.90)
                .append("stock", 4)
                .append("disponible", true)
                .append("imagen", "/imagen.jpg")
                .append("vendedorId", "vendedor-1")
                .append("nombreVendedor", "Tienda Ana")
                .append("emailVendedor", "ana@example.com")
                .append("estadoVendedor", "ACTIVO");
        Document agregacionResultado = new Document("metadatos", List.of(new Document("total", 25L)))
                .append("datos", List.of(fila));
        when(mongoTemplate.aggregate(any(Aggregation.class), eq("productos"), eq(Document.class)))
                .thenReturn(new AggregationResults<>(List.of(agregacionResultado), new Document()));

        Page<ProductoAdminResumenDto> resultado = servicio.obtenerProductos(
                true,
                "ACTIVO",
                null,
                "teclado",
                PageRequest.of(1, 10));

        assertThat(resultado.getContent()).containsExactly(new ProductoAdminResumenDto(
                "producto-1", "Teclado", new java.math.BigDecimal("29.9"), 4, true,
                "/imagen.jpg", "vendedor-1", "Tienda Ana", "ana@example.com", "ACTIVO"));
        assertThat(resultado.getTotalElements()).isEqualTo(25);
        assertThat(resultado.getTotalPages()).isEqualTo(3);
        assertThat(resultado.getNumber()).isEqualTo(1);
        assertThat(resultado.getSize()).isEqualTo(10);

        ArgumentCaptor<Aggregation> captor = ArgumentCaptor.forClass(Aggregation.class);
        verify(mongoTemplate).aggregate(captor.capture(), eq("productos"), eq(Document.class));
        String pipeline = captor.getValue().toString();
        int filtros = pipeline.indexOf("$match");
        int facet = pipeline.indexOf("$facet");
        assertThat(pipeline).contains("$lookup", "estadoVendedorAdmin", "disponibleAdmin")
                .contains("$regularExpression", "$count", "$skip", "$limit");
        assertThat(filtros).isGreaterThanOrEqualTo(0).isLessThan(facet);
    }
}
