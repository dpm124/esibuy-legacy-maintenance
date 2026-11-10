package esibuy.identidad.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.IndexOperations;

import esibuy.identidad.model.CategoriaMetodoPago;
import esibuy.identidad.model.TipoMetodoPago;
import esibuy.identidad.repository.TipoMetodoPagoRepository;

/**
 * HU-10 y HU-11: pruebas de la carga de los tipos de método de pago al arrancar el backend.
 *
 * El repositorio y MongoTemplate son "mocks" de Mockito: no se usa MongoDB.
 * Cada prueba sigue tres pasos: preparación, acción y comprobación.
 *
 * Qué se comprueba:
 *  1. Con la colección vacía se crean los 6 tipos, con los mismos datos que el script 008.
 *  2. Si ya hay alguno, solo se crean los que faltan y los que había no se tocan.
 *  3. Si ya están todos, no se escribe nada.
 *  4. Se asegura el índice único del código.
 *  5. Si MongoDB falla, el backend arranca igual.
 *  6. Los 6 logos existen de verdad en la carpeta de imágenes del backend.
 */
@ExtendWith(MockitoExtension.class)
class CargaTiposMetodoPagoTest {

    @Mock
    private TipoMetodoPagoRepository tipoMetodoPagoRepository;

    @Mock
    private MongoTemplate mongoTemplate;

    @Mock
    private IndexOperations indexOperations;

    private CargaTiposMetodoPago carga;

    /**
     * Antes de cada prueba: crea la carga con los mocks.
     */
    @BeforeEach
    void preparar() {
        carga = new CargaTiposMetodoPago(tipoMetodoPagoRepository, mongoTemplate);
    }

    /**
     * Ayudante: hace que MongoTemplate devuelva el mock de índices (solo lo necesitan las pruebas que llaman a run).
     */
    private void conIndices() {
        when(mongoTemplate.indexOps(TipoMetodoPago.class)).thenReturn(indexOperations);
    }

    /**
     * Ayudante: los tipos que se han pasado a saveAll().
     *
     * @return la lista guardada
     */
    @SuppressWarnings("unchecked")
    private List<TipoMetodoPago> tiposGuardados() {
        ArgumentCaptor<Iterable<TipoMetodoPago>> captor = ArgumentCaptor.forClass(Iterable.class);
        verify(tipoMetodoPagoRepository).saveAll(captor.capture());
        List<TipoMetodoPago> guardados = new ArrayList<>();
        captor.getValue().forEach(guardados::add);
        return guardados;
    }

    @Test
    @DisplayName("HU-11: con la colección vacía crea los 6 tipos, en orden, activos y con su logo")
    void conLaColeccionVaciaCreaLosSeisTipos() {
        // Preparación
        conIndices();
        when(tipoMetodoPagoRepository.findAll()).thenReturn(List.of());

        // Acción
        carga.run(null);

        // Comprobación de los tipos disponibles al arrancar.
        List<TipoMetodoPago> guardados = tiposGuardados();
        assertThat(guardados).extracting(TipoMetodoPago::getCodigo)
                .containsExactly("VISA", "MASTERCARD", "BIZUM", "PAYPAL", "GOOGLE_PAY", "CUENTA_BANCARIA");
        assertThat(guardados).extracting(TipoMetodoPago::getNombre)
                .containsExactly("Visa", "Mastercard", "Bizum", "PayPal", "Google Pay", "Cuenta bancaria");
        assertThat(guardados).extracting(TipoMetodoPago::getCategoria)
                .containsExactly(CategoriaMetodoPago.TARJETA, CategoriaMetodoPago.TARJETA, CategoriaMetodoPago.BIZUM,
                        CategoriaMetodoPago.CARTERA_DIGITAL, CategoriaMetodoPago.CARTERA_DIGITAL,
                        CategoriaMetodoPago.CUENTA_BANCARIA);
        assertThat(guardados).extracting(TipoMetodoPago::getLogo)
                .containsExactly("/imagenes/metodos-pago/visa.svg", "/imagenes/metodos-pago/mastercard.svg",
                        "/imagenes/metodos-pago/bizum.png", "/imagenes/metodos-pago/paypal.png",
                        "/imagenes/metodos-pago/google-pay.png", "/imagenes/metodos-pago/cuenta-bancaria.svg");
        assertThat(guardados).extracting(TipoMetodoPago::getOrden).containsExactly(1, 2, 3, 4, 5, 6);
        assertThat(guardados).allSatisfy(tipo -> assertThat(tipo.isActivo()).isTrue());
    }

