package esibuy.identidad.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import esibuy.exception.RecursoNoEncontradoException;
import esibuy.identidad.dto.MetodoPagoPeticion;
import esibuy.identidad.dto.MetodoPagoRespuesta;
import esibuy.identidad.dto.TipoMetodoPagoRespuesta;
import esibuy.identidad.model.CategoriaMetodoPago;
import esibuy.identidad.model.MetodoPago;
import esibuy.identidad.model.TipoMetodoPago;
import esibuy.identidad.repository.MetodoPagoRepository;
import esibuy.identidad.repository.TipoMetodoPagoRepository;
import esibuy.security.cifrado.CifradoDatos;

/**
 * HU-10, HU-11, HU-13 y HU-14: pruebas unitarias del servicio de métodos de pago.
 *
 * Como en DireccionServiceTest, los repositorios son "mocks" de Mockito: no se usa MongoDB.
 * El cifrado es el de verdad (CifradoDatos) con una clave de prueba.
 * Cada prueba sigue tres pasos: preparación, acción y comprobación.
 *
 * Condiciones de la HU-11 y pruebas que las comprueban:
 *  1. "Elegir un tipo entre los disponibles en la plataforma" → 'HU-11: lista los tipos activos…' y
 *     'HU-11: un tipo que no existe o ya no se ofrece…'
 *  2. "Introducir y guardar los datos del método de pago" (con su formato comprobado) → las 'HU-11: guarda…',
 *     'HU-11: si falta un dato…' y 'HU-11: una tarjeta de otra marca o caducada…'
 *  3. "Guardar varios métodos, incluso varios del mismo tipo" → 'HU-11: el mismo cliente puede guardar dos Visa'
 *  4. "Confirmar que se ha añadido" → el servicio devuelve el método guardado (el aviso lo da la página)
 * Además: el CVC no se guarda y el titular y el IBAN de las cuentas se guardan cifrados.
 *
 * HU-13 (modificar) y HU-14 (eliminar): las pruebas 'HU-13: …' y 'HU-14: …' del final. Los datos que nunca se
 * enseñan (número, teléfono, correo, IBAN) se pueden dejar vacíos para mantenerlos; lo demás se comprueba igual que
 * al añadir; el tipo no cambia; y nadie toca los métodos de otro cliente (404).
 */
@ExtendWith(MockitoExtension.class)
class MetodoPagoServiceTest {

    private static final String ID_CLIENTE = "6650f1a2b3c4d5e6f7a8b9c0";
    /** HU-13 y HU-14: id del método guardado que se modifica o se elimina. */
    private static final String ID_METODO = "m1";
    /** IBAN de la cuenta bancaria de las pruebas (en claro). */
    private static final String IBAN_LAURA = "ES91 2100 0418 4502 0005 1332";
    /** Caducidad lejana, para que las pruebas no fallen con el paso de los años. */
    private static final String CADUCIDAD_FUTURA = "12/39";
    private static final TipoMetodoPago VISA = new TipoMetodoPago("VISA", "Visa", CategoriaMetodoPago.TARJETA,
            "/imagenes/metodos-pago/visa.svg", 1);
    private static final TipoMetodoPago MASTERCARD = new TipoMetodoPago("MASTERCARD", "Mastercard",
            CategoriaMetodoPago.TARJETA, "/imagenes/metodos-pago/mastercard.svg", 2);
    private static final TipoMetodoPago BIZUM = new TipoMetodoPago("BIZUM", "Bizum", CategoriaMetodoPago.BIZUM,
            "/imagenes/metodos-pago/bizum.svg", 4);
    private static final TipoMetodoPago PAYPAL = new TipoMetodoPago("PAYPAL", "PayPal",
            CategoriaMetodoPago.CARTERA_DIGITAL, "/imagenes/metodos-pago/paypal.png", 4);
    private static final TipoMetodoPago CUENTA = new TipoMetodoPago("CUENTA_BANCARIA", "Cuenta bancaria",
            CategoriaMetodoPago.CUENTA_BANCARIA, "/imagenes/metodos-pago/cuenta-bancaria.svg", 6);
    /** Cifrado real con una clave de prueba (32 bytes en Base64). */
    private static final CifradoDatos CIFRADO = new CifradoDatos("AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8=");

    @Mock
    private MetodoPagoRepository metodoPagoRepository;

    @Mock
    private TipoMetodoPagoRepository tipoMetodoPagoRepository;

    private MetodoPagoService metodoPagoService;

    /** Crea el servicio con los repositorios falsos y el cifrado de verdad. */
    @BeforeEach
    void crearServicio() {
        metodoPagoService = new MetodoPagoService(metodoPagoRepository, tipoMetodoPagoRepository, CIFRADO);
    }

