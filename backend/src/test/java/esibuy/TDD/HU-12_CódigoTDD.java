package esibuy.TDD;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import esibuy.identidad.model.Cliente;
import esibuy.identidad.model.EstadoUsuario;
import esibuy.identidad.model.RolUsuario;
import esibuy.identidad.model.Sesion;
import esibuy.identidad.model.TipoCliente;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.ClienteRepository;
import esibuy.identidad.repository.UsuarioRepository;
import esibuy.identidad.service.SesionService;
import esibuy.tienda.dto.ProductoCatalogoDto;
import esibuy.tienda.dto.ProductoCrearDto;
import esibuy.tienda.dto.ProductoRespuestaDto;
import esibuy.tienda.dto.ProductoResumenDto;
import esibuy.tienda.model.Producto;
import esibuy.tienda.repository.CategoriaRepository;
import esibuy.tienda.repository.ProductoRepository;
import esibuy.tienda.service.ImagenProductoService;
import esibuy.tienda.service.ProductoService;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import java.util.stream.Stream;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Inventario de pruebas previstas para HU-12 (alta de productos) y tests RED ejecutables.
 */
@SpringBootTest
@AutoConfigureMockMvc
class HU12CodigoTDDTest {
    private static final String URL_PRODUCTOS = "/api/productos";
    private static final String TOKEN_VENDEDOR = "token-vendedor-hu12";
    private static final String TOKEN_ADMIN = "token-admin-hu12";
    private static final String TOKEN_CLIENTE = "token-cliente-hu12";
    private static final String TOKEN_VENDEDOR_BLOQUEADO = "token-vendedor-bloqueado-hu12";
    private static final String ID_VENDEDOR = "vendedor-hu12";
    private static final String ID_ADMIN = "admin-hu12";
    private static final String ID_CLIENTE = "cliente-hu12";
    private static final String ID_VENDEDOR_BLOQUEADO = "vendedor-bloqueado-hu12";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductoService productoService;

    @MockitoBean
    private SesionService sesionService;

    @MockitoBean
    private UsuarioRepository usuarioRepository;

    private final String categoriaId = new ObjectId().toHexString();

    @BeforeEach
    void prepararSesiones() {
        // Cualquier token que no se prepare aquí, como el de una sesión cerrada, no tiene sesión vigente
        when(sesionService.buscarSesionVigente(any())).thenReturn(Optional.empty());
        sesionVigente(TOKEN_VENDEDOR, ID_VENDEDOR, RolUsuario.VENDEDOR, EstadoUsuario.ACTIVO);
        sesionVigente(TOKEN_ADMIN, ID_ADMIN, RolUsuario.ADMIN, EstadoUsuario.ACTIVO);
        sesionVigente(TOKEN_CLIENTE, ID_CLIENTE, RolUsuario.CLIENTE, EstadoUsuario.ACTIVO);
        sesionVigente(TOKEN_VENDEDOR_BLOQUEADO, ID_VENDEDOR_BLOQUEADO,
                RolUsuario.VENDEDOR, EstadoUsuario.BLOQUEADO);
    }

    /** Hace que el token tenga una sesión vigente de un usuario con ese rol y estado. */
    private void sesionVigente(String token, String usuarioId, RolUsuario rol, EstadoUsuario estado) {
        Sesion sesion = new Sesion(usuarioId, "hash", Instant.now(), Instant.now().plusSeconds(3600));
        when(sesionService.buscarSesionVigente(token)).thenReturn(Optional.of(sesion));
        when(usuarioRepository.findById(usuarioId)).thenReturn(Optional.of(
                new Usuario(usuarioId, "Nombre", "Apellidos", usuarioId + "@esibuy.com",
                        rol, estado, Instant.now())));
    }

     private static String bearer(String token) {
        return "Bearer " + token;
    }

    private String cuerpoValido() {
        return """
                {
                  "nombre": "Auriculares Bluetooth",
                  "descripcion": "Inalámbricos",
                  "precio": 49.99,
                  "stock": 50,
                  "disponible": true,
                  "categorias": ["%s"]
                }
                """.formatted(categoriaId);
    }

    /** Envía JSON y archivo como partes independientes de multipart/form-data. */
    private static MockMultipartHttpServletRequestBuilder peticionCrear(String datos) {
        return multipart(URL_PRODUCTOS)
                .file(new MockMultipartFile(
                        "datos", "datos.json", MediaType.APPLICATION_JSON_VALUE,
                        datos.getBytes(StandardCharsets.UTF_8)))
                .file(ImagenPruebaHU12.archivo());
    }

