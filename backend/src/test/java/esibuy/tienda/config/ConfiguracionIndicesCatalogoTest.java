package esibuy.tienda.config;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.IndexOperations;

import esibuy.tienda.model.Producto;
import esibuy.tienda.model.Valoracion;
import esibuy.identidad.model.Vendedor;

@ExtendWith(MockitoExtension.class)
class ConfiguracionIndicesCatalogoTest {

    @Mock
    private MongoTemplate mongoTemplate;

    @InjectMocks
    private ConfiguracionIndicesCatalogo configuracion;

    @Test
    @DisplayName("Asegura los índices de productos y valoraciones al arrancar")
    void run_creaIndicesDeCatalogoYValoraciones() {
        IndexOperations opsProductos = mock(IndexOperations.class);
        IndexOperations opsValoraciones = mock(IndexOperations.class);
        IndexOperations opsVendedores = mock(IndexOperations.class);
        when(mongoTemplate.indexOps(Producto.class)).thenReturn(opsProductos);
        when(mongoTemplate.indexOps(Valoracion.class)).thenReturn(opsValoraciones);
        when(mongoTemplate.indexOps(Vendedor.class)).thenReturn(opsVendedores);

        configuracion.run(new DefaultApplicationArguments());

        verify(opsProductos, times(3)).createIndex(any());
        verify(opsValoraciones, times(1)).createIndex(any());
        verify(opsVendedores, times(1)).createIndex(any());
    }

    @Test
    @DisplayName("Si MongoDB no responde al arrancar captura DataAccessException sin bloquear el inicio")
    void run_errorMongo_noFallaArranque() {
        when(mongoTemplate.indexOps(Producto.class))
                .thenThrow(new DataAccessResourceFailureException("Mongo no disponible"));

        assertThatCode(() -> configuracion.run(new DefaultApplicationArguments()))
                .doesNotThrowAnyException();
    }
}