    @Test
    @DisplayName("Devuelve los métodos del cliente en orden, con el logo de su tipo y los datos ocultos")
    void listarMetodosPagoDelCliente_conMetodos_losDevuelveConSuTipo() {
        // Preparación: la plataforma ofrece Visa y Bizum, y el cliente tiene uno de cada
        when(tipoMetodoPagoRepository.findAll()).thenReturn(List.of(VISA, BIZUM));
        when(metodoPagoRepository.findByUsuarioIdOrderByFechaCreacionDesc(ID_CLIENTE)).thenReturn(List.of(
                MetodoPago.tarjeta(ID_CLIENTE, VISA, "Laura García López", "4242 4242 4242 4242", "12/28"),
                MetodoPago.bizum(ID_CLIENTE, BIZUM, "+34 612 345 678")));

        // Acción
        List<MetodoPagoRespuesta> metodos = metodoPagoService.listarMetodosPagoDelCliente(ID_CLIENTE);

        // Comprobación: llegan los dos, en el mismo orden, con su logo y sin datos completos
        assertThat(metodos).extracting(MetodoPagoRespuesta::tipo).containsExactly("Visa", "Bizum");
        assertThat(metodos).extracting(MetodoPagoRespuesta::logo)
                .containsExactly("/imagenes/metodos-pago/visa.svg", "/imagenes/metodos-pago/bizum.svg");
        assertThat(metodos).extracting(MetodoPagoRespuesta::detalle).containsExactly("•••• 4242", "••• ••• 678");
    }

    @Test
    @DisplayName("Un cliente sin métodos de pago recibe una lista vacía")
    void listarMetodosPagoDelCliente_sinMetodos_devuelveListaVacia() {
        when(tipoMetodoPagoRepository.findAll()).thenReturn(List.of(VISA, BIZUM));
        when(metodoPagoRepository.findByUsuarioIdOrderByFechaCreacionDesc(ID_CLIENTE)).thenReturn(List.of());

        // Lista vacía (no null), para que la página muestre "Todavía no tienes métodos de pago"
        assertThat(metodoPagoService.listarMetodosPagoDelCliente(ID_CLIENTE)).isEmpty();
    }

    @Test
    @DisplayName("Solo se consultan los métodos del cliente indicado")
    void listarMetodosPagoDelCliente_buscaPorElIdDelCliente() {
        when(tipoMetodoPagoRepository.findAll()).thenReturn(List.of());
        when(metodoPagoRepository.findByUsuarioIdOrderByFechaCreacionDesc(ID_CLIENTE)).thenReturn(List.of());

        metodoPagoService.listarMetodosPagoDelCliente(ID_CLIENTE);

        verify(metodoPagoRepository).findByUsuarioIdOrderByFechaCreacionDesc(ID_CLIENTE);
    }

    @Test
    @DisplayName("Un método cuyo tipo ya no está en la plataforma se sigue mostrando, sin logo")
    void listarMetodosPagoDelCliente_tipoDesaparecido_seSigueMostrando() {
        // Preparación: el cliente tiene una Visa, pero la plataforma ya no ofrece Visa
        when(tipoMetodoPagoRepository.findAll()).thenReturn(List.of(BIZUM));
        when(metodoPagoRepository.findByUsuarioIdOrderByFechaCreacionDesc(ID_CLIENTE)).thenReturn(List.of(
                MetodoPago.tarjeta(ID_CLIENTE, VISA, "Laura", "4242 4242 4242 4242", "12/28")));

        List<MetodoPagoRespuesta> metodos = metodoPagoService.listarMetodosPagoDelCliente(ID_CLIENTE);

        assertThat(metodos).hasSize(1);
        assertThat(metodos.get(0).tipo()).isEqualTo("Visa");
        assertThat(metodos.get(0).logo()).isNull();
    }

    // ---- HU-11: añadir método de pago ----

    /**
     * Simula que el tipo con ese código se ofrece en la plataforma.
     *
     * @param tipo tipo que devolverá el repositorio al buscarlo por su código
     */
    private void tipoDisponible(TipoMetodoPago tipo) {
        when(tipoMetodoPagoRepository.findByCodigoAndActivoTrue(tipo.getCodigo())).thenReturn(Optional.of(tipo));
    }

    /** Simula que MongoDB guarda el método y lo devuelve tal cual (como hace save). */
    private void guardarDevuelveLoMismo() {
        when(metodoPagoRepository.save(any(MetodoPago.class))).thenAnswer(invocacion -> invocacion.getArgument(0));
    }

