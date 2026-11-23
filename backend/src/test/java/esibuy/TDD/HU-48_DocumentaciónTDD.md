# HU-48 — Documentación TDD

## Índice

1. [Parte 1: Inventario de pruebas](#parte-1-inventario-de-pruebas)
2. [Parte 2 RED: Tests ejecutables](#parte-2-red-tests-ejecutables)
3. [Parte 3 GREEN: Implementación mínima](#parte-3-green-implementacion-minima)
4. [Parte 4 REFACTOR: Mejora del código](#parte-4-refactor-mejora-del-codigo)

## Parte 1 Inventario de pruebas

```java
// Servicio
// cambiarDisponibilidad_productoPropio_desactivaYGuarda: verifica una vez el guardado del nuevo estado.
// cambiarDisponibilidad_productoYaEnElEstadoSolicitado_noCambiaOtrosDatos: es idempotente.
// cambiarDisponibilidad_productoSinStock_noSeActiva: rechaza activar productos con stock cero.
// producto_stockLlegaACero_seDesactiva: desactiva automáticamente al agotarse el stock.
// obtenerProductosPorVendedor_datosAntiguosSinStock_muestraNoDisponibleSinGuardar: muestra no disponible el registro antiguo sin stock, sin guardar.
// cambiarDisponibilidad_productoAjeno_noLoModifica: no cambia ni guarda productos de otro vendedor.
// cambiarDisponibilidad_productoInexistente_noLoGuarda: informa que no existe y no guarda.
// cambiarDisponibilidad_idProductoNoValido_noConsultaElRepositorio: rechaza el ID antes de consultar.

// Endpoint y validación HTTP
// cambiarDisponibilidad_productoPropio_devuelve204: acepta el cambio y responde sin contenido.
// cambiarDisponibilidad_cuerpoSinEstado_devuelve400: exige el nuevo estado.
// cambiarDisponibilidad_estadoNulo_devuelve400: rechaza un estado nulo.
// cambiarDisponibilidad_campoNoPermitido_devuelve400: no permite cambiar otros datos del producto.
// cambiarDisponibilidad_idProductoNoValido_devuelve400: informa de un identificador incorrecto.
// cambiarDisponibilidad_productoAjeno_devuelve404: no revela ni modifica productos ajenos.
// cambiarDisponibilidad_productoInexistente_devuelve404: informa que el producto no existe.

// Autorización
// unVendedorAutenticadoPuedeCambiarLaDisponibilidadDeSuProducto: permite al propietario operar.
// unAdministradorNoPuedeUsarLaOperacionDeVendedor: limita la operación al rol vendedor.
// unUsuarioSinSesionNoPuedeCambiarLaDisponibilidad: exige una sesión válida.
// unVendedorBloqueadoNoPuedeCambiarLaDisponibilidad: deniega sesiones de vendedores bloqueados.

// Persistencia y catálogo
// cambiarDisponibilidad_desactivaProductoEnMongo: verifica una vez la persistencia del estado desactivado.
// catalogoProductoInactivo_noLoIncluyeParaCliente: oculta inactivos a todos los clientes, tanto estándar como premium.
// catalogoProductoReactivadoConStock_apareceSiElClienteTieneAcceso: vuelve a mostrarlo si cumple acceso.
// catalogoProductoReactivadoSinStock_sigueOculto: el stock cero continúa excluyéndolo.

```
## Parte 2 RED: Tests ejecutables

```java
package esibuy.TDD;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import esibuy.exception.RecursoNoEncontradoException;
import esibuy.identidad.model.Cliente;
import esibuy.identidad.model.EstadoUsuario;
import esibuy.identidad.model.RolUsuario;
import esibuy.identidad.model.Sesion;
import esibuy.identidad.model.TipoCliente;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.ClienteRepository;
import esibuy.identidad.repository.UsuarioRepository;
import esibuy.identidad.service.SesionService;
import esibuy.tienda.dto.ProductoModificarDto;
import esibuy.tienda.model.Producto;
import esibuy.tienda.repository.CategoriaRepository;
import esibuy.tienda.repository.ProductoRepository;
import esibuy.tienda.service.ProductoService;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

/**
 * Inventario de pruebas previstas para HU-48 y tests RED ejecutables.
 */
@SpringBootTest
@AutoConfigureMockMvc
class HU48CodigoTDDTest {

    private static final String URL_CAMBIAR_DISPONIBILIDAD =
            "/api/productos/mis-productos/{id}/disponibilidad";
    private static final String TOKEN_VENDEDOR = "token-vendedor-hu48";
    private static final String TOKEN_ADMIN = "token-admin-hu48";
    private static final String TOKEN_CLIENTE = "token-cliente-hu48";
    private static final String TOKEN_VENDEDOR_BLOQUEADO = "token-vendedor-bloqueado-hu48";
    private static final String ID_VENDEDOR = "vendedor-hu48";
    private static final String ID_ADMIN = "admin-hu48";
    private static final String ID_CLIENTE = "cliente-hu48";
    private static final String ID_VENDEDOR_BLOQUEADO = "vendedor-bloqueado-hu48";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductoService productoService;

    @MockitoBean
    private SesionService sesionService;

    @MockitoBean
    private UsuarioRepository usuarioRepository;

    private final String productoId = new ObjectId().toHexString();

    @BeforeEach
    void prepararSesiones() {
        when(sesionService.buscarSesionVigente(any())).thenReturn(Optional.empty());
        sesionVigente(TOKEN_VENDEDOR, ID_VENDEDOR, RolUsuario.VENDEDOR, EstadoUsuario.ACTIVO);
        sesionVigente(TOKEN_ADMIN, ID_ADMIN, RolUsuario.ADMIN, EstadoUsuario.ACTIVO);
        sesionVigente(TOKEN_CLIENTE, ID_CLIENTE, RolUsuario.CLIENTE, EstadoUsuario.ACTIVO);
        sesionVigente(TOKEN_VENDEDOR_BLOQUEADO, ID_VENDEDOR_BLOQUEADO,
                RolUsuario.VENDEDOR, EstadoUsuario.BLOQUEADO);
    }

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

    @Test
    @DisplayName("Un vendedor puede desactivar su producto")
    void cambiarDisponibilidad_productoPropio_devuelve204() throws Exception {
        mockMvc.perform(patch(URL_CAMBIAR_DISPONIBILIDAD, productoId)
                .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_VENDEDOR))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"disponible": false}
                        """))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("El cambio de disponibilidad exige el campo disponible")
    void cambiarDisponibilidad_cuerpoSinEstado_devuelve400() throws Exception {
        mockMvc.perform(patch(URL_CAMBIAR_DISPONIBILIDAD, productoId)
                .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_VENDEDOR))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("El cambio de disponibilidad rechaza un estado nulo")
    void cambiarDisponibilidad_estadoNulo_devuelve400() throws Exception {
        mockMvc.perform(patch(URL_CAMBIAR_DISPONIBILIDAD, productoId)
                .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_VENDEDOR))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"disponible": null}
                        """))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("El cambio de disponibilidad no acepta campos ajenos a la operación")
    void cambiarDisponibilidad_campoNoPermitido_devuelve400() throws Exception {
        mockMvc.perform(patch(URL_CAMBIAR_DISPONIBILIDAD, productoId)
                .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_VENDEDOR))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"disponible": false, "nombre": "Nombre manipulado"}
                        """))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("El cambio de disponibilidad rechaza un identificador inválido")
    void cambiarDisponibilidad_idProductoNoValido_devuelve400() throws Exception {
        mockMvc.perform(patch(URL_CAMBIAR_DISPONIBILIDAD, "id-invalido")
                .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_VENDEDOR))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"disponible": false}
                        """))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("El endpoint devuelve 404 para un producto de otro vendedor")
    void cambiarDisponibilidad_productoAjeno_devuelve404() throws Exception {
        mockMvc.perform(patch(URL_CAMBIAR_DISPONIBILIDAD, productoId)
                .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_VENDEDOR))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"disponible\": false}"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("El endpoint devuelve 404 si el producto no existe")
    void cambiarDisponibilidad_productoInexistente_devuelve404() throws Exception {
        mockMvc.perform(patch(URL_CAMBIAR_DISPONIBILIDAD, new ObjectId().toHexString())
                .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_VENDEDOR))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"disponible\": false}"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Un administrador no puede cambiar disponibilidad")
    void unAdministradorNoPuedeUsarLaOperacionDeVendedor() throws Exception {
        mockMvc.perform(patch(URL_CAMBIAR_DISPONIBILIDAD, productoId)
                .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_ADMIN))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"disponible\": false}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("La operación exige una sesión")
    void unUsuarioSinSesionNoPuedeCambiarLaDisponibilidad() throws Exception {
        mockMvc.perform(patch(URL_CAMBIAR_DISPONIBILIDAD, productoId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"disponible\": false}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Un vendedor bloqueado no puede cambiar disponibilidad")
    void unVendedorBloqueadoNoPuedeCambiarLaDisponibilidad() throws Exception {
        mockMvc.perform(patch(URL_CAMBIAR_DISPONIBILIDAD, productoId)
                .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_VENDEDOR_BLOQUEADO))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"disponible\": false}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Un cliente no puede cambiar disponibilidad")
    void unClienteNoPuedeCambiarLaDisponibilidad() throws Exception {
        mockMvc.perform(patch(URL_CAMBIAR_DISPONIBILIDAD, productoId)
                .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_CLIENTE))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"disponible\": false}"))
                .andExpect(status().isForbidden());
    }
}

@ExtendWith(MockitoExtension.class)
class HU48ServicioTDDTest {

    @Mock
    private ProductoRepository productoRepository;

    @Mock
    private ClienteRepository clienteRepository;

    @Mock
    private CategoriaRepository categoriaRepository;

    @InjectMocks
    private ProductoService productoService;

    @Test
    @DisplayName("Cambiar disponibilidad de un producto propio guarda el estado")
    void cambiarDisponibilidad_productoPropio_desactivaYGuarda() {
        ObjectId vendedorId = new ObjectId();
        Producto producto = producto(vendedorId, true);
        when(productoRepository.findByIdAndVendedorId(producto.getId(), vendedorId))
                .thenReturn(Optional.of(producto));
        when(categoriaRepository.findAllById(any())).thenReturn(List.of());
        when(productoRepository.save(any(Producto.class)))
                .thenAnswer(invocacion -> invocacion.getArgument(0));

        productoService.modificarProducto(dto(producto, false), vendedorId.toHexString(),
                producto.getId().toHexString());

        ArgumentCaptor<Producto> captor = ArgumentCaptor.forClass(Producto.class);
        verify(productoRepository).save(captor.capture());
        assertThat(captor.getValue().isDisponible()).isFalse();
    }

    @Test
    @DisplayName("Solicitar el estado actual no altera los demás datos")
    void cambiarDisponibilidad_productoYaEnElEstadoSolicitado_noCambiaOtrosDatos() {
        ObjectId vendedorId = new ObjectId();
        Producto producto = producto(vendedorId, false);
        when(productoRepository.findByIdAndVendedorId(producto.getId(), vendedorId))
                .thenReturn(Optional.of(producto));
        when(categoriaRepository.findAllById(any())).thenReturn(List.of());
        when(productoRepository.save(any(Producto.class)))
                .thenAnswer(invocacion -> invocacion.getArgument(0));

        productoService.modificarProducto(dto(producto, false), vendedorId.toHexString(),
                producto.getId().toHexString());

        assertThat(producto.isDisponible()).isFalse();
        assertThat(producto.getNombre()).isEqualTo("Producto HU-48");
        assertThat(producto.getPrecio()).isEqualByComparingTo("19.99");
        assertThat(producto.getStock()).isEqualTo(4);
    }

    @Test
    @DisplayName("No se modifica ni guarda un producto de otro vendedor")
    void cambiarDisponibilidad_productoAjeno_noLoModifica() {
        ObjectId vendedorId = new ObjectId();
        Producto producto = producto(new ObjectId(), true);
        when(productoRepository.findByIdAndVendedorId(producto.getId(), vendedorId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> productoService.modificarProducto(
                dto(producto, false), vendedorId.toHexString(), producto.getId().toHexString()))
                .isInstanceOf(RecursoNoEncontradoException.class);

        verify(productoRepository, never()).save(any(Producto.class));
    }

    @Test
    @DisplayName("No se guarda un producto inexistente")
    void cambiarDisponibilidad_productoInexistente_noLoGuarda() {
        ObjectId vendedorId = new ObjectId();
        ObjectId productoId = new ObjectId();
        when(productoRepository.findByIdAndVendedorId(productoId, vendedorId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> productoService.modificarProducto(
                dto(producto(vendedorId, true), false), vendedorId.toHexString(), productoId.toHexString()))
                .isInstanceOf(RecursoNoEncontradoException.class);

        verify(productoRepository, never()).save(any(Producto.class));
    }

    @Test
    @DisplayName("Un identificador inválido se rechaza antes de consultar el repositorio")
    void cambiarDisponibilidad_idProductoNoValido_noConsultaElRepositorio() {
        ObjectId vendedorId = new ObjectId();
        Producto producto = producto(vendedorId, true);

        assertThatThrownBy(() -> productoService.modificarProducto(
                dto(producto, false), vendedorId.toHexString(), "id-invalido"))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(excepcion -> ((ResponseStatusException) excepcion).getStatusCode().value())
                .isEqualTo(400);

        verifyNoInteractions(productoRepository);
    }

    private static Producto producto(ObjectId vendedorId, boolean disponible) {
        Producto producto = new Producto();
        producto.setId(new ObjectId());
        producto.setVendedorId(vendedorId);
        producto.setNombre("Producto HU-48");
        producto.setDescripcion("Descripción");
        producto.setPrecio(new BigDecimal("19.99"));
        producto.setStock(4);
        producto.setDisponible(disponible);
        producto.setSoloPremium(false);
        producto.setCategorias(List.of());
        return producto;
    }

    private static ProductoModificarDto dto(Producto producto, boolean disponible) {
        return new ProductoModificarDto(
                producto.getNombre(),
                producto.getDescripcion(),
                producto.getPrecio().doubleValue(),
                null,
                null,
                producto.getStock(),
                disponible,
                producto.getImagen(),
                List.of(),
                producto.isSoloPremium());
    }
}

@SpringBootTest(properties = "spring.mongodb.uri=mongodb://localhost:27017/esibuy_test")
class HU48PersistenciaTDDTest {

    private static final String COLECCION_PRODUCTOS = "productos";
    private static final String COLECCION_CLIENTES = "clientes";

    @Autowired
    private ProductoService productoService;

    @Autowired
    private ProductoRepository productoRepository;

    @Autowired
    private ClienteRepository clienteRepository;

    @Autowired
    private MongoTemplate mongoTemplate;

    @BeforeEach
    void prepararColecciones() {
        mongoTemplate.dropCollection(COLECCION_PRODUCTOS);
        mongoTemplate.dropCollection(COLECCION_CLIENTES);
    }

    @AfterEach
    void limpiarColecciones() {
        mongoTemplate.dropCollection(COLECCION_PRODUCTOS);
        mongoTemplate.dropCollection(COLECCION_CLIENTES);
    }

    @Test
    @DisplayName("El cambio a no disponible queda guardado en MongoDB")
    void cambiarDisponibilidad_desactivaProductoEnMongo() {
        ObjectId vendedorId = new ObjectId();
        Producto producto = productoRepository.save(producto("Persistente", 3, true, false, vendedorId));

        productoService.modificarProducto(dto(producto, false), vendedorId.toHexString(),
                producto.getId().toHexString());

        assertThat(productoRepository.findById(producto.getId()).orElseThrow().isDisponible()).isFalse();
    }

    @Test
    @DisplayName("El catálogo oculta productos inactivos a clientes estándar y Premium")
    void catalogoProductoInactivo_noLoIncluyeParaCliente() {
        String clienteNormalId = guardarCliente(TipoCliente.NORMAL);
        String clientePremiumId = guardarCliente(TipoCliente.PREMIUM);
        productoRepository.save(producto("Inactivo", 3, false, false, new ObjectId()));

        assertThat(productoService.obtenerCatalogo(clienteNormalId)).isEmpty();
        assertThat(productoService.obtenerCatalogo(clientePremiumId)).isEmpty();
    }

    @Test
    @DisplayName("Un producto reactivado con stock aparece para un cliente Premium autorizado")
    void catalogoProductoReactivadoConStock_apareceSiElClienteTieneAcceso() {
        String clienteNormalId = guardarCliente(TipoCliente.NORMAL);
        String clientePremiumId = guardarCliente(TipoCliente.PREMIUM);
        ObjectId vendedorId = new ObjectId();
        Producto producto = productoRepository.save(producto("Exclusivo", 3, false, true, vendedorId));

        productoService.modificarProducto(dto(producto, true), vendedorId.toHexString(),
                producto.getId().toHexString());

        assertThat(productoService.obtenerCatalogo(clienteNormalId))
                .extracting(esibuy.tienda.dto.ProductoCatalogoDto::nombre)
                .doesNotContain("Exclusivo");
        assertThat(productoService.obtenerCatalogo(clientePremiumId))
                .extracting(esibuy.tienda.dto.ProductoCatalogoDto::nombre)
                .contains("Exclusivo");
    }

    @Test
    @DisplayName("Un producto reactivado sin stock permanece oculto")
    void catalogoProductoReactivadoSinStock_sigueOculto() {
        String clienteNormalId = guardarCliente(TipoCliente.NORMAL);
        ObjectId vendedorId = new ObjectId();
        Producto producto = productoRepository.save(producto("Sin stock", 0, false, false, vendedorId));

        productoService.modificarProducto(dto(producto, true), vendedorId.toHexString(),
                producto.getId().toHexString());

        assertThat(productoService.obtenerCatalogo(clienteNormalId)).isEmpty();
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

    private static Producto producto(String nombre, int stock, boolean disponible,
            boolean soloPremium, ObjectId vendedorId) {
        Producto producto = new Producto();
        producto.setNombre(nombre);
        producto.setPrecio(new BigDecimal("12.50"));
        producto.setStock(stock);
        producto.setDisponible(disponible);
        producto.setSoloPremium(soloPremium);
        producto.setVendedorId(vendedorId);
        producto.setCategorias(List.of());
        return producto;
    }

    private static ProductoModificarDto dto(Producto producto, boolean disponible) {
        return new ProductoModificarDto(
                producto.getNombre(),
                producto.getDescripcion(),
                producto.getPrecio().doubleValue(),
                null,
                null,
                producto.getStock(),
                disponible,
                producto.getImagen(),
                List.of(),
                producto.isSoloPremium());
    }
}
```

## Parte 3 GREEN: Implementacion minima

```java
// backend/src/main/java/esibuy/tienda/dto/ProductoDisponibilidadDto.java
package esibuy.tienda.dto;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.NotNull;

public record ProductoDisponibilidadDto(
        @NotNull(message = "Indica si el producto debe estar disponible") Boolean disponible) {

    @JsonAnySetter
    public void rechazarCampoNoPermitido(String nombre, Object valor) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "El campo '" + nombre + "' no se puede modificar");
    }
}

// ProductoController.java: endpoint PATCH de vendedor
@PatchMapping("/mis-productos/{id}/disponibilidad")
@ResponseStatus(HttpStatus.NO_CONTENT)
@PreAuthorize("hasRole('VENDEDOR')")
public void cambiarDisponibilidad(@PathVariable String id,
        @Valid @RequestBody ProductoDisponibilidadDto dto, Principal vendedor) {
    productoService.cambiarDisponibilidad(vendedor.getName(), id, dto.disponible());
}

// ProductoService.java: búsqueda del producto propio compartida por detalle,
// modificación y cambio de disponibilidad.
public ProductoVendedorDetalleDto obtenerDetalleVendedor(String idVendedor, String idProducto) {
    Producto producto = buscarProductoPropio(idVendedor, idProducto);
    return ProductoMapper.aDetalleVendedor(producto, obtenerNombresCategorias(producto));
}

public ProductoVendedorDetalleDto modificarProducto(
        ProductoModificarDto dto, String idVendedor, String idProducto) {
    Producto producto = buscarProductoPropio(idVendedor, idProducto);
    validarDescuentos(dto);
    Producto actualizado = productoRepository.save(ProductoMapper.actualizarDocumento(dto, producto));
    return ProductoMapper.aDetalleVendedor(actualizado, obtenerNombresCategorias(actualizado));
}

public void cambiarDisponibilidad(String idVendedor, String idProducto, boolean disponible) {
    Producto producto = buscarProductoPropio(idVendedor, idProducto);
    producto.setDisponible(disponible);
    productoRepository.save(producto);
}

private Producto buscarProductoPropio(String idVendedor, String idProducto) {
    if (!ObjectId.isValid(idProducto)) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El identificador del producto no es válido");
    }
    ObjectId vendedorObjectId = convertirObjectId(idVendedor);
    return productoRepository.findByIdAndVendedorId(new ObjectId(idProducto), vendedorObjectId)
            .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró el producto"));
}

// ConfiguracionSeguridad.java
.requestMatchers(HttpMethod.PATCH, "/api/productos/mis-productos/{id}/disponibilidad")
    .hasRole("VENDEDOR")
```

## Parte 4 REFACTOR: Mejora del codigo

Se simplificaron los tests HTTP extrayendo helpers para construir las peticiones
autenticadas y no autenticadas. 
Así se elimina la repetición de la ruta, las
cabeceras y el tipo de contenido, sin modificar los casos ni sus aserciones.

Código añadido:

```java
private ResultActions peticionConSesion(String token, String idProducto, String cuerpo) throws Exception {
    return mockMvc.perform(patch(URL_CAMBIAR_DISPONIBILIDAD, idProducto)
            .header(HttpHeaders.AUTHORIZATION, bearer(token))
            .contentType(MediaType.APPLICATION_JSON)
            .content(cuerpo));
}

private ResultActions peticionSinSesion(String idProducto, String cuerpo) throws Exception {
    return mockMvc.perform(patch(URL_CAMBIAR_DISPONIBILIDAD, idProducto)
            .contentType(MediaType.APPLICATION_JSON)
            .content(cuerpo));
}
```

### Regla adicional: disponibilidad condicionada al stock

Al modificar el producto, el modelo lo desactiva cuando el stock llega a cero.
La activación devuelve HTTP 400 si no hay unidades disponibles. La consulta del
panel del vendedor muestra como no disponibles los registros antiguos que aún
tuvieran `disponible=true` con stock cero, sin modificarlos ni guardarlos (las
consultas GET no escriben). Al reponer stock, el producto permanece
desactivado hasta que el vendedor lo active.

Tests añadidos a `HU-48_CódigoTDD.java`:

```java
@Test
@DisplayName("No se puede activar un producto sin stock")
void cambiarDisponibilidad_productoSinStock_noSeActiva() {
    ObjectId vendedorId = new ObjectId();
    Producto producto = producto(vendedorId, false);
    producto.setStock(0);
    when(productoRepository.findByIdAndVendedorId(producto.getId(), vendedorId))
            .thenReturn(Optional.of(producto));

    assertThatThrownBy(() -> productoService.cambiarDisponibilidad(
            vendedorId.toHexString(), producto.getId().toHexString(), true))
            .isInstanceOf(ResponseStatusException.class)
            .extracting(excepcion -> ((ResponseStatusException) excepcion).getStatusCode().value())
            .isEqualTo(400);

    assertThat(producto.isDisponible()).isFalse();
    verify(productoRepository, never()).save(any(Producto.class));
}

@Test
@DisplayName("Al llegar el stock a cero el producto queda desactivado")
void producto_stockLlegaACero_seDesactiva() {
    Producto producto = producto(new ObjectId(), true);

    producto.setStock(0);

    assertThat(producto.isDisponible()).isFalse();
}

@Test
@DisplayName("El listado muestra como no disponibles los registros antiguos sin stock sin modificarlos")
void obtenerProductosPorVendedor_datosAntiguosSinStock_muestraNoDisponibleSinGuardar() {
    ObjectId vendedorId = new ObjectId();
    Producto producto = producto(vendedorId, true);
    producto.setStock(0);
    ReflectionTestUtils.setField(producto, "disponible", true);
    when(productoRepository.findByVendedorId(vendedorId)).thenReturn(List.of(producto));

    List<esibuy.tienda.dto.ProductoResumenDto> productos =
            productoService.obtenerProductosPorVendedor(vendedorId.toHexString());

    assertThat(productos).singleElement()
            .extracting(esibuy.tienda.dto.ProductoResumenDto::disponible)
            .isEqualTo(false);
    // Una consulta GET no escribe: el documento antiguo se queda como estaba.
    assertThat(producto.isDisponible()).isTrue();
    verify(productoRepository, never()).save(any(Producto.class));
}
```