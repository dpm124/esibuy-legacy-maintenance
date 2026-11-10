# HU-12 — Documentación TDD

## Índice

1. [Parte 1: Inventario de pruebas](#parte-1-inventario-de-pruebas)
2. [Parte 2 RED: Tests ejecutables](#parte-2-red-tests-ejecutables)
3. [Parte 3 GREEN: Implementación mínima](#parte-3-green-implementacion-minima)
4. [Parte 4 REFACTOR: Mejora del código](#parte-4-refactor-mejora-del-codigo)

## Parte 1 Inventario de pruebas

```java
// Validación del DTO (ProductoCrearDtoTest)
// validar_precioNegativo_devuelveViolacionEnPrecio: un precio negativo se rechaza con un mensaje en el campo precio.
// validar_stockNegativo_devuelveViolacionEnStock: un stock negativo se rechaza con un mensaje en el campo stock.
// validar_nombreEnBlanco_devuelveViolacionEnNombre: un nombre en blanco se rechaza con un mensaje en el campo nombre.
// validar_precioNulo_devuelveViolacionEnPrecio: un precio nulo se rechaza con un mensaje en el campo precio.
// validar_sinCategorias_devuelveViolacionEnCategorias: un producto sin categorías (nulo o vacío) se rechaza.
// validar_nombreDemasiadoLargo_devuelveViolacionEnNombre: un nombre de más de 200 caracteres se rechaza.
// validar_descripcionDemasiadoLarga_devuelveViolacionEnDescripcion: una descripción de más de 2000 caracteres se rechaza.
// validar_descuentoFueraDeRango_devuelveViolacionEnDescuento: un descuento fuera del rango 0 a 100 se rechaza.
// validar_descuentoPremiumFueraDeRango_devuelveViolacionEnDescuentoPremium: un descuento premium fuera del rango 0 a 100 se rechaza.
// validar_descuentosEnLosLimites_noDevuelveViolaciones: los descuentos en los límites 0 y 100 se aceptan.
// validar_categoriaConIdMalFormado_devuelveViolacionEnCategorias: una categoría con un id mal formado se rechaza.

// Servicio (ProductoServiceTest)
// crearProducto_datosValidos_guardaProductoConVendedor: un producto válido se guarda asociado al vendedor autenticado.
// crearProducto_soloPremium_guardaMarcaExclusiva: un producto exclusivo Premium guarda la marca de acceso.
// crearProducto_sinStock_guardaConStockCero: un producto creado sin stock se guarda con stock 0 y desactivado.
// crearProducto_sinDisponible_guardaComoDisponible: si no se informa disponible, se guarda como disponible.
// crearProducto_nombreConEspacios_normalizaYAsignaCampos: se recorta el nombre y se guardan descuentos, categorías y fecha de creación.
// crearProducto_sumaDeDescuentosSuperiorACien_devuelve400: una suma de descuentos superior al 100 % se rechaza con 400 y no se guarda.
// crearProducto_descuentosQueSumanCien_seAceptan: que los descuentos sumen exactamente 100 % es válido y el Premium puede ser menor que el estándar.
// crearProducto_opcionalesEnBlancoYCategoriasRepetidas_losNormaliza: descripción e imagen en blanco se guardan nulas y las categorías repetidas una sola vez.
// crearProducto_idVendedorNoValido_lanzaIllegalArgument: un id de vendedor no válido se rechaza sin llegar al repositorio.

// Endpoint (ProductoControllerTest)
// crearProducto_datosValidos_devuelve201: un vendedor que envía un producto válido recibe 201 con el producto creado.
// crearProducto_precioNegativo_devuelve400: un producto con datos inválidos recibe 400 y no llega al servicio.

// Persistencia (ProductoPersistenciaTest)
// crearProducto_datosValidos_guardaDocumentoConLosTiposDelEsquema: el producto se guarda en MongoDB con el vendedor y los tipos del esquema.
```

## Parte 2 RED: Tests ejecutables

Los tests están en `backend/src/test/java/esibuy/tienda/` (carpetas `dto`, `service` y `controller`).

**`dto/ProductoCrearDtoTest.java`**

```java
package esibuy.tienda.dto;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.List;
import java.util.Set;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;


class ProductoCrearDtoTest {

        private static final Validator VALIDADOR = Validation.buildDefaultValidatorFactory().getValidator();

        @Test
        @DisplayName("Un precio negativo se rechaza con un mensaje en el campo precio")
        void validar_precioNegativo_devuelveViolacionEnPrecio() {
                ProductoCrearDto dto = new ProductoCrearDto("Auriculares Bluetooth", null,
                                -1.0, null, null, 10, true, null, List.of(new ObjectId().toHexString()));

                Set<ConstraintViolation<ProductoCrearDto>> violaciones = VALIDADOR.validate(dto);

                assertThat(violaciones).hasSize(1);
                ConstraintViolation<ProductoCrearDto> violacion = violaciones.iterator().next();
                assertThat(violacion.getPropertyPath()).hasToString("precio");
                assertThat(violacion.getMessage()).isEqualTo("El precio no puede ser negativo");
        }

        @Test
        @DisplayName("Un stock negativo se rechaza con un mensaje en el campo stock")
        void validar_stockNegativo_devuelveViolacionEnStock() {
                ProductoCrearDto dto = new ProductoCrearDto("Auriculares Bluetooth", null,
                                49.99, null, null, -1, true, null, List.of(new ObjectId().toHexString()));

                Set<ConstraintViolation<ProductoCrearDto>> violaciones = VALIDADOR.validate(dto);

                assertThat(violaciones).hasSize(1);
                ConstraintViolation<ProductoCrearDto> violacion = violaciones.iterator().next();
                assertThat(violacion.getPropertyPath()).hasToString("stock");
                assertThat(violacion.getMessage()).isEqualTo("El stock no puede ser negativo");
        }

        @Test
        @DisplayName("Un nombre en blanco se rechaza con un mensaje en el campo nombre")
        void validar_nombreEnBlanco_devuelveViolacionEnNombre() {
                ProductoCrearDto dto = new ProductoCrearDto("   ", null,
                                49.99, null, null, 10, true, null, List.of(new ObjectId().toHexString()));

                Set<ConstraintViolation<ProductoCrearDto>> violaciones = VALIDADOR.validate(dto);

                assertThat(violaciones).hasSize(1);
                ConstraintViolation<ProductoCrearDto> violacion = violaciones.iterator().next();
                assertThat(violacion.getPropertyPath()).hasToString("nombre");
                assertThat(violacion.getMessage()).isEqualTo("El nombre es obligatorio");
        }

        @Test
        @DisplayName("Un precio nulo se rechaza con un mensaje en el campo precio")
        void validar_precioNulo_devuelveViolacionEnPrecio() {
                ProductoCrearDto dto = new ProductoCrearDto("Auriculares Bluetooth", null,
                                null, null, null, 10, true, null, List.of(new ObjectId().toHexString()));

                Set<ConstraintViolation<ProductoCrearDto>> violaciones = VALIDADOR.validate(dto);

                assertThat(violaciones).hasSize(1);
                ConstraintViolation<ProductoCrearDto> violacion = violaciones.iterator().next();
                assertThat(violacion.getPropertyPath()).hasToString("precio");
                assertThat(violacion.getMessage()).isEqualTo("El precio es obligatorio");
        }

        @ParameterizedTest
        @NullAndEmptySource
        @DisplayName("Un producto sin categorías (nulo o vacío) se rechaza con un mensaje en el campo categorias")
        void validar_sinCategorias_devuelveViolacionEnCategorias(List<String> categorias) {
                ProductoCrearDto dto = new ProductoCrearDto("Auriculares Bluetooth", null,
                                49.99, null, null, 10, true, null, categorias);

                Set<ConstraintViolation<ProductoCrearDto>> violaciones = VALIDADOR.validate(dto);

                assertThat(violaciones).hasSize(1);
                ConstraintViolation<ProductoCrearDto> violacion = violaciones.iterator().next();
                assertThat(violacion.getPropertyPath()).hasToString("categorias");
                assertThat(violacion.getMessage()).isEqualTo("Debes seleccionar al menos una categoría");
        }

        @Test
        @DisplayName("Un nombre de más de 200 caracteres se rechaza con un mensaje en el campo nombre")
        void validar_nombreDemasiadoLargo_devuelveViolacionEnNombre() {
                String nombreLargo = "a".repeat(201);
                ProductoCrearDto dto = new ProductoCrearDto(nombreLargo, null,
                                49.99, null, null, 10, true, null, List.of(new ObjectId().toHexString()));

                Set<ConstraintViolation<ProductoCrearDto>> violaciones = VALIDADOR.validate(dto);

                assertThat(violaciones).hasSize(1);
                ConstraintViolation<ProductoCrearDto> violacion = violaciones.iterator().next();
                assertThat(violacion.getPropertyPath()).hasToString("nombre");
                assertThat(violacion.getMessage()).isEqualTo("El nombre no puede superar los 200 caracteres");
        }

        @Test
        @DisplayName("Una descripción de más de 2000 caracteres se rechaza con un mensaje en el campo descripcion")
        void validar_descripcionDemasiadoLarga_devuelveViolacionEnDescripcion() {
                String descripcionLarga = "a".repeat(2001);
                ProductoCrearDto dto = new ProductoCrearDto("Auriculares Bluetooth", descripcionLarga,
                                49.99, null, null, 10, true, null, List.of(new ObjectId().toHexString()));

                Set<ConstraintViolation<ProductoCrearDto>> violaciones = VALIDADOR.validate(dto);

                assertThat(violaciones).hasSize(1);
                ConstraintViolation<ProductoCrearDto> violacion = violaciones.iterator().next();
                assertThat(violacion.getPropertyPath()).hasToString("descripcion");
                assertThat(violacion.getMessage())
                                .isEqualTo("La descripción no puede superar los 2000 caracteres");
        }

        @ParameterizedTest
        @ValueSource(doubles = { -0.01, 100.01 })
        @DisplayName("Un descuento fuera del rango 0 a 100 se rechaza con un mensaje en el campo descuento")
        void validar_descuentoFueraDeRango_devuelveViolacionEnDescuento(double descuento) {
                ProductoCrearDto dto = new ProductoCrearDto("Auriculares Bluetooth", null,
                                49.99, descuento, null, 10, true, null, List.of(new ObjectId().toHexString()));

                Set<ConstraintViolation<ProductoCrearDto>> violaciones = VALIDADOR.validate(dto);

                assertThat(violaciones).hasSize(1);
                ConstraintViolation<ProductoCrearDto> violacion = violaciones.iterator().next();
                assertThat(violacion.getPropertyPath()).hasToString("descuento");
                assertThat(violacion.getMessage()).isEqualTo("El descuento debe estar entre 0 y 100");
        }

        @ParameterizedTest
        @ValueSource(doubles = { -0.01, 100.01 })
        @DisplayName("Un descuento premium fuera del rango 0 a 100 se rechaza con un mensaje en el campo descuentoPremium")
        void validar_descuentoPremiumFueraDeRango_devuelveViolacionEnDescuentoPremium(double descuento) {
                ProductoCrearDto dto = new ProductoCrearDto("Auriculares Bluetooth", null,
                                49.99, null, descuento, 10, true, null, List.of(new ObjectId().toHexString()));

                Set<ConstraintViolation<ProductoCrearDto>> violaciones = VALIDADOR.validate(dto);

                assertThat(violaciones).hasSize(1);
                ConstraintViolation<ProductoCrearDto> violacion = violaciones.iterator().next();
                assertThat(violacion.getPropertyPath()).hasToString("descuentoPremium");
                assertThat(violacion.getMessage()).isEqualTo("El descuento premium debe estar entre 0 y 100");
        }

        @ParameterizedTest
        @ValueSource(doubles = { 0.0, 100.0 })
        @DisplayName("Los descuentos en los límites 0 y 100 se aceptan")
        void validar_descuentosEnLosLimites_noDevuelveViolaciones(double descuento) {
                ProductoCrearDto dto = new ProductoCrearDto("Auriculares Bluetooth", null,
                                49.99, descuento, descuento, 10, true, null, List.of(new ObjectId().toHexString()));

                Set<ConstraintViolation<ProductoCrearDto>> violaciones = VALIDADOR.validate(dto);

                assertThat(violaciones).isEmpty();
        }

        @ParameterizedTest
        @ValueSource(strings = { "abc", "ghijklmnopqrstuvwxyzghij", "" })
        @DisplayName("Una categoría con un id mal formado se rechaza con un mensaje en el campo categorias")
        void validar_categoriaConIdMalFormado_devuelveViolacionEnCategorias(String categoriaId) {
                ProductoCrearDto dto = new ProductoCrearDto("Auriculares Bluetooth", null,
                                49.99, null, null, 10, true, null, List.of(categoriaId));

                Set<ConstraintViolation<ProductoCrearDto>> violaciones = VALIDADOR.validate(dto);

                assertThat(violaciones).hasSize(1);
                ConstraintViolation<ProductoCrearDto> violacion = violaciones.iterator().next();
                assertThat(violacion.getPropertyPath().toString()).startsWith("categorias");
                assertThat(violacion.getMessage()).isEqualTo("La categoría seleccionada no es válida");
        }
}
```

**`service/ProductoServiceTest.java`** (solo los tests de HU-12)

```java
package esibuy.tienda.service;

@ExtendWith(MockitoExtension.class)
class ProductoServiceTest {

    @Mock
    private ProductoRepository productoRepository;

    @Mock
    private ClienteRepository clienteRepository;

    @Mock
    private CategoriaRepository categoriaRepository;

    @InjectMocks
    private ProductoService productoService;

    @Test
    @DisplayName("Crear un producto válido lo guarda asociado al vendedor autenticado")
    void crearProducto_datosValidos_guardaProductoConVendedor() {
        ObjectId vendedorId = new ObjectId();
        String categoriaId = new ObjectId().toHexString();
        ProductoCrearDto dto = new ProductoCrearDto("Auriculares Bluetooth", "Inalámbricos",
                49.99, null, null, 50, true, null, List.of(categoriaId));
        Producto productoGuardado = new Producto();
        productoGuardado.setId(new ObjectId());
        productoGuardado.setNombre("Auriculares Bluetooth");
        when(productoRepository.save(any(Producto.class))).thenReturn(productoGuardado);

        ProductoRespuestaDto respuesta = productoService.crearProducto(dto, vendedorId.toHexString());

        ArgumentCaptor<Producto> captor = ArgumentCaptor.forClass(Producto.class);
        verify(productoRepository).save(captor.capture());
        assertThat(captor.getValue().getVendedorId()).isEqualTo(vendedorId);
        assertThat(captor.getValue().getNombre()).isEqualTo("Auriculares Bluetooth");
        assertThat(captor.getValue().isSoloPremium()).isFalse();
        assertThat(respuesta.nombre()).isEqualTo("Auriculares Bluetooth");
    }

    /**
     * Qué: Comprueba que se guarda la marca de exclusividad Premium.
     * Para qué: Asegurar que el catálogo puede aplicar posteriormente el control de acceso.
     * Cómo: Crea un DTO exclusivo y verifica el producto enviado al repositorio.
     */
    @Test
    @DisplayName("Crear un producto exclusivo Premium guarda la marca de acceso")
    void crearProducto_soloPremium_guardaMarcaExclusiva() {
        String categoriaId = new ObjectId().toHexString();
        ProductoCrearDto dto = new ProductoCrearDto("Producto premium", null,
                49.99, null, null, 10, true, null, List.of(categoriaId), true);
        when(productoRepository.save(any(Producto.class)))
                .thenAnswer(invocacion -> invocacion.getArgument(0));

        productoService.crearProducto(dto, new ObjectId().toHexString());

        ArgumentCaptor<Producto> captor = ArgumentCaptor.forClass(Producto.class);
        verify(productoRepository).save(captor.capture());
        assertThat(captor.getValue().isSoloPremium()).isTrue();
    }

    @Test
    @DisplayName("Un producto creado sin stock se guarda desactivado")
    void crearProducto_sinStock_guardaConStockCero() {
        ObjectId vendedorId = new ObjectId();
        String categoriaId = new ObjectId().toHexString();
        ProductoCrearDto dto = new ProductoCrearDto("Auriculares Bluetooth", null,
                49.99, null, null, null, true, null, List.of(categoriaId));
        when(productoRepository.save(any(Producto.class)))
                .thenAnswer(invocacion -> invocacion.getArgument(0));

        productoService.crearProducto(dto, vendedorId.toHexString());

        ArgumentCaptor<Producto> captor = ArgumentCaptor.forClass(Producto.class);
        verify(productoRepository).save(captor.capture());
        assertThat(captor.getValue().getStock()).isZero();
        assertThat(captor.getValue().isDisponible()).isFalse();
    }

    @Test
    @DisplayName("Si no se informa disponible, el producto se guarda como disponible")
    void crearProducto_sinDisponible_guardaComoDisponible() {
        ObjectId vendedorId = new ObjectId();
        String categoriaId = new ObjectId().toHexString();
        ProductoCrearDto dto = new ProductoCrearDto("Auriculares Bluetooth", null,
                49.99, null, null, 10, null, null, List.of(categoriaId));
        when(productoRepository.save(any(Producto.class)))
                .thenAnswer(invocacion -> invocacion.getArgument(0));

        productoService.crearProducto(dto, vendedorId.toHexString());

        ArgumentCaptor<Producto> captor = ArgumentCaptor.forClass(Producto.class);
        verify(productoRepository).save(captor.capture());
        assertThat(captor.getValue().isDisponible()).isTrue();
    }

    @Test
    @DisplayName("Crear un producto recorta el nombre y guarda descuentos, categorías y fecha de creación")
    void crearProducto_nombreConEspacios_normalizaYAsignaCampos() {
        ObjectId vendedorId = new ObjectId();
        ObjectId categoriaId = new ObjectId();
        ProductoCrearDto dto = new ProductoCrearDto(" Teclado ", null,
                49.99, 10.0, null, null, true, null, List.of(categoriaId.toHexString()));
        when(productoRepository.save(any(Producto.class)))
                .thenAnswer(invocacion -> invocacion.getArgument(0));

        ProductoRespuestaDto respuesta = productoService.crearProducto(dto, vendedorId.toHexString());

        ArgumentCaptor<Producto> captor = ArgumentCaptor.forClass(Producto.class);
        verify(productoRepository).save(captor.capture());
        Producto guardado = captor.getValue();
        assertThat(guardado.getNombre()).isEqualTo("Teclado");
        assertThat(guardado.getStock()).isZero();
        assertThat(guardado.getPrecio()).isEqualByComparingTo("49.99");
        assertThat(guardado.getDescuento()).isEqualByComparingTo("10");
        assertThat(guardado.getDescuentoPremium()).isNull();
        assertThat(guardado.getVendedorId()).isEqualTo(vendedorId);
        assertThat(guardado.getCategorias()).containsExactly(categoriaId);
        assertThat(guardado.getFechaCreacion()).isNotNull();
        assertThat(respuesta.nombre()).isEqualTo("Teclado");
    }

    @Test
    @DisplayName("Una suma de descuentos superior al 100 % se rechaza con 400 y no se guarda")
    void crearProducto_sumaDeDescuentosSuperiorACien_devuelve400() {
        ProductoCrearDto dto = new ProductoCrearDto("Teclado", null,
                1.0, 80.0, 30.0, 0, true, null, List.of(new ObjectId().toHexString()));
        String vendedorId = new ObjectId().toHexString();

        assertThatThrownBy(() -> productoService.crearProducto(dto, vendedorId))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        excepcion -> assertThat(excepcion.getStatusCode())
                                .isEqualTo(HttpStatus.BAD_REQUEST));
        verifyNoInteractions(productoRepository);
    }

    @Test
    @DisplayName("Que los descuentos sumen exactamente 100 % es válido, y el Premium puede ser menor que el estándar")
    void crearProducto_descuentosQueSumanCien_seAceptan() {
        ProductoCrearDto dto = new ProductoCrearDto("Teclado", null,
                49.99, 60.0, 40.0, 5, true, null, List.of(new ObjectId().toHexString()));
        when(productoRepository.save(any(Producto.class)))
                .thenAnswer(invocacion -> invocacion.getArgument(0));

        productoService.crearProducto(dto, new ObjectId().toHexString());

        ArgumentCaptor<Producto> captor = ArgumentCaptor.forClass(Producto.class);
        verify(productoRepository).save(captor.capture());
        assertThat(captor.getValue().getDescuento()).isEqualByComparingTo("60");
        assertThat(captor.getValue().getDescuentoPremium()).isEqualByComparingTo("40");
    }

    @Test
    @DisplayName("Descripción e imagen en blanco se guardan como nulas y las categorías repetidas una sola vez")
    void crearProducto_opcionalesEnBlancoYCategoriasRepetidas_losNormaliza() {
        ObjectId categoriaId = new ObjectId();
        ProductoCrearDto dto = new ProductoCrearDto("Teclado", "   ",
                49.99, null, null, 5, true, "  ",
                List.of(categoriaId.toHexString(), categoriaId.toHexString()));
        when(productoRepository.save(any(Producto.class)))
                .thenAnswer(invocacion -> invocacion.getArgument(0));

        productoService.crearProducto(dto, new ObjectId().toHexString());

        ArgumentCaptor<Producto> captor = ArgumentCaptor.forClass(Producto.class);
        verify(productoRepository).save(captor.capture());
        assertThat(captor.getValue().getDescripcion()).isNull();
        assertThat(captor.getValue().getImagen()).isNull();
        assertThat(captor.getValue().getCategorias()).containsExactly(categoriaId);
    }

    @Test
    @DisplayName("Un id de vendedor no válido se rechaza sin llegar al repositorio")
    void crearProducto_idVendedorNoValido_lanzaIllegalArgument() {
        ProductoCrearDto dto = new ProductoCrearDto("Teclado", null,
                49.99, null, null, 5, true, null, List.of(new ObjectId().toHexString()));

        assertThatThrownBy(() -> productoService.crearProducto(dto, "no-es-un-id"))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(productoRepository);
    }
}
```

**`controller/ProductoControllerTest.java`** (solo los tests de HU-12)

```java
package esibuy.tienda.controller;

@WebMvcTest(ProductoController.class)
class ProductoControllerTest {

        @Autowired
        private MockMvc mockMvc;

        @MockitoBean
        private ProductoService productoService;

        @Test
        @DisplayName("Un vendedor que envía un producto válido recibe 201 con el producto creado")
        void crearProducto_datosValidos_devuelve201() throws Exception {
                String vendedorId = new ObjectId().toHexString();
                String categoriaId = new ObjectId().toHexString();
                String cuerpo = """
                                {
                                  "nombre": "Auriculares Bluetooth",
                                  "descripcion": "Inalámbricos",
                                  "precio": 49.99,
                                  "stock": 50,
                                  "disponible": true,
                                  "categorias": ["%s"]
                                }
                                """.formatted(categoriaId);
                when(productoService.crearProducto(any(ProductoCrearDto.class), eq(vendedorId)))
                                .thenReturn(new ProductoRespuestaDto("Auriculares Bluetooth"));

                mockMvc.perform(post("/api/productos")
                                .principal(() -> vendedorId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(cuerpo))
                                .andExpect(status().isCreated())
                                .andExpect(jsonPath("$.nombre").value("Auriculares Bluetooth"));
        }

        @Test
        @DisplayName("Un producto con datos inválidos recibe 400 y no llega al servicio")
        void crearProducto_precioNegativo_devuelve400() throws Exception {
                String vendedorId = new ObjectId().toHexString();
                String categoriaId = new ObjectId().toHexString();
                String cuerpo = """
                                {
                                  "nombre": "Auriculares Bluetooth",
                                  "precio": -1,
                                  "stock": 50,
                                  "disponible": true,
                                  "categorias": ["%s"]
                                }
                                """.formatted(categoriaId);

                mockMvc.perform(post("/api/productos")
                                .principal(() -> vendedorId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(cuerpo))
                                .andExpect(status().isBadRequest());

                verifyNoInteractions(productoService);
        }
}
```

**`service/ProductoPersistenciaTest.java`** (solo el test de HU-12)

```java
package esibuy.tienda.service;

@SpringBootTest(properties = "spring.mongodb.uri=mongodb://localhost:27017/esibuy_test")
class ProductoPersistenciaTest {

    private static final String BASE_DE_PRUEBAS = "esibuy_test";
    private static final String COLECCION = "productos";
    private static final String COLECCION_CLIENTES = "clientes";

    @Autowired
    private ProductoService productoService;

    @Autowired
    private MongoTemplate mongoTemplate;

    @BeforeEach
    void prepararBaseDePruebas() {
        assertThat(mongoTemplate.getDb().getName()).isEqualTo(BASE_DE_PRUEBAS);
        mongoTemplate.dropCollection(COLECCION);
        mongoTemplate.dropCollection(COLECCION_CLIENTES);
    }

    @AfterEach
    void limpiarBaseDePruebas() {
        mongoTemplate.dropCollection(COLECCION);
        mongoTemplate.dropCollection(COLECCION_CLIENTES);
    }

    @Test
    @DisplayName("El producto se guarda en MongoDB con el vendedor y los tipos del esquema")
    void crearProducto_datosValidos_guardaDocumentoConLosTiposDelEsquema() {
        ObjectId vendedorId = new ObjectId();
        ObjectId categoriaId = new ObjectId();
        ProductoCrearDto dto = new ProductoCrearDto("Auriculares Bluetooth", "Inalámbricos",
                49.99, 10.0, 20.0, 50, true, null, List.of(categoriaId.toHexString()));

        productoService.crearProducto(dto, vendedorId.toHexString());

        Document guardado = mongoTemplate.getCollection(COLECCION).find().first();
        assertThat(guardado).isNotNull();
        assertThat(guardado.get("vendedorId", ObjectId.class)).isEqualTo(vendedorId);
        assertThat(guardado.get("categorias")).asList().containsExactly(categoriaId);
        assertThat(guardado.get("precio")).isInstanceOf(Double.class).isEqualTo(49.99);
        assertThat(guardado.get("descuento")).isInstanceOf(Double.class).isEqualTo(10.0);
        assertThat(guardado.get("descuentoPremium")).isInstanceOf(Double.class).isEqualTo(20.0);
        assertThat(guardado.get("stock")).isInstanceOf(Integer.class).isEqualTo(50);
        assertThat((Boolean) guardado.get("disponible")).isTrue();
        assertThat(guardado.get("fechaCreacion")).isInstanceOf(Date.class);
    }
}
```

Los tests se escribieron antes que el código. Al ejecutarlos, no compilaban porque `ProductoCrearDto`,
`ProductoRespuestaDto` y `ProductoService.crearProducto` no existían. Después, con las clases creadas, el endpoint
`POST /api/productos` respondía 404 y no se guardaba nada en MongoDB.

## Parte 3 GREEN: Implementacion minima

```java
// ProductoCrearDto.java
public record ProductoCrearDto(
        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 200, message = "El nombre no puede superar los 200 caracteres") String nombre,

        @Size(max = 2000, message = "La descripción no puede superar los 2000 caracteres") String descripcion,

        @NotNull(message = "El precio es obligatorio")
        @PositiveOrZero(message = "El precio no puede ser negativo") Double precio,

        @DecimalMin(value = "0.0", message = "El descuento debe estar entre 0 y 100")
        @DecimalMax(value = "100.0", message = "El descuento debe estar entre 0 y 100") Double descuento,

        @DecimalMin(value = "0.0", message = "El descuento premium debe estar entre 0 y 100")
        @DecimalMax(value = "100.0", message = "El descuento premium debe estar entre 0 y 100") Double descuentoPremium,

        @PositiveOrZero(message = "El stock no puede ser negativo") Integer stock,

        @NotNull(message = "Indica si el producto debe estar visible") Boolean disponible,

        @Size(max = 2048, message = "La dirección de imagen no puede superar los 2048 caracteres") String imagen,

        @NotEmpty(message = "Debes seleccionar al menos una categoría")
        List<@Pattern(regexp = "^[a-fA-F0-9]{24}$", message = "La categoría seleccionada no es válida") String> categorias,

        Boolean soloPremium) {
}

// ProductoRespuestaDto.java
public record ProductoRespuestaDto(String nombre) {
}

// ProductoController.java
@PostMapping
@ResponseStatus(HttpStatus.CREATED)
@PreAuthorize("hasRole('VENDEDOR')")
public ProductoRespuestaDto crearProducto(@Valid @RequestBody ProductoCrearDto dto, Principal vendedor) {
    return productoService.crearProducto(dto, vendedor.getName());
}

// ProductoService.java
public ProductoRespuestaDto crearProducto(ProductoCrearDto dto, String idVendedor) {
    validarDescuentos(dto);
    Producto producto = ProductoMapper.aDocumento(dto, convertirObjectId(idVendedor));

    return ProductoMapper.aRespuesta(productoRepository.save(producto));
}

private ObjectId convertirObjectId(String idVendedor) {
    if (!ObjectId.isValid(idVendedor)) {
        throw new IllegalArgumentException("El identificador del vendedor no es válido");
    }
    return new ObjectId(idVendedor);
}

// ProductoMapper.java
public static Producto aDocumento(ProductoCrearDto dto, ObjectId vendedorId) {
    Producto producto = new Producto();
    producto.setNombre(dto.nombre().trim());
    producto.setDescripcion(dto.descripcion() == null || dto.descripcion().isBlank() ? null : dto.descripcion().trim());
    producto.setPrecio(BigDecimal.valueOf(dto.precio()));
    producto.setDescuento(dto.descuento() == null ? null : BigDecimal.valueOf(dto.descuento()));
    producto.setDescuentoPremium(dto.descuentoPremium() == null ? null : BigDecimal.valueOf(dto.descuentoPremium()));
    producto.setStock(dto.stock() != null ? dto.stock() : 0);
    producto.setDisponible(dto.disponible() != null ? dto.disponible() : true);
    producto.setSoloPremium(Boolean.TRUE.equals(dto.soloPremium()));
    producto.setImagen(dto.imagen() == null || dto.imagen().isBlank() ? null : dto.imagen().trim());
    producto.setVendedorId(vendedorId);
    producto.setCategorias(dto.categorias().stream().distinct().map(ObjectId::new).toList());
    producto.setFechaCreacion(Instant.now());
    return producto;
}

public static ProductoRespuestaDto aRespuesta(Producto producto) {
    return new ProductoRespuestaDto(producto.getNombre());
}
```

Dos requisitos se añadieron después y obligaron a nuevos ciclos RED → GREEN:

```java
// ProductoService.java: la suma de los dos descuentos no puede superar el 100 %
private void validarDescuentos(ProductoCrearDto dto) {
    if (dto.descuento() == null || dto.descuentoPremium() == null) {
        return;
    }
    if (dto.descuento() + dto.descuentoPremium() > 100) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "La suma de los descuentos no puede superar el 100 %");
    }
}

// ProductoMapper.java: un producto sin unidades se guarda desactivado
producto.setDisponible(producto.getStock() > 0 && obtenerDisponible(dto));
```

## Parte 4 REFACTOR: Mejora del codigo

`ProductoMapper.aDocumento` repetía la misma comprobación de "nulo o en blanco" en cada campo opcional y los valores
por defecto estaban escritos dentro de las expresiones. Se extrajeron métodos privados con nombre descriptivo y
constantes, sin cambiar el comportamiento: todas las pruebas siguen en verde.

```java
// ProductoMapper.java
private static final int STOCK_INICIAL_POR_DEFECTO = 0;
private static final boolean DISPONIBLE_POR_DEFECTO = true;

private static BigDecimal aBigDecimal(Double valor) {
    return valor == null ? null : BigDecimal.valueOf(valor);
}

private static String normalizarOpcional(String valor) {
    return valor == null || valor.isBlank() ? null : valor.trim();
}

private static int obtenerStock(ProductoCrearDto dto) {
    return dto.stock() != null ? dto.stock() : STOCK_INICIAL_POR_DEFECTO;
}

private static boolean obtenerDisponible(ProductoCrearDto dto) {
    return dto.disponible() != null ? dto.disponible() : DISPONIBLE_POR_DEFECTO;
}
```

`aDocumento` pasó a usarlos: `setDescripcion(normalizarOpcional(dto.descripcion()))`,
`setDescuento(aBigDecimal(dto.descuento()))`, `setStock(obtenerStock(dto))` y `setImagen(normalizarOpcional(dto.imagen()))`.