    /**
     * @return el método que el servicio ha pedido guardar a MongoDB
     */
    private MetodoPago metodoGuardado() {
        ArgumentCaptor<MetodoPago> captor = ArgumentCaptor.forClass(MetodoPago.class);
        verify(metodoPagoRepository).save(captor.capture());
        return captor.getValue();
    }

    /**
     * Una tarjeta con todos sus datos bien escritos.
     *
     * @param codigoTipo "VISA" o "MASTERCARD"
     * @param numero     número de la tarjeta
     * @param caducidad  caducidad MM/AA
     * @return la petición
     */
    private static MetodoPagoPeticion tarjeta(String codigoTipo, String numero, String caducidad) {
        return new MetodoPagoPeticion(codigoTipo, "Laura García López", numero, caducidad, "123", null, null, null);
    }

    @Test
    @DisplayName("HU-11: lista los tipos activos de la plataforma, en su orden, para el desplegable")
    void listarTiposDisponibles_devuelveLosActivosEnOrden() {
        when(tipoMetodoPagoRepository.findByActivoTrueOrderByOrdenAsc()).thenReturn(List.of(VISA, BIZUM, PAYPAL));

        List<TipoMetodoPagoRespuesta> tipos = metodoPagoService.listarTiposDisponibles();

        assertThat(tipos).extracting(TipoMetodoPagoRespuesta::codigo).containsExactly("VISA", "BIZUM", "PAYPAL");
        assertThat(tipos.get(2).nombre()).isEqualTo("PayPal");
        assertThat(tipos.get(2).categoria()).isEqualTo("CARTERA_DIGITAL");
        assertThat(tipos.get(2).logo()).isEqualTo("/imagenes/metodos-pago/paypal.png");
    }

    @Test
    @DisplayName("HU-11: guarda una tarjeta a nombre del cliente, de su número solo las 4 últimas cifras")
    void crearMetodoPago_tarjeta_guardaSoloLasUltimasCifras() {
        tipoDisponible(VISA);
        guardarDevuelveLoMismo();

        MetodoPagoRespuesta respuesta = metodoPagoService.crearMetodoPago(ID_CLIENTE, new MetodoPagoPeticion(
                "VISA", "Laura   García López", "4111 1111 1111 1881", CADUCIDAD_FUTURA, "123", null, null, null));

        MetodoPago guardado = metodoGuardado();
        assertThat(guardado.getUsuarioId()).isEqualTo(ID_CLIENTE);
        assertThat(guardado.getCodigoTipo()).isEqualTo("VISA");
        assertThat(guardado.getTipo()).isEqualTo("Visa");
        // Sin espacios repetidos, como en las direcciones
        assertThat(guardado.getTitular()).isEqualTo("Laura García López");
        assertThat(guardado.getCaducidad()).isEqualTo(CADUCIDAD_FUTURA);
        assertThat(guardado.getUltimosDigitos()).isEqualTo("1881");
        assertThat(guardado.getFechaCreacion()).isNotNull();
        // Lo que vuelve al navegador ya viene oculto, igual que en la lista
        assertThat(respuesta.detalle()).isEqualTo("•••• 1881");
        assertThat(respuesta.logo()).isEqualTo("/imagenes/metodos-pago/visa.svg");
    }

    @Test
    @DisplayName("HU-11: el CVC se comprueba, pero no se guarda: MetodoPago ni siquiera tiene dónde guardarlo")
    void crearMetodoPago_tarjeta_noGuardaElCvc() {
        tipoDisponible(VISA);
        guardarDevuelveLoMismo();

        metodoPagoService.crearMetodoPago(ID_CLIENTE, tarjeta("VISA", "4242 4242 4242 4242", CADUCIDAD_FUTURA));

        metodoGuardado();
        // Ningún atributo de MetodoPago se llama "cvc" (ni lo contiene): no hay dónde guardarlo
        boolean tieneCampoCvc = Arrays.stream(MetodoPago.class.getDeclaredFields()).map(Field::getName)
                .anyMatch(nombre -> nombre.toLowerCase(Locale.ROOT).contains("cvc"));
        assertThat(tieneCampoCvc).isFalse();
    }

    @Test
    @DisplayName("HU-11: una Mastercard puede empezar por 5 o por 2")
    void crearMetodoPago_mastercard_empiezaPor5OPor2() {
        tipoDisponible(MASTERCARD);
        guardarDevuelveLoMismo();

        metodoPagoService.crearMetodoPago(ID_CLIENTE, tarjeta("MASTERCARD", "5555 5555 5555 4444", CADUCIDAD_FUTURA));
        metodoPagoService.crearMetodoPago(ID_CLIENTE, tarjeta("MASTERCARD", "2221 0000 0000 0009", CADUCIDAD_FUTURA));

        verify(metodoPagoRepository, times(2)).save(any(MetodoPago.class));
    }