    @Test
    @DisplayName("Un vendedor que envía un producto válido recibe 201 con el nombre del producto")
    void crearProducto_datosValidos_devuelve201ConElNombre() throws Exception {
        when(productoService.crearProducto(
                any(ProductoCrearDto.class), eq(ID_VENDEDOR), any(MultipartFile.class)))
                .thenReturn(new ProductoRespuestaDto("Auriculares Bluetooth"));

        mockMvc.perform(peticionCrear(cuerpoValido())
                .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_VENDEDOR)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value("Auriculares Bluetooth"));
    }

    @Test
    @DisplayName("El producto se crea a nombre del vendedor de la sesión, aunque el cuerpo traiga otro vendedor")
    void crearProducto_vendedorIdEnElCuerpo_seIgnoraYUsaElDeLaSesion() throws Exception {
        String cuerpo = """
                {
                  "nombre": "Auriculares Bluetooth",
                  "precio": 49.99,
                  "disponible": true,
                  "categorias": ["%s"],
                  "vendedorId": "%s"
                }
                """.formatted(categoriaId, new ObjectId().toHexString());

        mockMvc.perform(peticionCrear(cuerpo)
                .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_VENDEDOR)))
                .andExpect(status().isCreated());

        verify(productoService).crearProducto(
                any(ProductoCrearDto.class), eq(ID_VENDEDOR), any(MultipartFile.class));
    }

    
    @ParameterizedTest(name = "{index}: {0}")
    @MethodSource("productosInvalidos")
    @DisplayName("Rechaza productos con datos inválidos sin llamar al servicio")
    void crearProducto_datosInvalidos_devuelve400(
            String caso, String cuerpo, String mensajeEsperado) throws Exception {

        String datos = cuerpo.formatted(categoriaId);

        mockMvc.perform(peticionCrear(datos)
                .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_VENDEDOR)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value(mensajeEsperado));

        verifyNoInteractions(productoService);
    }

    private static Stream<Arguments> productosInvalidos() {
        return Stream.of(
                Arguments.of(
                        "Nombre vacío",
                        """
                        {"nombre":"   ","precio":10,"disponible":true,"categorias":["%s"]}
                        """,
                        "El nombre es obligatorio"
                ),
                Arguments.of(
                        "Precio negativo",
                        """
                        {"nombre":"Auriculares","precio":-1,"disponible":true,"categorias":["%s"]}
                        """,
                        "El precio no puede ser negativo"
                ),
                Arguments.of(
                        "Precio ausente",
                        """
                        {"nombre":"Auriculares","disponible":true,"categorias":["%s"]}
                        """,
                        "El precio es obligatorio"
                ),
                Arguments.of(
                        "Stock negativo",
                        """
                        {"nombre":"Auriculares","precio":10,"stock":-1,"disponible":true,"categorias":["%s"]}
                        """,
                        "El stock no puede ser negativo"
                ),
                Arguments.of(
                        "Categorías vacías",
                        """
                        {"nombre":"Auriculares","precio":10,"disponible":true,"categorias":[]}
                        """,
                        "Debes seleccionar al menos una categoría"
                )
        );
    }


    @Test
    @DisplayName("Un cuerpo vacío recibe 400 y no llega al servicio")
    void crearProducto_cuerpoVacio_devuelve400() throws Exception {
        mockMvc.perform(peticionCrear("{}")
                .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_VENDEDOR)))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(productoService);
    }

    @Test
    @DisplayName("Sin archivo de imagen se rechaza la creación antes de llegar al servicio")
    void crearProducto_sinImagen_devuelve400() throws Exception {
        mockMvc.perform(multipart(URL_PRODUCTOS)
                .file(new MockMultipartFile(
                        "datos", "datos.json", MediaType.APPLICATION_JSON_VALUE,
                        cuerpoValido().getBytes(StandardCharsets.UTF_8)))
                .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_VENDEDOR)))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(productoService);
    }

    @Test
    @DisplayName("Un cliente no puede crear productos")
    void unClienteNoPuedeCrearProductos() throws Exception {
        mockMvc.perform(peticionCrear(cuerpoValido())
                .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_CLIENTE)))
                .andExpect(status().isForbidden());

        verifyNoInteractions(productoService);
    }

    @Test
    @DisplayName("Un administrador no puede crear productos")
    void unAdministradorNoPuedeCrearProductos() throws Exception {
        mockMvc.perform(peticionCrear(cuerpoValido())
                .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_ADMIN)))
                .andExpect(status().isForbidden());

        verifyNoInteractions(productoService);
    }

    @Test
    @DisplayName("Sin sesión no se pueden crear productos")
    void unUsuarioSinSesionNoPuedeCrearProductos() throws Exception {
        mockMvc.perform(peticionCrear(cuerpoValido()))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(productoService);
    }

    @Test
    @DisplayName("Con el token de una sesión cerrada no se pueden crear productos")
    void unaSesionCerradaNoPuedeCrearProductos() throws Exception {
        mockMvc.perform(peticionCrear(cuerpoValido())
                .header(HttpHeaders.AUTHORIZATION, bearer("token-sesion-cerrada-hu12")))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(productoService);
    }

    @Test
    @DisplayName("Un vendedor bloqueado no puede crear productos")
    void unVendedorBloqueadoNoPuedeCrearProductos() throws Exception {
        mockMvc.perform(peticionCrear(cuerpoValido())
                .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_VENDEDOR_BLOQUEADO)))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(productoService);
    }
}

