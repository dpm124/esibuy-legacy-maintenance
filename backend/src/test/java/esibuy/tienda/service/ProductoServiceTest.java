package esibuy.tienda.service;

import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doThrow;

import esibuy.tienda.dto.ProductoCrearDto;
import esibuy.tienda.dto.ProductoModificarDto;
import esibuy.tienda.dto.ProductoCatalogoDto;
import esibuy.tienda.dto.ProductoRespuestaDto;
import esibuy.tienda.dto.ProductoResumenDto;
import esibuy.tienda.dto.ResumenValoracionDto;
import esibuy.identidad.model.Cliente;
import esibuy.identidad.model.TipoCliente;
import esibuy.identidad.repository.ClienteRepository;
import esibuy.tienda.model.Categoria;
import esibuy.tienda.model.Producto;
import esibuy.tienda.repository.CategoriaRepository;
import esibuy.tienda.repository.ProductoRepository;
import esibuy.tienda.repository.ValoracionResumenRepository;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class ProductoServiceTest {

    @Mock
    private ProductoRepository productoRepository;

    @Mock
    private ClienteRepository clienteRepository;

    @Mock
    private CategoriaRepository categoriaRepository;

    @Mock
    private ImagenProductoService imagenProductoService;

    @Mock
    private ValoracionResumenRepository valoracionResumenRepository;

    @Mock
    private AlertaProductoNuevoService alertaProductoNuevoService;

    @Mock
    private MongoTemplate mongoTemplate;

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

        ProductoRespuestaDto respuesta = crearConImagen(dto, vendedorId.toHexString());

        ArgumentCaptor<Producto> captor = ArgumentCaptor.forClass(Producto.class);
        verify(productoRepository).save(captor.capture());
        assertThat(captor.getValue().getVendedorId()).isEqualTo(vendedorId);
        assertThat(captor.getValue().getNombre()).isEqualTo("Auriculares Bluetooth");
        assertThat(captor.getValue().isSoloPremium()).isFalse();
        assertThat(respuesta.nombre()).isEqualTo("Auriculares Bluetooth");
    }

        @Test
    @DisplayName("Crear un producto avisa a los clientes interesados con el producto ya guardado")
    void crearProducto_datosValidos_generaAlertasDelProductoGuardado() {
        ProductoCrearDto dto = new ProductoCrearDto("Auriculares Bluetooth", "Inalámbricos",
                49.99, null, null, 50, true, null, List.of(new ObjectId().toHexString()));
        Producto productoGuardado = new Producto();
        productoGuardado.setId(new ObjectId());
        productoGuardado.setNombre("Auriculares Bluetooth");
        when(productoRepository.save(any(Producto.class))).thenReturn(productoGuardado);

        crearConImagen(dto, new ObjectId().toHexString());

        verify(alertaProductoNuevoService).generarAlertas(productoGuardado);
    }

    @Test
    @DisplayName("Si falla la generación de alertas el producto se crea igualmente y su imagen se conserva")
    void crearProducto_fallaLaGeneracionDeAlertas_creaElProductoIgualmente() throws IOException {
        ProductoCrearDto dto = new ProductoCrearDto("Auriculares Bluetooth", "Inalámbricos",
                49.99, null, null, 50, true, null, List.of(new ObjectId().toHexString()));
        Producto productoGuardado = new Producto();
        productoGuardado.setId(new ObjectId());
        productoGuardado.setNombre("Auriculares Bluetooth");
        when(productoRepository.save(any(Producto.class))).thenReturn(productoGuardado);
        doThrow(new IllegalStateException("MongoDB no responde"))
                .when(alertaProductoNuevoService).generarAlertas(productoGuardado);

        ProductoRespuestaDto respuesta = crearConImagen(dto, new ObjectId().toHexString());

        assertThat(respuesta.nombre()).isEqualTo("Auriculares Bluetooth");
        verify(imagenProductoService, never()).eliminarImagen(any());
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

        crearConImagen(dto, new ObjectId().toHexString());

        ArgumentCaptor<Producto> captor = ArgumentCaptor.forClass(Producto.class);
        verify(productoRepository).save(captor.capture());
        assertThat(captor.getValue().isSoloPremium()).isTrue();
    }

    /**
     * Qué: Comprueba que el cliente normal también recibe productos exclusivos Premium.
     * Para qué: Permitir descubrirlos y mostrar una invitación a hacerse Premium.
     * Cómo: Simula un perfil NORMAL y verifica la consulta y la marca de acceso requerida.
     */
    @Test
    @DisplayName("El catálogo normal pagina en MongoDB, muestra exclusivos marcados como Premium y devuelve metadatos")
    void obtenerCatalogo_clienteNormal_muestraExclusivosConAccesoPremiumRequerido() {
        String idCliente = new ObjectId().toHexString();
        Cliente cliente = new Cliente();
        cliente.setTipoCliente(TipoCliente.NORMAL);
        Producto producto = productoCatalogo("Producto exclusivo", true);
        when(clienteRepository.findByUsuarioId(idCliente)).thenReturn(Optional.of(cliente));
        when(mongoTemplate.count(any(Query.class), eq(Producto.class))).thenReturn(25L);
        when(mongoTemplate.find(any(Query.class), eq(Producto.class))).thenReturn(List.of(producto));
        when(categoriaRepository.findAllById(any())).thenReturn(List.of());
        when(valoracionResumenRepository.resumenDeProductos(List.of(producto.getId())))
                .thenReturn(Map.of(producto.getId(), new ResumenValoracionDto(4.6, 5)));

        Page<ProductoCatalogoDto> resultado = productoService.obtenerCatalogo(
                idCliente, PageRequest.of(1, 12));

        assertThat(resultado.getContent()).containsExactly(new ProductoCatalogoDto(
                producto.getId().toHexString(),
                "Producto exclusivo",
                producto.getPrecio(),
                producto.getImagen(),
                List.of(),
                true,
                true,
                4.6));
        assertThat(resultado.getTotalElements()).isEqualTo(25L);
        assertThat(resultado.getTotalPages()).isEqualTo(3);
        assertThat(resultado.getNumber()).isEqualTo(1);
        assertThat(resultado.getSize()).isEqualTo(12);

        ArgumentCaptor<Query> queryCaptor = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).find(queryCaptor.capture(), eq(Producto.class));
        assertThat(queryCaptor.getValue().getSkip()).isEqualTo(12L);
        assertThat(queryCaptor.getValue().getLimit()).isEqualTo(12);
        String jsonConsulta = queryCaptor.getValue().getQueryObject().toJson();
        assertThat(jsonConsulta).contains("\"disponible\": true");
        assertThat(jsonConsulta).contains("\"stock\"");
        verifyNoInteractions(productoRepository);
    }

    @Test
    @DisplayName("El catálogo Premium incluye productos exclusivos sin bloqueo y respeta la paginación")
    void obtenerCatalogo_clientePremium_solicitaTodosLosProductosDisponibles() {
        String idCliente = new ObjectId().toHexString();
        Cliente cliente = new Cliente();
        cliente.setTipoCliente(TipoCliente.PREMIUM);
        Producto producto = productoCatalogo("Producto exclusivo", true);
        when(clienteRepository.findByUsuarioId(idCliente)).thenReturn(Optional.of(cliente));
        when(mongoTemplate.count(any(Query.class), eq(Producto.class))).thenReturn(1L);
        when(mongoTemplate.find(any(Query.class), eq(Producto.class))).thenReturn(List.of(producto));
        when(categoriaRepository.findAllById(any())).thenReturn(List.of());
        when(valoracionResumenRepository.resumenDeProductos(List.of(producto.getId()))).thenReturn(Map.of());

        List<ProductoCatalogoDto> resultado = productoService.obtenerCatalogo(idCliente);

        assertThat(resultado).extracting(ProductoCatalogoDto::nombre).containsExactly("Producto exclusivo");
        assertThat(resultado).allSatisfy(elemento -> assertThat(elemento.requierePremium()).isFalse());
        verify(mongoTemplate).count(any(Query.class), eq(Producto.class));
        verify(mongoTemplate).find(any(Query.class), eq(Producto.class));
    }

    @Test
    @DisplayName("Si el conteo en MongoDB es 0, devuelve página vacía sin lanzar find ni consultas auxiliares")
    void obtenerCatalogo_sinProductosDisponibles_devuelvePaginaVacia() {
        String idCliente = new ObjectId().toHexString();
        Cliente cliente = new Cliente();
        cliente.setTipoCliente(TipoCliente.NORMAL);
        when(clienteRepository.findByUsuarioId(idCliente)).thenReturn(Optional.of(cliente));
        when(mongoTemplate.count(any(Query.class), eq(Producto.class))).thenReturn(0L);

        Page<ProductoCatalogoDto> resultado = productoService.obtenerCatalogo(idCliente, PageRequest.of(0, 12));

        assertThat(resultado.getContent()).isEmpty();
        assertThat(resultado.getTotalElements()).isZero();
        assertThat(resultado.getTotalPages()).isZero();
        verify(mongoTemplate, never()).find(any(Query.class), eq(Producto.class));
        verifyNoInteractions(categoriaRepository, valoracionResumenRepository);
    }

    @Test
    @DisplayName("normalizarPaginacion acota tamaños excesivos y descarta campos de orden no permitidos")
    void normalizarPaginacion_acotaTamanoYFiltraOrdenInseguro() {
        Pageable excesiva = PageRequest.of(0, 5000, Sort.by("stock"));
        Pageable normalizada = ProductoService.normalizarPaginacion(excesiva);

        assertThat(normalizada.getPageSize()).isEqualTo(ProductoService.TAMANO_PAGINA_MAXIMO);
        assertThat(normalizada.getSort().getOrderFor("stock")).isNull();
        assertThat(normalizada.getSort().getOrderFor("_id")).isNotNull();

        Pageable porDefecto = ProductoService.normalizarPaginacion(null);
        assertThat(porDefecto.getPageNumber()).isZero();
        assertThat(porDefecto.getPageSize()).isEqualTo(ProductoService.TAMANO_PAGINA_DEFECTO);

        Pageable permitida = ProductoService.normalizarPaginacion(PageRequest.of(2, 20, Sort.by("precio")));
        assertThat(permitida.getSort().getOrderFor("precio")).isNotNull();
        assertThat(permitida.getSort().getOrderFor("_id")).isNotNull();
    }

    @Test
    @DisplayName("Un cliente normal puede ver el detalle exclusivo y conoce que requiere Premium")
    void obtenerDetalleCatalogo_clienteNormal_productoExclusivo_devuelveDetalleConRequisitoPremium() {
        String idCliente = new ObjectId().toHexString();
        ObjectId idProducto = new ObjectId();
        Cliente cliente = new Cliente();
        cliente.setTipoCliente(TipoCliente.NORMAL);
        Producto producto = productoCatalogo("Producto exclusivo", true);
        producto.setId(idProducto);
        producto.setDescripcion("Descripción Premium");
        producto.setStock(4);
        producto.setDisponible(true);
        when(clienteRepository.findByUsuarioId(idCliente)).thenReturn(Optional.of(cliente));
        when(productoRepository.findById(idProducto)).thenReturn(Optional.of(producto));
        when(categoriaRepository.findAllById(any())).thenReturn(List.of());

        var detalle = productoService.obtenerDetalleCatalogo(idCliente, idProducto.toHexString());

        assertThat(detalle.nombre()).isEqualTo("Producto exclusivo");
        assertThat(detalle.requierePremium()).isTrue();
        verify(productoRepository, never()).save(any(Producto.class));
    }

    /**
     * Qué: Comprueba el comportamiento cuando falta el perfil del cliente.
     * Para qué: No permitir consultar el catálogo sin una cuenta de cliente válida.
     * Cómo: Simula un perfil inexistente y verifica la excepción y que no se consulta producto alguno.
     */
    @Test
    @DisplayName("No se obtiene catálogo si el usuario no tiene perfil de cliente")
    void obtenerCatalogo_sinPerfilCliente_lanzaRecursoNoEncontrado() {
        String idCliente = new ObjectId().toHexString();
        when(clienteRepository.findByUsuarioId(idCliente)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productoService.obtenerCatalogo(idCliente))
                .isInstanceOf(esibuy.exception.RecursoNoEncontradoException.class);
        verifyNoInteractions(productoRepository);
    }

    @Test
    @DisplayName("El vendedor obtiene el detalle del producto propio con stock, estado y categorías")
    void obtenerDetalleVendedor_productoPropio_devuelveDetalleDeGestion() {
        ObjectId idVendedor = new ObjectId();
        ObjectId idProducto = new ObjectId();
        ObjectId idCategoria = new ObjectId();
        Producto producto = new Producto();
        producto.setId(idProducto);
        producto.setVendedorId(idVendedor);
        producto.setNombre("Teclado mecánico");
        producto.setDescripcion("Teclado compacto");
        producto.setPrecio(new BigDecimal("79.90"));
        producto.setImagen("/imagenes/productos/teclado-mecanico.jpg");
        producto.setCategorias(List.of(idCategoria));
        producto.setStock(7);
        producto.setDisponible(false);
        producto.setDescuento(new BigDecimal("10.00"));
        producto.setDescuentoPremium(new BigDecimal("15.00"));
        producto.setFechaCreacion(Instant.parse("2026-10-22T12:00:00Z"));
        when(productoRepository.findByIdAndVendedorId(idProducto, idVendedor))
                .thenReturn(Optional.of(producto));
        Categoria categoria = mock(Categoria.class);
        when(categoria.getId()).thenReturn(idCategoria.toHexString());
        when(categoria.getNombre()).thenReturn("Informática");
        when(categoriaRepository.findAllById(List.of(idCategoria.toHexString())))
                .thenReturn(List.of(categoria));

        var resultado = productoService.obtenerDetalleVendedor(
                idVendedor.toHexString(), idProducto.toHexString());

        assertThat(resultado.id()).isEqualTo(idProducto.toHexString());
        assertThat(resultado.nombre()).isEqualTo("Teclado mecánico");
        assertThat(resultado.descripcion()).isEqualTo("Teclado compacto");
        assertThat(resultado.precio()).isEqualByComparingTo("79.90");
        assertThat(resultado.imagen()).isEqualTo("/imagenes/productos/teclado-mecanico.jpg");
        assertThat(resultado.categorias()).containsExactly("Informática");
        assertThat(resultado.stock()).isEqualTo(7);
        assertThat(resultado.disponible()).isFalse();
        assertThat(resultado.idsCategorias()).containsExactly(idCategoria.toHexString());
        assertThat(resultado.soloPremium()).isFalse();
        assertThat(resultado.descuento()).isEqualByComparingTo("10.00");
        assertThat(resultado.descuentoPremium()).isEqualByComparingTo("15.00");
        assertThat(resultado.fechaCreacion()).isEqualTo(Instant.parse("2026-10-22T12:00:00Z"));
        verify(productoRepository, never()).save(any(Producto.class));
    }

    @Test
    @DisplayName("Consultar el detalle de un producto agotado no modifica ni persiste el producto")
    void obtenerDetalleVendedor_productoAgotado_noModificaNiGuarda() {
        ObjectId idVendedor = new ObjectId();
        ObjectId idProducto = new ObjectId();
        Producto producto = new Producto();
        producto.setId(idProducto);
        producto.setVendedorId(idVendedor);
        producto.setNombre("Teclado");
        producto.setPrecio(new BigDecimal("49.99"));
        ReflectionTestUtils.setField(producto, "stock", 0);
        ReflectionTestUtils.setField(producto, "disponible", true);
        when(productoRepository.findByIdAndVendedorId(idProducto, idVendedor))
                .thenReturn(Optional.of(producto));

        var resultado = productoService.obtenerDetalleVendedor(
                idVendedor.toHexString(), idProducto.toHexString());

        assertThat(resultado.disponible()).isFalse();
        assertThat(producto.isDisponible()).isTrue();
        verify(productoRepository, never()).save(any(Producto.class));
    }

    @Test
    @DisplayName("Un vendedor no puede consultar un producto de otro vendedor")
    void obtenerDetalleVendedor_productoAjeno_lanzaRecursoNoEncontrado() {
        ObjectId idVendedor = new ObjectId();
        ObjectId idProductoAjeno = new ObjectId();
        when(productoRepository.findByIdAndVendedorId(idProductoAjeno, idVendedor))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> productoService.obtenerDetalleVendedor(
                idVendedor.toHexString(), idProductoAjeno.toHexString()))
                .isInstanceOf(esibuy.exception.RecursoNoEncontradoException.class);
        verify(productoRepository).findByIdAndVendedorId(idProductoAjeno, idVendedor);
        verifyNoInteractions(categoriaRepository);
    }

    @Test
    @DisplayName("Un identificador de producto no válido se rechaza antes de consultar MongoDB")
    void obtenerDetalleVendedor_idProductoNoValido_devuelveBadRequest() {
        assertThatThrownBy(() -> productoService.obtenerDetalleVendedor(
                new ObjectId().toHexString(), "id-invalido"))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        excepcion -> assertThat(excepcion.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        verifyNoInteractions(productoRepository, categoriaRepository);
    }

    @Test
    @DisplayName("El vendedor puede modificar su producto sin cambiar propietario ni fecha de creación")
    void modificarProducto_productoPropio_actualizaYConservaDatosDePropiedad() {
        ObjectId idVendedor = new ObjectId();
        ObjectId idProducto = new ObjectId();
        ObjectId idCategoria = new ObjectId();
        var fechaCreacion = java.time.Instant.parse("2026-01-01T10:00:00Z");
        Producto producto = new Producto();
        producto.setId(idProducto);
        producto.setVendedorId(idVendedor);
        producto.setFechaCreacion(fechaCreacion);
        producto.setNombre("Nombre anterior");
        producto.setPrecio(new BigDecimal("10.00"));
        producto.setStock(8);
        producto.setDisponible(true);
        producto.setCategorias(List.of(idCategoria));
        ProductoModificarDto dto = new ProductoModificarDto("Nombre actualizado", "Descripción",
                25.5, 5.0, 10.0, 12, false, "/imagenes/productos/nuevo.jpg",
                List.of(idCategoria.toHexString()), true);
        when(productoRepository.findByIdAndVendedorId(idProducto, idVendedor))
                .thenReturn(Optional.of(producto));
        when(productoRepository.save(any(Producto.class)))
                .thenAnswer(invocacion -> invocacion.getArgument(0));
        when(categoriaRepository.findAllById(List.of(idCategoria.toHexString())))
                .thenReturn(List.of(new Categoria("Informática", "Productos tecnológicos")));

        var resultado = productoService.modificarProducto(
                dto, idVendedor.toHexString(), idProducto.toHexString());

        assertThat(resultado.nombre()).isEqualTo("Nombre actualizado");
        assertThat(resultado.precio()).isEqualByComparingTo("25.5");
        assertThat(resultado.stock()).isEqualTo(12);
        assertThat(resultado.disponible()).isFalse();
        assertThat(resultado.soloPremium()).isTrue();
        assertThat(producto.isSoloPremium()).isTrue();
        assertThat(producto.getVendedorId()).isEqualTo(idVendedor);
        assertThat(producto.getFechaCreacion()).isEqualTo(fechaCreacion);
        verify(productoRepository).findByIdAndVendedorId(idProducto, idVendedor);
        verify(productoRepository).save(producto);
    }

    @Test
    @DisplayName("Al guardar un producto sin stock se fuerza su desactivación")
    void modificarProducto_stockCero_guardaProductoDesactivado() {
        ObjectId idVendedor = new ObjectId();
        ObjectId idProducto = new ObjectId();
        String idCategoria = new ObjectId().toHexString();
        Producto producto = new Producto();
        producto.setId(idProducto);
        producto.setVendedorId(idVendedor);
        producto.setStock(5);
        producto.setDisponible(true);
        producto.setCategorias(List.of(new ObjectId(idCategoria)));
        ProductoModificarDto dto = new ProductoModificarDto("Producto", null,
                10.0, null, null, 0, true, null, List.of(idCategoria), false);
        when(productoRepository.findByIdAndVendedorId(idProducto, idVendedor))
                .thenReturn(Optional.of(producto));
        when(productoRepository.save(any(Producto.class)))
                .thenAnswer(invocacion -> invocacion.getArgument(0));
        when(categoriaRepository.findAllById(List.of(idCategoria)))
                .thenReturn(List.of(new Categoria("Hogar", "Productos para el hogar")));

        var resultado = productoService.modificarProducto(
                dto, idVendedor.toHexString(), idProducto.toHexString());

        assertThat(resultado.stock()).isZero();
        assertThat(resultado.disponible()).isFalse();
        assertThat(producto.isDisponible()).isFalse();
        verify(productoRepository).save(producto);
    }

    @Test
    @DisplayName("El vendedor no puede modificar un producto ajeno")
    void modificarProducto_productoAjeno_lanzaRecursoNoEncontrado() {
        ObjectId idVendedor = new ObjectId();
        ObjectId idProductoAjeno = new ObjectId();
        ProductoModificarDto dto = new ProductoModificarDto("Producto", null,
                10.0, null, null, 1, true, null, List.of(new ObjectId().toHexString()), false);
        when(productoRepository.findByIdAndVendedorId(idProductoAjeno, idVendedor))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> productoService.modificarProducto(
                dto, idVendedor.toHexString(), idProductoAjeno.toHexString()))
                .isInstanceOf(esibuy.exception.RecursoNoEncontradoException.class);
        verify(productoRepository).findByIdAndVendedorId(idProductoAjeno, idVendedor);
        verifyNoInteractions(categoriaRepository);
    }

    @Test
    @DisplayName("Un identificador inválido de producto se rechaza antes de consultar MongoDB")
    void modificarProducto_idProductoNoValido_devuelveBadRequest() {
        ProductoModificarDto dto = new ProductoModificarDto("Producto", null,
                10.0, null, null, 1, true, null, List.of(new ObjectId().toHexString()), false);

        assertThatThrownBy(() -> productoService.modificarProducto(
                dto, new ObjectId().toHexString(), "id-invalido"))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        excepcion -> assertThat(excepcion.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        verifyNoInteractions(productoRepository, categoriaRepository);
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

        crearConImagen(dto, vendedorId.toHexString());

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

        crearConImagen(dto, vendedorId.toHexString());

        ArgumentCaptor<Producto> captor = ArgumentCaptor.forClass(Producto.class);
        verify(productoRepository).save(captor.capture());
        assertThat(captor.getValue().isDisponible()).isTrue();
    }

    // ---- Casos procedentes del test que ya había en release (adaptados al nuevo
    // servicio) ----

    @Test
    @DisplayName("Crear un producto recorta el nombre y guarda descuentos, categorías y fecha de creación")
    void crearProducto_nombreConEspacios_normalizaYAsignaCampos() {
        ObjectId vendedorId = new ObjectId();
        ObjectId categoriaId = new ObjectId();
        ProductoCrearDto dto = new ProductoCrearDto(" Teclado ", null,
                49.99, 10.0, null, null, true, null, List.of(categoriaId.toHexString()));
        when(productoRepository.save(any(Producto.class)))
                .thenAnswer(invocacion -> invocacion.getArgument(0));

        ProductoRespuestaDto respuesta = crearConImagen(dto, vendedorId.toHexString());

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
    @DisplayName("Una suma de descuentos superior al 100 % se rechaza con 400 al modificar")
    void modificarProducto_sumaDeDescuentosSuperiorACien_devuelveBadRequest() {
        ObjectId idVendedor = new ObjectId();
        ObjectId idProducto = new ObjectId();
        Producto producto = new Producto();
        producto.setId(idProducto);
        producto.setVendedorId(idVendedor);
        ProductoModificarDto dto = new ProductoModificarDto("Producto", null,
                10.0, 80.0, 30.0, 1, true, null,
                List.of(new ObjectId().toHexString()), false);
        when(productoRepository.findByIdAndVendedorId(idProducto, idVendedor))
                .thenReturn(Optional.of(producto));

        assertThatThrownBy(() -> productoService.modificarProducto(
                dto, idVendedor.toHexString(), idProducto.toHexString()))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        excepcion -> assertThat(excepcion.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        verify(productoRepository, never()).save(any(Producto.class));
    }

    @Test
    @DisplayName("Un descuento Premium menor que el estándar es válido porque se acumulan")
    void modificarProducto_premiumMenorQueEstandar_seAcepta() {
        ObjectId idVendedor = new ObjectId();
        ObjectId idProducto = new ObjectId();
        Producto producto = new Producto();
        producto.setId(idProducto);
        producto.setVendedorId(idVendedor);
        producto.setStock(5);
        producto.setCategorias(List.of());
        ProductoModificarDto dto = new ProductoModificarDto("Producto", null,
                10.0, 20.0, 5.0, 1, true, null,
                List.of(new ObjectId().toHexString()), false);
        when(productoRepository.findByIdAndVendedorId(idProducto, idVendedor))
                .thenReturn(Optional.of(producto));
        when(productoRepository.save(any(Producto.class)))
                .thenAnswer(invocacion -> invocacion.getArgument(0));

        var resultado = productoService.modificarProducto(
                dto, idVendedor.toHexString(), idProducto.toHexString());

        assertThat(resultado.descuento()).isEqualByComparingTo("20");
        assertThat(resultado.descuentoPremium()).isEqualByComparingTo("5");
    }

    @Test
    @DisplayName("Una suma de descuentos superior al 100 % se rechaza con 400 y no se guarda")
    void crearProducto_sumaDeDescuentosSuperiorACien_devuelve400() {
        ProductoCrearDto dto = new ProductoCrearDto("Teclado", null,
                1.0, 80.0, 30.0, 0, true, null, List.of(new ObjectId().toHexString()));
        String vendedorId = new ObjectId().toHexString();

        assertThatThrownBy(() -> crearSinPrepararImagen(dto, vendedorId))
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

        crearConImagen(dto, new ObjectId().toHexString());

        ArgumentCaptor<Producto> captor = ArgumentCaptor.forClass(Producto.class);
        verify(productoRepository).save(captor.capture());
        assertThat(captor.getValue().getDescuento()).isEqualByComparingTo("60");
        assertThat(captor.getValue().getDescuentoPremium()).isEqualByComparingTo("40");
    }

    // ---- Cobertura de código que ya existía en release y no tenía test ----

    @Test
    @DisplayName("Normaliza descripcion y categorias, y asigna la imagen procesada")
    void crearProducto_opcionalesEnBlancoYCategoriasRepetidas_losNormaliza() {
        ObjectId categoriaId = new ObjectId();
        ProductoCrearDto dto = new ProductoCrearDto("Teclado", "   ",
                49.99, null, null, 5, true, "  ",
                List.of(categoriaId.toHexString(), categoriaId.toHexString()));
        when(productoRepository.save(any(Producto.class)))
                .thenAnswer(invocacion -> invocacion.getArgument(0));

        crearConImagen(dto, new ObjectId().toHexString());

        ArgumentCaptor<Producto> captor = ArgumentCaptor.forClass(Producto.class);
        verify(productoRepository).save(captor.capture());
        assertThat(captor.getValue().getDescripcion()).isNull();
        assertThat(captor.getValue().getImagen()).isEqualTo(RUTA_IMAGEN_PRUEBA);
        assertThat(captor.getValue().getCategorias()).containsExactly(categoriaId);
    }

    @Test
    @DisplayName("Un id de vendedor no válido se rechaza sin llegar al repositorio")
    void crearProducto_idVendedorNoValido_lanzaIllegalArgument() {
        ProductoCrearDto dto = new ProductoCrearDto("Teclado", null,
                49.99, null, null, 5, true, null, List.of(new ObjectId().toHexString()));

        assertThatThrownBy(() -> crearSinPrepararImagen(dto, "no-es-un-id"))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(productoRepository);
    }

    @Test
    @DisplayName("Los productos de un vendedor se devuelven como resumen")
    void obtenerProductosPorVendedor_devuelveResumenes() {
        ObjectId vendedorId = new ObjectId();
        Producto producto = new Producto();
        producto.setId(new ObjectId());
        producto.setNombre("Teclado");
        producto.setPrecio(new BigDecimal("49.99"));
        producto.setStock(5);
        producto.setDisponible(true);
        producto.setImagen("teclado.png");
        when(productoRepository.findByVendedorId(vendedorId)).thenReturn(List.of(producto));

        List<ProductoResumenDto> resultado = productoService
                .obtenerProductosPorVendedor(vendedorId.toHexString());

        assertThat(resultado).containsExactly(new ProductoResumenDto(
                producto.getId().toHexString(), "Teclado", new BigDecimal("49.99"),
                5, true, "teclado.png"));
        verify(productoRepository, never()).save(any(Producto.class));
    }

    @Test
    @DisplayName("Listar productos agotados no modifica ni persiste los documentos")
    void obtenerProductosPorVendedor_productoAgotado_noModificaNiGuarda() {
        ObjectId vendedorId = new ObjectId();
        Producto producto = new Producto();
        producto.setId(new ObjectId());
        producto.setNombre("Teclado");
        producto.setPrecio(new BigDecimal("49.99"));
        ReflectionTestUtils.setField(producto, "stock", 0);
        ReflectionTestUtils.setField(producto, "disponible", true);
        when(productoRepository.findByVendedorId(vendedorId)).thenReturn(List.of(producto));

        List<ProductoResumenDto> resultado = productoService
                .obtenerProductosPorVendedor(vendedorId.toHexString());

        assertThat(resultado).singleElement().satisfies(resumen ->
                assertThat(resumen.disponible()).isFalse());
        assertThat(producto.isDisponible()).isTrue();
        verify(productoRepository, never()).save(any(Producto.class));
    }

    @Test
    @DisplayName("Listar con un id de vendedor no válido se rechaza sin llegar al repositorio")
    void obtenerProductosPorVendedor_idNoValido_lanzaIllegalArgument() {
        assertThatThrownBy(() -> productoService.obtenerProductosPorVendedor("no-es-un-id"))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(productoRepository);
    }

    /**
     * Qué: Construye un producto de ejemplo para las pruebas del catálogo.
     * Para qué: Reutilizar datos de prueba en los casos normal y Premium.
     * Cómo: Inicializa los campos que se copian al DTO y la marca de exclusividad.
     */
    private static Producto productoCatalogo(String nombre, boolean soloPremium) {
        Producto producto = new Producto();
        producto.setId(new ObjectId());
        producto.setNombre(nombre);
        producto.setPrecio(new BigDecimal("29.99"));
        producto.setImagen("/imagenes/productos/producto.jpg");
        producto.setSoloPremium(soloPremium);
        producto.setCategorias(List.of(new ObjectId()));
        return producto;
    }

    private static final String RUTA_IMAGEN_PRUEBA =
            "/api/imagenes/productos/00000000-0000-4000-8000-000000000000.png";

    private static MockMultipartFile imagenDePrueba() {
        return new MockMultipartFile(
                "imagen", "producto.png", "image/png", new byte[] {1, 2, 3});
    }

    private ProductoRespuestaDto crearConImagen(ProductoCrearDto dto, String vendedorId) {
        when(imagenProductoService.guardarImagen(any(MultipartFile.class)))
                .thenReturn(RUTA_IMAGEN_PRUEBA);
        return productoService.crearProducto(dto, vendedorId, imagenDePrueba());
    }

    private ProductoRespuestaDto crearSinPrepararImagen(ProductoCrearDto dto, String vendedorId) {
        return productoService.crearProducto(dto, vendedorId, imagenDePrueba());
    }

    @Test
    @DisplayName("Al modificar, si el descuento estándar y el Premium suman más del 100 % se rechaza con 400")
    void modificarProducto_descuentosSumanMasDe100_devuelveBadRequest() {
        ObjectId idVendedor = new ObjectId();
        ObjectId idProducto = new ObjectId();
        Producto producto = new Producto();
        producto.setId(idProducto);
        producto.setVendedorId(idVendedor);
        ProductoModificarDto dto = new ProductoModificarDto("Producto", null,
                10.0, 60.0, 50.0, 1, true, null,
                List.of(new ObjectId().toHexString()), false);
        when(productoRepository.findByIdAndVendedorId(idProducto, idVendedor))
                .thenReturn(Optional.of(producto));

        assertThatThrownBy(() -> productoService.modificarProducto(
                dto, idVendedor.toHexString(), idProducto.toHexString()))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        excepcion -> assertThat(excepcion.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        verify(productoRepository).findByIdAndVendedorId(idProducto, idVendedor);
        verifyNoInteractions(categoriaRepository);
    }

    @Test
    @DisplayName("Si el descuento estándar y el Premium suman más del 100 % se rechaza con 400 y no se guarda")
    void crearProducto_descuentosSumanMasDe100_devuelve400() {
        ProductoCrearDto dto = new ProductoCrearDto("Teclado", null,
                1.0, 60.0, 50.0, 0, true, null, List.of(new ObjectId().toHexString()));
        String vendedorId = new ObjectId().toHexString();

        assertThatThrownBy(() -> crearSinPrepararImagen(dto, vendedorId))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        excepcion -> assertThat(excepcion.getStatusCode())
                                .isEqualTo(HttpStatus.BAD_REQUEST));
        verifyNoInteractions(productoRepository);
    }

    @Test
    @DisplayName("Un descuento Premium menor que el estándar ya se acepta: se acumulan (HU-39)")
    void crearProducto_descuentoPremiumMenorQueElEstandar_seGuarda() {
        ProductoCrearDto dto = new ProductoCrearDto("Teclado", null,
                1.0, 10.0, 5.0, 0, true, null, List.of(new ObjectId().toHexString()));
        when(productoRepository.save(any(Producto.class)))
                .thenAnswer(invocacion -> invocacion.getArgument(0));

        crearConImagen(dto, new ObjectId().toHexString());

        ArgumentCaptor<Producto> captor = ArgumentCaptor.forClass(Producto.class);
        verify(productoRepository).save(captor.capture());
        assertThat(captor.getValue().getDescuento()).isEqualByComparingTo("10");
        assertThat(captor.getValue().getDescuentoPremium()).isEqualByComparingTo("5");
    }

    @Test
    @DisplayName("Cambiar imagen actualiza la ruta y elimina la anterior")
    void cambiarImagenProducto_correctamente_eliminaImagenAnterior() throws Exception {
        ObjectId vendedorId = new ObjectId();
        ObjectId productoId = new ObjectId();

        String rutaAnterior = "/api/imagenes/productos/11111111-1111-4111-8111-111111111111.png";
        String rutaNueva = "/api/imagenes/productos/22222222-2222-4222-8222-222222222222.png";

        Producto producto = new Producto();
        producto.setId(productoId);
        producto.setVendedorId(vendedorId);
        producto.setNombre("Teclado");
        producto.setPrecio(new BigDecimal("49.99"));
        producto.setStock(5);
        producto.setDisponible(true);
        producto.setCategorias(List.of());
        producto.setImagen(rutaAnterior);

        MockMultipartFile imagen = new MockMultipartFile(
                "imagen", "nueva.png", "image/png", new byte[] {1, 2, 3});

        when(productoRepository.findByIdAndVendedorId(productoId, vendedorId))
                .thenReturn(Optional.of(producto));
        when(imagenProductoService.guardarImagen(imagen)).thenReturn(rutaNueva);
        when(productoRepository.save(any(Producto.class)))
                .thenAnswer(invocacion -> invocacion.getArgument(0));

        var respuesta = productoService.cambiarImagenProducto(
                vendedorId.toHexString(), productoId.toHexString(), imagen);

        assertThat(respuesta.imagen()).isEqualTo(rutaNueva);
        verify(productoRepository).save(producto);
        verify(imagenProductoService).eliminarImagen(rutaAnterior);
    }

    @Test
    @DisplayName("Actualizar la imagen desactiva un producto legado agotado antes de persistir")
    void cambiarImagenProducto_productoAgotado_persisteComoNoDisponible() {
        ObjectId vendedorId = new ObjectId();
        ObjectId productoId = new ObjectId();
        String rutaNueva = "/api/imagenes/productos/nueva.png";
        Producto producto = new Producto();
        producto.setId(productoId);
        producto.setVendedorId(vendedorId);
        producto.setNombre("Teclado");
        producto.setPrecio(new BigDecimal("49.99"));
        producto.setCategorias(List.of());
        ReflectionTestUtils.setField(producto, "stock", 0);
        ReflectionTestUtils.setField(producto, "disponible", true);
        MockMultipartFile imagen = new MockMultipartFile(
                "imagen", "nueva.png", "image/png", new byte[] {1, 2, 3});
        when(productoRepository.findByIdAndVendedorId(productoId, vendedorId))
                .thenReturn(Optional.of(producto));
        when(imagenProductoService.guardarImagen(imagen)).thenReturn(rutaNueva);
        when(productoRepository.save(any(Producto.class)))
                .thenAnswer(invocacion -> invocacion.getArgument(0));

        var resultado = productoService.cambiarImagenProducto(
                vendedorId.toHexString(), productoId.toHexString(), imagen);

        assertThat(resultado.disponible()).isFalse();
        assertThat(producto.isDisponible()).isFalse();
        verify(productoRepository).save(producto);
    }

    @Test
    @DisplayName("Si MongoDB falla se elimina la imagen nueva")
    void cambiarImagenProducto_falloMongo_eliminaImagenNueva() throws Exception {
        ObjectId vendedorId = new ObjectId();
        ObjectId productoId = new ObjectId();

        String rutaAnterior = "/api/imagenes/productos/11111111-1111-4111-8111-111111111111.png";
        String rutaNueva = "/api/imagenes/productos/22222222-2222-4222-8222-222222222222.png";

        Producto producto = new Producto();
        producto.setId(productoId);
        producto.setVendedorId(vendedorId);
        producto.setStock(5);
        producto.setDisponible(true);
        producto.setCategorias(List.of());
        producto.setImagen(rutaAnterior);

        MockMultipartFile imagen = new MockMultipartFile(
                "imagen", "nueva.png", "image/png", new byte[] {1, 2, 3});

        when(productoRepository.findByIdAndVendedorId(productoId, vendedorId))
                .thenReturn(Optional.of(producto));
        when(imagenProductoService.guardarImagen(imagen)).thenReturn(rutaNueva);
        when(productoRepository.save(any(Producto.class)))
                .thenThrow(new IllegalStateException("Error de MongoDB"));

        String idVendedor = vendedorId.toHexString();
        String idProducto = productoId.toHexString();

        assertThatThrownBy(() ->
                productoService.cambiarImagenProducto(idVendedor, idProducto, imagen))
                .isInstanceOf(IllegalStateException.class);

        verify(imagenProductoService).eliminarImagen(rutaNueva);
        verify(imagenProductoService, never()).eliminarImagen(rutaAnterior);
    }

    @Test
    @DisplayName("Modificar los datos no permite sobrescribir la imagen")
    void modificarProducto_noPermiteSobrescribirImagen() {
        ObjectId vendedorId = new ObjectId();
        ObjectId productoId = new ObjectId();
        ObjectId categoriaId = new ObjectId();

        String rutaOriginal = "/api/imagenes/productos/original.png";

        Producto producto = new Producto();
        producto.setId(productoId);
        producto.setVendedorId(vendedorId);
        producto.setNombre("Teclado");
        producto.setPrecio(new BigDecimal("49.99"));
        producto.setStock(5);
        producto.setDisponible(true);
        producto.setCategorias(List.of(categoriaId));
        producto.setImagen(rutaOriginal);

        ProductoModificarDto dto = new ProductoModificarDto(
                "Teclado actualizado",
                null,
                59.99,
                null,
                null,
                5,
                true,
                "https://ejemplo.com/imagen-externa.jpg",
                List.of(categoriaId.toHexString()),
                false
        );

        when(productoRepository.findByIdAndVendedorId(productoId, vendedorId))
                .thenReturn(Optional.of(producto));

        when(productoRepository.save(any(Producto.class)))
                .thenAnswer(invocacion -> invocacion.getArgument(0));

        String idVendedor = vendedorId.toHexString();
        String idProducto = productoId.toHexString();

        productoService.modificarProducto(dto, idVendedor, idProducto);

        assertThat(producto.getImagen()).isEqualTo(rutaOriginal);
        assertThat(producto.getNombre()).isEqualTo("Teclado actualizado");

        verify(productoRepository).save(producto);
        verifyNoInteractions(imagenProductoService);
    }

}