    @Test
    @DisplayName("HU-11: guarda una cuenta de Bizum con su teléfono, siempre escrito igual (612 345 678)")
    void crearMetodoPago_bizum_guardaElTelefono() {
        tipoDisponible(BIZUM);
        guardarDevuelveLoMismo();

        MetodoPagoRespuesta respuesta = metodoPagoService.crearMetodoPago(ID_CLIENTE,
                new MetodoPagoPeticion("BIZUM", null, null, null, null, "612345678", null, null));

        MetodoPago guardado = metodoGuardado();
        assertThat(guardado.getTelefono()).isEqualTo("612 345 678");
        assertThat(guardado.getUltimosDigitos()).isEqualTo("678");
        assertThat(respuesta.detalle()).isEqualTo("••• ••• 678");
    }

    @Test
    @DisplayName("HU-11: guarda una cartera digital (PayPal) con su correo")
    void crearMetodoPago_carteraDigital_guardaElCorreo() {
        tipoDisponible(PAYPAL);
        guardarDevuelveLoMismo();

        MetodoPagoRespuesta respuesta = metodoPagoService.crearMetodoPago(ID_CLIENTE,
                new MetodoPagoPeticion("PAYPAL", null, null, null, null, null, "laura.paypal@example.com", null));

        assertThat(metodoGuardado().getCorreo()).isEqualTo("laura.paypal@example.com");
        assertThat(respuesta.tipo()).isEqualTo("PayPal");
        assertThat(respuesta.detalle()).isEqualTo("l•••@example.com");
    }

    @Test
    @DisplayName("HU-11: guarda una cuenta bancaria con el titular y el IBAN CIFRADOS; al navegador vuelve oculta")
    void crearMetodoPago_cuentaBancaria_guardaTitularEIbanCifrados() {
        tipoDisponible(CUENTA);
        guardarDevuelveLoMismo();

        MetodoPagoRespuesta respuesta = metodoPagoService.crearMetodoPago(ID_CLIENTE, new MetodoPagoPeticion(
                "CUENTA_BANCARIA", "Laura García López", null, null, null, null, null, "ES7620770024003102575766"));

        MetodoPago guardado = metodoGuardado();
        // En MongoDB no se pueden leer…
        assertThat(guardado.getIban()).startsWith("cif:v1:").doesNotContain("2077").doesNotContain("5766");
        assertThat(guardado.getTitular()).startsWith("cif:v1:").doesNotContain("Laura");
        // …pero con la clave se recuperan (el IBAN, ya agrupado de 4 en 4)
        assertThat(CIFRADO.descifrar(guardado.getIban())).isEqualTo("ES76 2077 0024 0031 0257 5766");
        assertThat(CIFRADO.descifrar(guardado.getTitular())).isEqualTo("Laura García López");
        // Las últimas cifras sí van en claro: las usa la pantalla de compra
        assertThat(guardado.getUltimosDigitos()).isEqualTo("5766");
        assertThat(respuesta.detalle()).isEqualTo("ES•• •••• 5766");
        assertThat(respuesta.titular()).isEqualTo("Laura García López");
    }

    @Test
    @DisplayName("HU-10 + cifrado: en la lista, la cuenta bancaria cifrada se ve con su titular y el IBAN oculto")
    void listarMetodosPagoDelCliente_cuentaCifrada_seDescifraParaOcultarla() {
        when(tipoMetodoPagoRepository.findAll()).thenReturn(List.of(CUENTA));
        when(metodoPagoRepository.findByUsuarioIdOrderByFechaCreacionDesc(ID_CLIENTE)).thenReturn(List.of(
                MetodoPago.cuentaBancaria(ID_CLIENTE, CUENTA, "Laura García López", "ES91 2100 0418 4502 0005 1332",
                        CIFRADO::cifrar)));

        MetodoPagoRespuesta cuenta = metodoPagoService.listarMetodosPagoDelCliente(ID_CLIENTE).get(0);

        assertThat(cuenta.titular()).isEqualTo("Laura García López");
        assertThat(cuenta.detalle()).isEqualTo("ES•• •••• 1332");
    }