class HU12ValidacionTDDTest {

    private static final Validator VALIDADOR = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    @DisplayName("Un producto con los datos obligatorios correctos no tiene violaciones")
    void validar_datosValidos_noDevuelveViolaciones() {
        assertThat(VALIDADOR.validate(dto("Auriculares Bluetooth", 49.99, 10, true))).isEmpty();
    }

    @Test
    @DisplayName("Un nombre en blanco se rechaza con un mensaje en el campo nombre")
    void validar_nombreEnBlanco_devuelveViolacionEnNombre() {
        assertUnaViolacion(dto("   ", 49.99, 10, true), "nombre", "El nombre es obligatorio");
    }

    @Test
    @DisplayName("Un nombre de más de 200 caracteres se rechaza")
    void validar_nombreDemasiadoLargo_devuelveViolacionEnNombre() {
        assertUnaViolacion(dto("a".repeat(201), 49.99, 10, true), "nombre",
                "El nombre no puede superar los 200 caracteres");
    }

    @Test
    @DisplayName("Una descripción de más de 2000 caracteres se rechaza")
    void validar_descripcionDemasiadoLarga_devuelveViolacionEnDescripcion() {
        ProductoCrearDto dto = new ProductoCrearDto("Auriculares", "a".repeat(2001),
                49.99, null, null, 10, true, null, categoriaValida());

        assertUnaViolacion(dto, "descripcion", "La descripción no puede superar los 2000 caracteres");
    }

    @Test
    @DisplayName("Un precio nulo se rechaza")
    void validar_precioNulo_devuelveViolacionEnPrecio() {
        assertUnaViolacion(dto("Auriculares", null, 10, true), "precio", "El precio es obligatorio");
    }

    @Test
    @DisplayName("Un precio negativo se rechaza")
    void validar_precioNegativo_devuelveViolacionEnPrecio() {
        assertUnaViolacion(dto("Auriculares", -1.0, 10, true), "precio", "El precio no puede ser negativo");
    }

    @Test
    @DisplayName("Un precio igual a cero se acepta")
    void validar_precioCero_seAcepta() {
        assertThat(VALIDADOR.validate(dto("Auriculares", 0.0, 10, true))).isEmpty();
    }

    @Test
    @DisplayName("Un stock negativo se rechaza")
    void validar_stockNegativo_devuelveViolacionEnStock() {
        assertUnaViolacion(dto("Auriculares", 49.99, -1, true), "stock", "El stock no puede ser negativo");
    }

    @Test
    @DisplayName("Un stock sin informar se acepta (se guardará con 0)")
    void validar_stockOmitido_seAcepta() {
        assertThat(VALIDADOR.validate(dto("Auriculares", 49.99, null, true))).isEmpty();
    }

    @Test
    @DisplayName("Un producto sin indicar si es visible se rechaza")
    void validar_disponibleNulo_devuelveViolacionEnDisponible() {
        assertUnaViolacion(dto("Auriculares", 49.99, 10, null), "disponible",
                "Indica si el producto debe estar visible");
    }