    @Test
    @DisplayName("HU-11: si ya hay tipos, solo crea los que faltan y no toca ni borra los que había")
    void soloCreaLosQueFaltan() {
        // Preparación: Visa (con otro logo, cambiado a mano en la base de datos) y Bizum ya existen
        TipoMetodoPago visaCambiada = new TipoMetodoPago("VISA", "Visa", CategoriaMetodoPago.TARJETA,
                "/imagenes/metodos-pago/otra-visa.png", 1);
        TipoMetodoPago bizum = new TipoMetodoPago("BIZUM", "Bizum", CategoriaMetodoPago.BIZUM,
                "/imagenes/metodos-pago/bizum.png", 3);
        when(tipoMetodoPagoRepository.findAll()).thenReturn(List.of(visaCambiada, bizum));

        // Acción
        List<String> creados = carga.crearTiposQueFalten();

        // Comprobación
        assertThat(creados).containsExactly("MASTERCARD", "PAYPAL", "GOOGLE_PAY", "CUENTA_BANCARIA");
        assertThat(tiposGuardados()).extracting(TipoMetodoPago::getCodigo).containsExactlyElementsOf(creados);
        assertThat(visaCambiada.getLogo()).isEqualTo("/imagenes/metodos-pago/otra-visa.png");
        verify(tipoMetodoPagoRepository, never()).save(any());
        verify(tipoMetodoPagoRepository, never()).delete(any());
        verify(tipoMetodoPagoRepository, never()).deleteAll();
    }

    @Test
    @DisplayName("HU-11: si ya están los 6 tipos, no escribe nada en la base de datos")
    void siYaEstanTodosNoEscribeNada() {
        // Preparación
        when(tipoMetodoPagoRepository.findAll()).thenReturn(CargaTiposMetodoPago.tiposDeLaPlataforma());

        // Acción
        List<String> creados = carga.crearTiposQueFalten();

        // Comprobación
        assertThat(creados).isEmpty();
        verify(tipoMetodoPagoRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("HU-11: al arrancar se asegura de que el código de cada tipo sea único")
    void aseguraElIndiceUnicoDelCodigo() {
        // Preparación
        conIndices();
        when(tipoMetodoPagoRepository.findAll()).thenReturn(CargaTiposMetodoPago.tiposDeLaPlataforma());

        // Acción
        carga.run(null);

        // Comprobación: el mismo índice que el script 008, { codigo: 1 } único
        ArgumentCaptor<Index> captor = ArgumentCaptor.forClass(Index.class);
        verify(indexOperations).createIndex(captor.capture());
        assertThat(captor.getValue().getIndexKeys()).isEqualTo(new Document("codigo", 1));
        assertThat(captor.getValue().getIndexOptions().getBoolean("unique")).isTrue();
    }

    @Test
    @DisplayName("HU-11: si MongoDB falla al arrancar, no se para el backend")
    void siMongoFallaNoParaElArranque() {
        // Preparación
        conIndices();
        when(tipoMetodoPagoRepository.findAll()).thenThrow(new DataAccessResourceFailureException("Sin conexión"));

        // Acción y comprobación
        assertThatCode(() -> carga.run(null)).doesNotThrowAnyException();
        verify(tipoMetodoPagoRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("HU-10: los 6 logos existen en la carpeta de imágenes del backend")
    void losLogosExisten() {
        // Las pruebas se ejecutan desde la carpeta backend, así que la ruta pública cuelga de src/main/resources/static
        assertThat(CargaTiposMetodoPago.tiposDeLaPlataforma())
                .allSatisfy(tipo -> assertThat(Files.isRegularFile(Path.of("src/main/resources/static" + tipo.getLogo())))
                        .as("Falta el logo %s", tipo.getLogo())
                        .isTrue());
    }
}