    @Test
    @DisplayName("HU-11: los datos de otra familia se ignoran (un Bizum no guarda titular, número ni IBAN)")
    void crearMetodoPago_datosDeOtraFamilia_noSeGuardan() {
        tipoDisponible(BIZUM);
        guardarDevuelveLoMismo();

        metodoPagoService.crearMetodoPago(ID_CLIENTE, new MetodoPagoPeticion("BIZUM", "Laura", "4242 4242 4242 4242",
                "12/28", "123", "612 345 678", "laura@example.com", "ES91 2100 0418 4502 0005 1332"));

        MetodoPago guardado = metodoGuardado();
        assertThat(guardado.getTelefono()).isEqualTo("612 345 678");
        assertThat(guardado.getTitular()).isNull();
        assertThat(guardado.getCaducidad()).isNull();
        assertThat(guardado.getCorreo()).isNull();
        assertThat(guardado.getIban()).isNull();
    }

    @Test
    @DisplayName("HU-11: el mismo cliente puede guardar dos Visa (varios métodos del mismo tipo)")
    void crearMetodoPago_dosDelMismoTipo_seGuardanLosDos() {
        tipoDisponible(VISA);
        guardarDevuelveLoMismo();

        metodoPagoService.crearMetodoPago(ID_CLIENTE, tarjeta("VISA", "4242 4242 4242 4242", CADUCIDAD_FUTURA));
        metodoPagoService.crearMetodoPago(ID_CLIENTE, tarjeta("VISA", "4000 0566 5566 5556", CADUCIDAD_FUTURA));

        verify(metodoPagoRepository, times(2)).save(any(MetodoPago.class));
    }