    @ParameterizedTest
    @ValueSource(doubles = { -0.01, 100.01 })
    @DisplayName("Un descuento fuera del rango 0 a 100 se rechaza")
    void validar_descuentoFueraDeRango_devuelveViolacionEnDescuento(double descuento) {
        ProductoCrearDto dto = new ProductoCrearDto("Auriculares", null,
                49.99, descuento, null, 10, true, null, categoriaValida());

        assertUnaViolacion(dto, "descuento", "El descuento debe estar entre 0 y 100");
    }

    @ParameterizedTest
    @ValueSource(doubles = { -0.01, 100.01 })
    @DisplayName("Un descuento premium fuera del rango 0 a 100 se rechaza")
    void validar_descuentoPremiumFueraDeRango_devuelveViolacionEnDescuentoPremium(double descuento) {
        ProductoCrearDto dto = new ProductoCrearDto("Auriculares", null,
                49.99, null, descuento, 10, true, null, categoriaValida());

        assertUnaViolacion(dto, "descuentoPremium", "El descuento premium debe estar entre 0 y 100");
    }

    @ParameterizedTest
    @ValueSource(doubles = { 0.0, 100.0 })
    @DisplayName("Los descuentos en los límites 0 y 100 se aceptan")
    void validar_descuentosEnLosLimites_seAceptan(double descuento) {
        ProductoCrearDto dto = new ProductoCrearDto("Auriculares", null,
                49.99, descuento, descuento, 10, true, null, categoriaValida());

        assertThat(VALIDADOR.validate(dto)).isEmpty();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @DisplayName("Un producto sin categorías (nulo o vacío) se rechaza")
    void validar_sinCategorias_devuelveViolacionEnCategorias(List<String> categorias) {
        ProductoCrearDto dto = new ProductoCrearDto("Auriculares", null,
                49.99, null, null, 10, true, null, categorias);

        assertUnaViolacion(dto, "categorias", "Debes seleccionar al menos una categoría");
    }

    @ParameterizedTest
    @ValueSource(strings = { "abc", "ghijklmnopqrstuvwxyzghij", "" })
    @DisplayName("Una categoría con un id mal formado se rechaza")
    void validar_categoriaConIdMalFormado_devuelveViolacionEnCategorias(String categoriaId) {
        ProductoCrearDto dto = new ProductoCrearDto("Auriculares", null,
                49.99, null, null, 10, true, null, List.of(categoriaId));

        Set<ConstraintViolation<ProductoCrearDto>> violaciones = VALIDADOR.validate(dto);

        assertThat(violaciones).hasSize(1);
        ConstraintViolation<ProductoCrearDto> violacion = violaciones.iterator().next();
        assertThat(violacion.getPropertyPath().toString()).startsWith("categorias");
        assertThat(violacion.getMessage()).isEqualTo("La categoría seleccionada no es válida");
    }

    private static List<String> categoriaValida() {
        return List.of(new ObjectId().toHexString());
    }

    private static ProductoCrearDto dto(String nombre, Double precio, Integer stock, Boolean disponible) {
        return new ProductoCrearDto(nombre, null, precio, null, null, stock, disponible, null, categoriaValida());
    }

    /** Comprueba que el DTO tiene una única violación, en el campo y con el mensaje indicados. */
    private static void assertUnaViolacion(ProductoCrearDto dto, String campo, String mensaje) {
        Set<ConstraintViolation<ProductoCrearDto>> violaciones = VALIDADOR.validate(dto);

        assertThat(violaciones).hasSize(1);
        ConstraintViolation<ProductoCrearDto> violacion = violaciones.iterator().next();
        assertThat(violacion.getPropertyPath()).hasToString(campo);
        assertThat(violacion.getMessage()).isEqualTo(mensaje);
    }
}

@ExtendWith(MockitoExtension.class)
class HU12ServicioTDDTest {

    @Mock
    private ProductoRepository productoRepository;

    @Mock
    private ClienteRepository clienteRepository;

    @Mock
    private CategoriaRepository categoriaRepository;

    @Mock
    private ImagenProductoService imagenProductoService;

    @InjectMocks
    private ProductoService productoService;

    private final ObjectId vendedorId = new ObjectId();
    private final ObjectId categoriaId = new ObjectId();

    @Test
    @DisplayName("Crear un producto válido lo guarda asociado al vendedor autenticado")
    void crearProducto_datosValidos_guardaProductoConVendedor() {
        Producto guardado = crearYCapturar(dto("Auriculares Bluetooth", 49.99, 50, true));

        assertThat(guardado.getVendedorId()).isEqualTo(vendedorId);
        assertThat(guardado.getNombre()).isEqualTo("Auriculares Bluetooth");
        assertThat(guardado.getCategorias()).containsExactly(categoriaId);
    }

    @Test
    @DisplayName("La respuesta del alta devuelve el nombre del producto creado")
    void crearProducto_datosValidos_devuelveElNombreDelProducto() {
        when(productoRepository.save(any(Producto.class)))
                .thenAnswer(invocacion -> invocacion.getArgument(0));

        when(imagenProductoService.guardarImagen(any(MultipartFile.class)))
                .thenReturn(ImagenPruebaHU12.RUTA_PUBLICA);

        ProductoRespuestaDto respuesta = productoService.crearProducto(
                dto("Auriculares Bluetooth", 49.99, 50, true),
                vendedorId.toHexString(), ImagenPruebaHU12.archivo());

        assertThat(respuesta.nombre()).isEqualTo("Auriculares Bluetooth");
    }

    @Test
    @DisplayName("El nombre se guarda sin espacios al principio ni al final")
    void crearProducto_nombreConEspacios_loRecorta() {
        Producto guardado = crearYCapturar(dto("  Teclado  ", 49.99, 5, true));

        assertThat(guardado.getNombre()).isEqualTo("Teclado");
    }

    @Test
    @DisplayName("El producto se guarda con la fecha de creación")
    void crearProducto_datosValidos_asignaFechaDeCreacion() {
        Instant antes = Instant.now();

        Producto guardado = crearYCapturar(dto("Teclado", 49.99, 5, true));

        assertThat(guardado.getFechaCreacion()).isBetween(antes, Instant.now());
    }

    @Test
    @DisplayName("El precio y los descuentos se guardan con su valor exacto")
    void crearProducto_precioYDescuentos_losGuardaSinPerderPrecision() {
        ProductoCrearDto dto = new ProductoCrearDto("Teclado", null,
                49.99, 10.0, 20.0, 5, true, null, List.of(categoriaId.toHexString()));

        Producto guardado = crearYCapturar(dto);

        assertThat(guardado.getPrecio()).isEqualByComparingTo("49.99");
        assertThat(guardado.getDescuento()).isEqualByComparingTo("10");
        assertThat(guardado.getDescuentoPremium()).isEqualByComparingTo("20");
    }

    @Test
    @DisplayName("Si no se informa el stock, el producto se guarda con stock 0")
    void crearProducto_sinStock_guardaConStockCero() {
        Producto guardado = crearYCapturar(dto("Teclado", 49.99, null, true));

        assertThat(guardado.getStock()).isZero();
    }

    @Test
    @DisplayName("Si se informa el stock, se guarda el indicado")
    void crearProducto_conStock_guardaElStockIndicado() {
        Producto guardado = crearYCapturar(dto("Teclado", 49.99, 50, true));

        assertThat(guardado.getStock()).isEqualTo(50);
    }

    @Test
    @DisplayName("Si no se informa disponible, el producto se guarda como disponible")
    void crearProducto_sinDisponible_guardaComoDisponible() {
        Producto guardado = crearYCapturar(dto("Teclado", 49.99, 5, null));

        assertThat(guardado.isDisponible()).isTrue();
    }

    @Test
    @DisplayName("Un producto marcado como no visible se guarda como no disponible")
    void crearProducto_noDisponible_guardaComoNoDisponible() {
        Producto guardado = crearYCapturar(dto("Teclado", 49.99, 5, false));

        assertThat(guardado.isDisponible()).isFalse();
    }

    @Test
    @DisplayName("Crear un producto exclusivo Premium guarda la marca de acceso")
    void crearProducto_soloPremium_guardaMarcaExclusiva() {
        ProductoCrearDto dto = new ProductoCrearDto("Producto premium", null,
                49.99, null, null, 10, true, null, List.of(categoriaId.toHexString()), true);

        assertThat(crearYCapturar(dto).isSoloPremium()).isTrue();
    }