    @Test
    @DisplayName("HU-11: un tipo que no existe o ya no se ofrece responde 400 y no se guarda nada")
    void crearMetodoPago_tipoNoDisponible_400() {
        when(tipoMetodoPagoRepository.findByCodigoAndActivoTrue("AMERICAN_EXPRESS")).thenReturn(Optional.empty());
        MetodoPagoPeticion peticion = tarjeta("AMERICAN_EXPRESS", "3782 8224 6310 0050", CADUCIDAD_FUTURA);

        assertThatThrownBy(() -> metodoPagoService.crearMetodoPago(ID_CLIENTE, peticion))
                .isInstanceOfSatisfying(ResponseStatusException.class, error -> {
                    assertThat(error.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(error.getReason()).isEqualTo("Elige un método de pago de la lista");
                });
        verify(metodoPagoRepository, never()).save(any(MetodoPago.class));
    }

    @ParameterizedTest(name = "{0} sin {1}: «{2}»")
    @DisplayName("HU-11: si falta un dato de la familia elegida (vacío o solo espacios) responde 400 y no se guarda")
    @CsvSource(delimiter = '|', value = {
        "VISA            | titular  | Escribe el titular",
        "VISA            | cvc      | Escribe el CVC",
        "BIZUM           | telefono | Escribe el teléfono",
        "PAYPAL          | correo   | Escribe el correo",
        "CUENTA_BANCARIA | iban     | Escribe el IBAN",
    })
    void crearMetodoPago_faltaUnDato_400(String codigoTipo, String datoVacio, String mensaje) {
        tipoDisponible(Stream.of(VISA, BIZUM, PAYPAL, CUENTA)
                .filter(tipo -> tipo.getCodigo().equals(codigoTipo)).findFirst().orElseThrow());
        // Todos los datos bien escritos salvo el que falta, que va con solo espacios
        MetodoPagoPeticion peticion = new MetodoPagoPeticion(codigoTipo,
                vacioSi(datoVacio, "titular", "Laura García López"), "4242 4242 4242 4242", CADUCIDAD_FUTURA,
                vacioSi(datoVacio, "cvc", "123"), vacioSi(datoVacio, "telefono", "612 345 678"),
                vacioSi(datoVacio, "correo", "laura@example.com"),
                vacioSi(datoVacio, "iban", "ES91 2100 0418 4502 0005 1332"));

        assertThatThrownBy(() -> metodoPagoService.crearMetodoPago(ID_CLIENTE, peticion))
                .isInstanceOfSatisfying(ResponseStatusException.class, error -> {
                    assertThat(error.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(error.getReason()).isEqualTo(mensaje);
                });
        verify(metodoPagoRepository, never()).save(any(MetodoPago.class));
    }

    @ParameterizedTest(name = "{0} {1} que caduca {2}: «{3}»")
    @DisplayName("HU-11: una tarjeta de otra marca o caducada responde 400 y no se guarda")
    @CsvSource(delimiter = '|', value = {
        "VISA       | 5555 5555 5555 4444 | 12/39 | Una tarjeta Visa empieza por 4",
        "MASTERCARD | 4242 4242 4242 4242 | 12/39 | Una tarjeta Mastercard empieza por 5 o 2",
        "VISA       | 4242 4242 4242 4242 | 01/20 | La tarjeta está caducada",
    })
    void crearMetodoPago_tarjetaDeOtraMarcaOCaducada_400(String codigoTipo, String numero, String caducidad,
            String mensaje) {
        tipoDisponible("VISA".equals(codigoTipo) ? VISA : MASTERCARD);
        MetodoPagoPeticion peticion = tarjeta(codigoTipo, numero, caducidad);

        assertThatThrownBy(() -> metodoPagoService.crearMetodoPago(ID_CLIENTE, peticion))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        error -> assertThat(error.getReason()).isEqualTo(mensaje));
        verify(metodoPagoRepository, never()).save(any(MetodoPago.class));
    }

    /**
     * Devuelve el valor del dato, o solo espacios si es el que tiene que faltar en la prueba.
     *
     * @param datoVacio nombre del dato que tiene que faltar
     * @param dato      nombre de este dato
     * @param valor     su valor bien escrito
     * @return el valor, o "   " si este es el dato que falta
     */
    private static String vacioSi(String datoVacio, String dato, String valor) {
        return datoVacio.equals(dato) ? "   " : valor;
    }

    // ---- HU-13: modificar método de pago y HU-14: eliminar método de pago ----

    /**
     * Simula que el cliente tiene guardado ese método con el id ID_METODO.
     *
     * @param metodo método que devolverá el repositorio al buscarlo entre los del cliente
     * @return el mismo método, para comprobarlo después
     */
    private MetodoPago guardadoDelCliente(MetodoPago metodo) {
        when(metodoPagoRepository.findByIdAndUsuarioId(ID_METODO, ID_CLIENTE)).thenReturn(Optional.of(metodo));
        return metodo;
    }

    /** @return una Visa guardada de Laura terminada en 4242 */
    private static MetodoPago visaDeLaura() {
        return MetodoPago.tarjeta(ID_CLIENTE, VISA, "Laura García López", "4242 4242 4242 4242", "12/30");
    }

    @Test
    @DisplayName("HU-13: una tarjeta cambia titular y caducidad y, sin número nuevo, conserva sus últimas cifras")
    void modificarMetodoPago_tarjetaSinNumeroNuevo_conservaSusCifras() {
        MetodoPago visa = guardadoDelCliente(visaDeLaura());
        tipoDisponible(VISA);
        guardarDevuelveLoMismo();

        MetodoPagoRespuesta respuesta = metodoPagoService.modificarMetodoPago(ID_CLIENTE, ID_METODO,
                new MetodoPagoPeticion("VISA", "Laura  García", "", CADUCIDAD_FUTURA, "", null, null, null));

        // Se guarda la MISMA tarjeta (no una nueva), con su tipo, su dueño y sus cifras de siempre
        assertThat(metodoGuardado()).isSameAs(visa);
        assertThat(visa.getTitular()).isEqualTo("Laura García");
        assertThat(visa.getCaducidad()).isEqualTo(CADUCIDAD_FUTURA);
        assertThat(visa.getUltimosDigitos()).isEqualTo("4242");
        assertThat(visa.getCodigoTipo()).isEqualTo("VISA");
        assertThat(visa.getUsuarioId()).isEqualTo(ID_CLIENTE);
        assertThat(respuesta.detalle()).isEqualTo("•••• 4242");
    }

    @Test
    @DisplayName("HU-13: con un número nuevo se guardan sus 4 últimas cifras (y el CVC se comprueba pero no se guarda)")
    void modificarMetodoPago_tarjetaConNumeroNuevo_guardaSusUltimasCifras() {
        MetodoPago visa = guardadoDelCliente(visaDeLaura());
        tipoDisponible(VISA);
        guardarDevuelveLoMismo();

        MetodoPagoRespuesta respuesta = metodoPagoService.modificarMetodoPago(ID_CLIENTE, ID_METODO,
                tarjeta("VISA", "4000 0566 5566 5556", CADUCIDAD_FUTURA));

        assertThat(metodoGuardado().getUltimosDigitos()).isEqualTo("5556");
        assertThat(visa.getTitular()).isEqualTo("Laura García López");
        assertThat(respuesta.detalle()).isEqualTo("•••• 5556");
    }

    @Test
    @DisplayName("HU-13: si se cambia el número hay que escribir el CVC y tiene que ser de su marca")
    void modificarMetodoPago_numeroNuevoSinCvcODeOtraMarca_400() {
        guardadoDelCliente(visaDeLaura());
        tipoDisponible(VISA);
        MetodoPagoPeticion sinCvc = new MetodoPagoPeticion("VISA", "Laura García López", "4000 0566 5566 5556",
                CADUCIDAD_FUTURA, "", null, null, null);
        MetodoPagoPeticion deOtraMarca = tarjeta("VISA", "5555 5555 5555 4444", CADUCIDAD_FUTURA);

        assertThatThrownBy(() -> metodoPagoService.modificarMetodoPago(ID_CLIENTE, ID_METODO, sinCvc))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        error -> assertThat(error.getReason()).isEqualTo("Escribe el CVC"));
        assertThatThrownBy(() -> metodoPagoService.modificarMetodoPago(ID_CLIENTE, ID_METODO, deOtraMarca))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        error -> assertThat(error.getReason()).isEqualTo("Una tarjeta Visa empieza por 4"));
        verify(metodoPagoRepository, never()).save(any(MetodoPago.class));
    }

    @Test
    @DisplayName("HU-13: una caducidad pasada no se acepta al modificar")
    void modificarMetodoPago_tarjetaCaducada_400() {
        guardadoDelCliente(visaDeLaura());
        tipoDisponible(VISA);
        MetodoPagoPeticion caducada = new MetodoPagoPeticion("VISA", "Laura García López", "", "01/20", "",
                null, null, null);

        assertThatThrownBy(() -> metodoPagoService.modificarMetodoPago(ID_CLIENTE, ID_METODO, caducada))
                .isInstanceOfSatisfying(ResponseStatusException.class, error -> {
                    assertThat(error.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(error.getReason()).isEqualTo("La tarjeta está caducada");
                });
        verify(metodoPagoRepository, never()).save(any(MetodoPago.class));
    }

    @Test
    @DisplayName("HU-13: Bizum cambia de teléfono (agrupado de 3 en 3) y, si se deja vacío, conserva el que tenía")
    void modificarMetodoPago_bizum_cambiaOConservaElTelefono() {
        MetodoPago bizum = guardadoDelCliente(MetodoPago.bizum(ID_CLIENTE, BIZUM, "612 345 678"));
        tipoDisponible(BIZUM);
        guardarDevuelveLoMismo();

        // Vacío: se mantiene
        metodoPagoService.modificarMetodoPago(ID_CLIENTE, ID_METODO,
                new MetodoPagoPeticion("BIZUM", null, null, null, null, "", null, null));
        assertThat(bizum.getTelefono()).isEqualTo("612 345 678");
        assertThat(bizum.getUltimosDigitos()).isEqualTo("678");

        // Nuevo: se guarda agrupado y cambian sus últimas cifras
        metodoPagoService.modificarMetodoPago(ID_CLIENTE, ID_METODO,
                new MetodoPagoPeticion("BIZUM", null, null, null, null, "699111222", null, null));
        assertThat(bizum.getTelefono()).isEqualTo("699 111 222");
        assertThat(bizum.getUltimosDigitos()).isEqualTo("222");
        verify(metodoPagoRepository, times(2)).save(bizum);
    }

    @Test
    @DisplayName("HU-13: una cartera digital (PayPal) cambia de correo")
    void modificarMetodoPago_carteraDigital_cambiaElCorreo() {
        MetodoPago paypal = guardadoDelCliente(MetodoPago.carteraDigital(ID_CLIENTE, PAYPAL, "laura@example.com"));
        tipoDisponible(PAYPAL);
        guardarDevuelveLoMismo();

        MetodoPagoRespuesta respuesta = metodoPagoService.modificarMetodoPago(ID_CLIENTE, ID_METODO,
                new MetodoPagoPeticion("PAYPAL", null, null, null, null, null, "nueva@example.org", null));

        assertThat(paypal.getCorreo()).isEqualTo("nueva@example.org");
        assertThat(respuesta.detalle()).isEqualTo("n•••@example.org");
    }

    @Test
    @DisplayName("HU-13: la cuenta bancaria guarda cifrado el titular nuevo y, sin IBAN nuevo, conserva el suyo")
    void modificarMetodoPago_cuentaSinIbanNuevo_conservaElSuyo() {
        MetodoPago cuenta = guardadoDelCliente(
                MetodoPago.cuentaBancaria(ID_CLIENTE, CUENTA, "Laura García López", IBAN_LAURA, CIFRADO::cifrar));
        String ibanCifrado = cuenta.getIban();
        tipoDisponible(CUENTA);
        guardarDevuelveLoMismo();

        metodoPagoService.modificarMetodoPago(ID_CLIENTE, ID_METODO,
                new MetodoPagoPeticion("CUENTA_BANCARIA", "Laura García", null, null, null, null, null, ""));

        assertThat(cuenta.getTitular()).startsWith("cif:v1:");
        assertThat(CIFRADO.descifrar(cuenta.getTitular())).isEqualTo("Laura García");
        assertThat(cuenta.getIban()).isEqualTo(ibanCifrado);
        assertThat(cuenta.getUltimosDigitos()).isEqualTo("1332");
    }

    @Test
    @DisplayName("HU-13: con un IBAN nuevo se guarda cifrado y cambian sus últimas cifras")
    void modificarMetodoPago_cuentaConIbanNuevo_loGuardaCifrado() {
        MetodoPago cuenta = guardadoDelCliente(
                MetodoPago.cuentaBancaria(ID_CLIENTE, CUENTA, "Laura García López", IBAN_LAURA, CIFRADO::cifrar));
        tipoDisponible(CUENTA);
        guardarDevuelveLoMismo();

        MetodoPagoRespuesta respuesta = metodoPagoService.modificarMetodoPago(ID_CLIENTE, ID_METODO,
                new MetodoPagoPeticion("CUENTA_BANCARIA", "Laura García López", null, null, null, null, null,
                        "ES7620770024003102575766"));

        assertThat(cuenta.getIban()).startsWith("cif:v1:").doesNotContain("5766");
        assertThat(CIFRADO.descifrar(cuenta.getIban())).isEqualTo("ES76 2077 0024 0031 0257 5766");
        assertThat(cuenta.getUltimosDigitos()).isEqualTo("5766");
        assertThat(respuesta.detalle()).isEqualTo("ES•• •••• 5766");
    }

    @Test
    @DisplayName("HU-13: el tipo de un método no se puede cambiar (400) y no se guarda nada")
    void modificarMetodoPago_otroTipo_400() {
        guardadoDelCliente(visaDeLaura());
        MetodoPagoPeticion comoBizum = new MetodoPagoPeticion("BIZUM", null, null, null, null, "612 345 678",
                null, null);

        assertThatThrownBy(() -> metodoPagoService.modificarMetodoPago(ID_CLIENTE, ID_METODO, comoBizum))
                .isInstanceOfSatisfying(ResponseStatusException.class, error -> {
                    assertThat(error.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(error.getReason()).isEqualTo(MetodoPagoService.MENSAJE_TIPO_NO_CAMBIA);
                });
        verify(metodoPagoRepository, never()).save(any(MetodoPago.class));
    }

    @Test
    @DisplayName("HU-13: un método cuyo tipo ya no se ofrece no se puede modificar (400)")
    void modificarMetodoPago_tipoRetirado_400() {
        guardadoDelCliente(visaDeLaura());
        when(tipoMetodoPagoRepository.findByCodigoAndActivoTrue("VISA")).thenReturn(Optional.empty());
        MetodoPagoPeticion peticion = tarjeta("VISA", "", CADUCIDAD_FUTURA);

        assertThatThrownBy(() -> metodoPagoService.modificarMetodoPago(ID_CLIENTE, ID_METODO, peticion))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        error -> assertThat(error.getReason()).isEqualTo(MetodoPagoService.MENSAJE_TIPO_RETIRADO));
        verify(metodoPagoRepository, never()).save(any(MetodoPago.class));
    }

    @Test
    @DisplayName("HU-13/14: un método que no existe o es de otro cliente responde 404 y no se toca")
    void modificarYEliminar_metodoDeOtroCliente_404() {
        when(metodoPagoRepository.findByIdAndUsuarioId(ID_METODO, ID_CLIENTE)).thenReturn(Optional.empty());
        MetodoPagoPeticion peticion = tarjeta("VISA", "", CADUCIDAD_FUTURA);

        assertThatThrownBy(() -> metodoPagoService.modificarMetodoPago(ID_CLIENTE, ID_METODO, peticion))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessage(MetodoPagoService.MENSAJE_NO_ENCONTRADO);
        assertThatThrownBy(() -> metodoPagoService.eliminarMetodoPago(ID_CLIENTE, ID_METODO))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessage(MetodoPagoService.MENSAJE_NO_ENCONTRADO);
        verify(metodoPagoRepository, never()).save(any(MetodoPago.class));
        verify(metodoPagoRepository, never()).delete(any(MetodoPago.class));
    }

    @Test
    @DisplayName("HU-14: elimina el método de pago del cliente")
    void eliminarMetodoPago_delCliente_loBorra() {
        MetodoPago visa = guardadoDelCliente(visaDeLaura());

        metodoPagoService.eliminarMetodoPago(ID_CLIENTE, ID_METODO);

        verify(metodoPagoRepository).delete(visa);
    }
}