    @Test
    @DisplayName("Si no se indica exclusividad, el producto no es exclusivo Premium")
    void crearProducto_sinMarcaPremium_noEsExclusivo() {
        assertThat(crearYCapturar(dto("Teclado", 49.99, 5, true)).isSoloPremium()).isFalse();
    }

    @Test
    @DisplayName("Una URL enviada en el DTO se ignora; se guarda la ruta segura generada")
    void crearProducto_urlEnDto_noSustituyeImagenProcesada() {
        ProductoCrearDto dto = new ProductoCrearDto("Teclado", "   ",
                49.99, null, null, 5, true,
                "https://ejemplo.com/imagen.jpg", List.of(categoriaId.toHexString()));

        Producto guardado = crearYCapturar(dto);

        assertThat(guardado.getDescripcion()).isNull();
        assertThat(guardado.getImagen()).isEqualTo(ImagenPruebaHU12.RUTA_PUBLICA);
    }

    @Test
    @DisplayName("Las categorías repetidas se guardan una sola vez")
    void crearProducto_categoriasRepetidas_seGuardanUnaVez() {
        ProductoCrearDto dto = new ProductoCrearDto("Teclado", null,
                49.99, null, null, 5, true, null,
                List.of(categoriaId.toHexString(), categoriaId.toHexString()));

        assertThat(crearYCapturar(dto).getCategorias()).containsExactly(categoriaId);
    }

    @Test
    @DisplayName("Un descuento premium inferior al estándar se acepta si la suma no supera 100")
    void crearProducto_descuentoPremiumInferiorAlEstandar_seGuarda() {
        ProductoCrearDto dto = new ProductoCrearDto("Teclado", null,
                49.99, 10.0, 5.0, 5, true, null, List.of(categoriaId.toHexString()));

        Producto guardado = crearYCapturar(dto);

        assertThat(guardado.getDescuento()).isEqualByComparingTo("10");
        assertThat(guardado.getDescuentoPremium()).isEqualByComparingTo("5");
    }

    @Test
    @DisplayName("Un descuento premium sin descuento estándar se acepta")
    void crearProducto_descuentoPremiumSinDescuentoEstandar_seAcepta() {
        ProductoCrearDto dto = new ProductoCrearDto("Teclado", null,
                49.99, null, 5.0, 5, true, null, List.of(categoriaId.toHexString()));

        Producto guardado = crearYCapturar(dto);

        assertThat(guardado.getDescuento()).isNull();
        assertThat(guardado.getDescuentoPremium()).isEqualByComparingTo("5");
    }

    @Test
    @DisplayName("Un id de vendedor no válido se rechaza sin llegar al repositorio")
    void crearProducto_idVendedorNoValido_noLlegaAlRepositorio() {
        ProductoCrearDto dto = dto("Teclado", 49.99, 5, true);

        MultipartFile imagen = ImagenPruebaHU12.archivo();

        assertThatThrownBy(() -> productoService.crearProducto(
                dto, "no-es-un-id", imagen))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Imagen rechazada: nunca se guarda el producto")
    void crearProducto_imagenRechazada_noGuardaProducto() {
        ProductoCrearDto dto = dto("Teclado", 49.99, 5, true);
        when(imagenProductoService.guardarImagen(any(MultipartFile.class)))
                .thenThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST, "Imagen inválida"));

        MultipartFile imagen = ImagenPruebaHU12.archivo();
        String idVendedor = vendedorId.toHexString();

        assertThatThrownBy(() -> productoService.crearProducto(
                dto, idVendedor, imagen))
                .isInstanceOf(ResponseStatusException.class);

        verifyNoInteractions(productoRepository);
    }

    @Test
    @DisplayName("Si MongoDB falla, se elimina la imagen almacenada")
    void crearProducto_errorPersistencia_eliminaImagen() throws Exception {
        ProductoCrearDto dto = dto("Teclado", 49.99, 5, true);
        when(imagenProductoService.guardarImagen(any(MultipartFile.class)))
                .thenReturn(ImagenPruebaHU12.RUTA_PUBLICA);
        when(productoRepository.save(any(Producto.class)))
                .thenThrow(new IllegalStateException("Fallo de MongoDB"));

        MultipartFile imagen = ImagenPruebaHU12.archivo();
    String idVendedor = vendedorId.toHexString();

    assertThatThrownBy(() -> productoService.crearProducto(
            dto, idVendedor, imagen))
            .isInstanceOf(IllegalStateException.class);

        verify(imagenProductoService).eliminarImagen(ImagenPruebaHU12.RUTA_PUBLICA);
    }

    /** Crea el producto con el vendedor del test y devuelve el documento que se envió al repositorio. */
    private Producto crearYCapturar(ProductoCrearDto dto) {
        when(productoRepository.save(any(Producto.class)))
                .thenAnswer(invocacion -> invocacion.getArgument(0));

        when(imagenProductoService.guardarImagen(any(MultipartFile.class)))
                .thenReturn(ImagenPruebaHU12.RUTA_PUBLICA);

        productoService.crearProducto(
                dto, vendedorId.toHexString(), ImagenPruebaHU12.archivo());

        ArgumentCaptor<Producto> captor = ArgumentCaptor.forClass(Producto.class);
        verify(productoRepository).save(captor.capture());
        return captor.getValue();
    }

    private ProductoCrearDto dto(String nombre, Double precio, Integer stock, Boolean disponible) {
        return new ProductoCrearDto(nombre, null, precio, null, null, stock, disponible, null,
                List.of(categoriaId.toHexString()));
    }
}

@SpringBootTest(properties = "spring.mongodb.uri=mongodb://localhost:27017/esibuy_test")
class HU12PersistenciaTDDTest {

    @MockitoBean
    private ImagenProductoService imagenProductoService;

    private static final String COLECCION_PRODUCTOS = "productos";
    private static final String COLECCION_CLIENTES = "clientes";

    @Autowired
    private ProductoService productoService;

    @Autowired
    private ClienteRepository clienteRepository;

    @Autowired
    private MongoTemplate mongoTemplate;

    @BeforeEach
    void prepararColecciones() {
        mongoTemplate.dropCollection(COLECCION_PRODUCTOS);
        mongoTemplate.dropCollection(COLECCION_CLIENTES);
        when(imagenProductoService.guardarImagen(any(MultipartFile.class)))
                .thenReturn(ImagenPruebaHU12.RUTA_PUBLICA);
    }

    @AfterEach
    void limpiarColecciones() {
        mongoTemplate.dropCollection(COLECCION_PRODUCTOS);
        mongoTemplate.dropCollection(COLECCION_CLIENTES);
    }

    @Test
    @DisplayName("El producto se guarda en MongoDB con el vendedor y los tipos del esquema")
    void crearProducto_guardaDocumentoConLosTiposDelEsquema() {
        ObjectId vendedorId = new ObjectId();
        ObjectId categoriaId = new ObjectId();
        ProductoCrearDto dto = new ProductoCrearDto("Auriculares Bluetooth", "Inalámbricos",
                49.99, 10.0, 20.0, 50, true, null, List.of(categoriaId.toHexString()));

        productoService.crearProducto(dto, vendedorId.toHexString(), ImagenPruebaHU12.archivo());

        Document guardado = mongoTemplate.getCollection(COLECCION_PRODUCTOS).find().first();
        assertThat(guardado)
            .isNotNull()
            .containsEntry("vendedorId", vendedorId)
            .containsEntry("categorias", List.of(categoriaId))
            .containsEntry("disponible", true)
            .containsEntry("imagen", ImagenPruebaHU12.RUTA_PUBLICA);
        assertThat(guardado.get("precio")).isInstanceOf(Double.class).isEqualTo(49.99);
        assertThat(guardado.get("descuento")).isInstanceOf(Double.class).isEqualTo(10.0);
        assertThat(guardado.get("descuentoPremium")).isInstanceOf(Double.class).isEqualTo(20.0);
        assertThat(guardado.get("stock")).isInstanceOf(Integer.class).isEqualTo(50);
        
        assertThat(guardado.get("fechaCreacion")).isInstanceOf(Date.class);
        
    }

    @Test
    @DisplayName("Un producto sin stock informado queda guardado con stock 0 en MongoDB")
    void crearProducto_sinStock_guardaStockCeroEnMongo() {
        productoService.crearProducto(
                dto("Sin stock", null, true, false), new ObjectId().toHexString(), ImagenPruebaHU12.archivo());

        Document guardado = mongoTemplate.getCollection(COLECCION_PRODUCTOS).find().first();
        assertThat(guardado).isNotNull();
        assertThat(guardado.get("stock")).isInstanceOf(Integer.class).isEqualTo(0);
    }

    @Test
    @DisplayName("El producto creado aparece en el panel de su vendedor")
    void crearProducto_apareceEnElPanelDeSuVendedor() {
        ObjectId vendedorId = new ObjectId();

        productoService.crearProducto(
                dto("Mi producto", 5, true, false), vendedorId.toHexString(), ImagenPruebaHU12.archivo());

        assertThat(productoService.obtenerProductosPorVendedor(vendedorId.toHexString()))
                .extracting(ProductoResumenDto::nombre)
                .containsExactly("Mi producto");
    }

    @Test
    @DisplayName("El producto creado no aparece en el panel de otro vendedor")
    void crearProducto_noApareceEnElPanelDeOtroVendedor() {
        productoService.crearProducto(
                dto("Mi producto", 5, true, false), new ObjectId().toHexString(), ImagenPruebaHU12.archivo());

        assertThat(productoService.obtenerProductosPorVendedor(new ObjectId().toHexString())).isEmpty();
    }

    @Test
    @DisplayName("Un producto visible y con stock aparece en el catálogo de un cliente")
    void crearProducto_visibleYConStock_apareceEnElCatalogo() {
        String clienteId = guardarCliente(TipoCliente.NORMAL);

        productoService.crearProducto(
                dto("Visible", 5, true, false), new ObjectId().toHexString(), ImagenPruebaHU12.archivo());

        assertThat(productoService.obtenerCatalogo(clienteId))
                .extracting(ProductoCatalogoDto::nombre)
                .containsExactly("Visible");
    }

    @Test
    @DisplayName("Un producto creado como no visible no aparece en el catálogo")
    void crearProducto_noDisponible_noApareceEnElCatalogo() {
        String clienteNormalId = guardarCliente(TipoCliente.NORMAL);
        String clientePremiumId = guardarCliente(TipoCliente.PREMIUM);

        productoService.crearProducto(
                dto("Oculto", 5, false, false), new ObjectId().toHexString(), ImagenPruebaHU12.archivo());

        assertThat(productoService.obtenerCatalogo(clienteNormalId)).isEmpty();
        assertThat(productoService.obtenerCatalogo(clientePremiumId)).isEmpty();
    }

    @Test
    @DisplayName("Un producto exclusivo aparece en ambos catálogos con el aviso para clientes normales")
    void crearProducto_soloPremium_indicaSiElClienteRequierePremium() {
        String clienteNormalId = guardarCliente(TipoCliente.NORMAL);
        String clientePremiumId = guardarCliente(TipoCliente.PREMIUM);

        productoService.crearProducto(
                dto("Exclusivo", 5, true, true), new ObjectId().toHexString(), ImagenPruebaHU12.archivo());

        assertThat(productoService.obtenerCatalogo(clienteNormalId)).singleElement()
                .satisfies(producto -> {
                    assertThat(producto.nombre()).isEqualTo("Exclusivo");
                    assertThat(producto.requierePremium()).isTrue();
                });
        assertThat(productoService.obtenerCatalogo(clientePremiumId)).singleElement()
                .satisfies(producto -> {
                    assertThat(producto.nombre()).isEqualTo("Exclusivo");
                    assertThat(producto.requierePremium()).isFalse();
                });
    }

    private String guardarCliente(TipoCliente tipoCliente) {
        String usuarioId = new ObjectId().toHexString();
        Cliente cliente = new Cliente();
        cliente.setUsuarioId(usuarioId);
        cliente.setFechaNacimiento(LocalDate.of(2000, 1, 1));
        cliente.setTipoCliente(tipoCliente);
        clienteRepository.save(cliente);
        return usuarioId;
    }

    private static ProductoCrearDto dto(String nombre, Integer stock, boolean disponible, boolean soloPremium) {
        return new ProductoCrearDto(nombre, null, 12.5, null, null, stock, disponible, null,
                List.of(new ObjectId().toHexString()), soloPremium);
    }
}

/** Archivo simulado para las pruebas HU-12. */
final class ImagenPruebaHU12 {

    static final String RUTA_PUBLICA =
            "/api/imagenes/productos/00000000-0000-4000-8000-000000000000.png";

    private ImagenPruebaHU12() {
    }

    static MockMultipartFile archivo() {
        return new MockMultipartFile(
                "imagen",
                "producto.png",
                MediaType.IMAGE_PNG_VALUE,
                new byte[] {1, 2, 3}
        );
    }
}
