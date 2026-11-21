package esibuy.tienda.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.bson.types.ObjectId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import esibuy.exception.RecursoNoEncontradoException;
import esibuy.identidad.model.Cliente;
import esibuy.identidad.repository.ClienteRepository;
import esibuy.tienda.dto.AlertaProductoNuevoDto;
import esibuy.tienda.model.AlertaProductoNuevo;
import esibuy.tienda.model.Categoria;
import esibuy.tienda.model.Producto;
import esibuy.tienda.repository.AlertaProductoNuevoRepository;
import esibuy.tienda.repository.CategoriaRepository;
import esibuy.tienda.repository.ProductoRepository;

@ExtendWith(MockitoExtension.class)
class AlertaProductoNuevoServiceTest {

    private static final String USUARIO = "usuario-1";

    @Mock
    private AlertaProductoNuevoRepository alertaRepository;

    @Mock
    private ClienteRepository clienteRepository;

    @Mock
    private CategoriaRepository categoriaRepository;

    @Mock
    private ProductoRepository productoRepository;

    @InjectMocks
    private AlertaProductoNuevoService alertaService;

    // --- Ayudas ---------------------------------------------------------------------------------------------

    private static Categoria categoria(ObjectId id, String nombre) {
        Categoria categoria = new Categoria(nombre, "descripción");
        ReflectionTestUtils.setField(categoria, "id", id.toHexString());
        return categoria;
    }

    private static Producto producto(boolean disponible, int stock, ObjectId... categorias) {
        Producto producto = new Producto();
        producto.setId(new ObjectId());
        producto.setNombre("Auriculares Bluetooth");
        producto.setStock(stock);
        producto.setDisponible(disponible);
        producto.setCategorias(List.of(categorias));
        return producto;
    }

    private static Cliente cliente(String usuarioId, String... favoritas) {
        Cliente cliente = new Cliente();
        cliente.setUsuarioId(usuarioId);
        cliente.setCategoriasFavoritas(Set.of(favoritas));
        return cliente;
    }

    @SuppressWarnings("unchecked")
    private List<AlertaProductoNuevo> alertasGuardadas() {
        ArgumentCaptor<List<AlertaProductoNuevo>> captor = ArgumentCaptor.forClass(List.class);
        verify(alertaRepository).saveAll(captor.capture());
        return captor.getValue();
    }

    private static AlertaProductoNuevo alerta(String id, String productoId, boolean leida, Instant fecha) {
        AlertaProductoNuevo alerta = new AlertaProductoNuevo(USUARIO, productoId, "Producto " + id, "Informática");
        ReflectionTestUtils.setField(alerta, "id", id);
        ReflectionTestUtils.setField(alerta, "fecha", fecha);
        ReflectionTestUtils.setField(alerta, "leida", leida);
        return alerta;
    }

    // --- Generar alertas ----------------------------------------------------------------------------------------

    @Test
    @DisplayName("Un producto nuevo genera una alerta para el cliente que tiene su categoría favorita por nombre")
    void generarAlertas_categoriaFavoritaPorNombre_creaAlerta() {
        ObjectId idCategoria = new ObjectId();
        Producto producto = producto(true, 5, idCategoria);
        when(categoriaRepository.findAllById(List.of(idCategoria.toHexString())))
                .thenReturn(List.of(categoria(idCategoria, "Informática")));
        when(clienteRepository.findByCategoriasFavoritasIn(anyCollection()))
                .thenReturn(List.of(cliente(USUARIO, "Informática")));

        alertaService.generarAlertas(producto);

        List<AlertaProductoNuevo> alertas = alertasGuardadas();
        assertThat(alertas).hasSize(1);
        AlertaProductoNuevo alerta = alertas.get(0);
        assertThat(alerta.getUsuarioId()).isEqualTo(USUARIO);
        assertThat(alerta.getProductoId()).isEqualTo(producto.getId().toHexString());
        assertThat(alerta.getNombreProducto()).isEqualTo("Auriculares Bluetooth");
        assertThat(alerta.getCategoria()).isEqualTo("Informática");
        assertThat(alerta.isLeida()).isFalse();
        assertThat(alerta.getFecha()).isNotNull();
    }

    @Test
    @DisplayName("Busca a los clientes por el nombre y por el id de las categorías del producto")
    void generarAlertas_buscaClientesPorNombreYPorId() {
        ObjectId idCategoria = new ObjectId();
        when(categoriaRepository.findAllById(List.of(idCategoria.toHexString())))
                .thenReturn(List.of(categoria(idCategoria, "Informática")));
        when(clienteRepository.findByCategoriasFavoritasIn(anyCollection())).thenReturn(List.of());

        alertaService.generarAlertas(producto(true, 5, idCategoria));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Collection<String>> captor = ArgumentCaptor.forClass(Collection.class);
        verify(clienteRepository).findByCategoriasFavoritasIn(captor.capture());
        assertThat(captor.getValue()).containsExactlyInAnyOrder("Informática", idCategoria.toHexString());
        verify(alertaRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("También avisa al cliente que guardó la categoría favorita por su id")
    void generarAlertas_categoriaFavoritaPorId_creaAlerta() {
        ObjectId idCategoria = new ObjectId();
        when(categoriaRepository.findAllById(List.of(idCategoria.toHexString())))
                .thenReturn(List.of(categoria(idCategoria, "Informática")));
        when(clienteRepository.findByCategoriasFavoritasIn(anyCollection()))
                .thenReturn(List.of(cliente(USUARIO, idCategoria.toHexString())));

        alertaService.generarAlertas(producto(true, 5, idCategoria));

        assertThat(alertasGuardadas()).singleElement()
                .satisfies(alerta -> assertThat(alerta.getCategoria()).isEqualTo("Informática"));
    }

    @Test
    @DisplayName("Un cliente con varias categorías del producto como favoritas recibe una sola alerta")
    void generarAlertas_variasCategoriasCoinciden_unaAlertaPorCliente() {
        ObjectId idAudio = new ObjectId();
        ObjectId idInformatica = new ObjectId();
        Producto producto = producto(true, 5, idAudio, idInformatica);
        when(categoriaRepository.findAllById(List.of(idAudio.toHexString(), idInformatica.toHexString())))
                .thenReturn(List.of(categoria(idAudio, "Audio"), categoria(idInformatica, "Informática")));
        when(clienteRepository.findByCategoriasFavoritasIn(anyCollection()))
                .thenReturn(List.of(cliente(USUARIO, "Informática", "Audio")));

        alertaService.generarAlertas(producto);

        assertThat(alertasGuardadas()).singleElement()
                .satisfies(alerta -> assertThat(alerta.getCategoria()).isEqualTo("Audio"));
    }

    @Test
    @DisplayName("Cada cliente interesado recibe su propia alerta")
    void generarAlertas_variosClientes_unaAlertaParaCada() {
        ObjectId idCategoria = new ObjectId();
        when(categoriaRepository.findAllById(List.of(idCategoria.toHexString())))
                .thenReturn(List.of(categoria(idCategoria, "Informática")));
        when(clienteRepository.findByCategoriasFavoritasIn(anyCollection()))
                .thenReturn(List.of(cliente("usuario-1", "Informática"), cliente("usuario-2", "Informática")));

        alertaService.generarAlertas(producto(true, 5, idCategoria));

        assertThat(alertasGuardadas()).extracting(AlertaProductoNuevo::getUsuarioId)
                .containsExactly("usuario-1", "usuario-2");
    }

    @Test
    @DisplayName("Si ningún cliente tiene esas categorías como favoritas no se guarda nada")
    void generarAlertas_sinClientesInteresados_noGuarda() {
        ObjectId idCategoria = new ObjectId();
        when(categoriaRepository.findAllById(List.of(idCategoria.toHexString())))
                .thenReturn(List.of(categoria(idCategoria, "Informática")));
        when(clienteRepository.findByCategoriasFavoritasIn(anyCollection())).thenReturn(List.of());

        alertaService.generarAlertas(producto(true, 5, idCategoria));

        verify(alertaRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("Un cliente sin usuario asociado o sin coincidencia real no recibe alerta")
    void generarAlertas_clienteSinUsuarioOSinCoincidencia_noRecibeAlerta() {
        ObjectId idCategoria = new ObjectId();
        when(categoriaRepository.findAllById(List.of(idCategoria.toHexString())))
                .thenReturn(List.of(categoria(idCategoria, "Informática")));
        when(clienteRepository.findByCategoriasFavoritasIn(anyCollection()))
                .thenReturn(List.of(cliente(null, "Informática"), cliente("usuario-2", "Hogar")));

        alertaService.generarAlertas(producto(true, 5, idCategoria));

        verify(alertaRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("Un producto no disponible o sin stock no genera alertas")
    void generarAlertas_productoNoComprable_noHaceNada() {
        ObjectId idCategoria = new ObjectId();

        alertaService.generarAlertas(producto(false, 5, idCategoria));
        alertaService.generarAlertas(producto(true, 0, idCategoria));

        verifyNoInteractions(alertaRepository, clienteRepository, categoriaRepository);
    }

    @Test
    @DisplayName("Un producto sin categorías no genera alertas")
    void generarAlertas_productoSinCategorias_noHaceNada() {
        alertaService.generarAlertas(producto(true, 5));

        verifyNoInteractions(alertaRepository, clienteRepository, categoriaRepository);
    }

    @Test
    @DisplayName("Si las categorías del producto ya no existen no busca clientes")
    void generarAlertas_categoriasInexistentes_noBuscaClientes() {
        ObjectId idCategoria = new ObjectId();
        when(categoriaRepository.findAllById(List.of(idCategoria.toHexString()))).thenReturn(List.of());

        alertaService.generarAlertas(producto(true, 5, idCategoria));

        verifyNoInteractions(clienteRepository, alertaRepository);
    }

    // --- Consultar alertas --------------------------------------------------------------------------------------

    @Test
    @DisplayName("Sin alertas devuelve una lista vacía sin consultar productos")
    void listarAlertas_sinAlertas_devuelveListaVacia() {
        when(alertaRepository.findTop50ByUsuarioIdAndActivoTrueOrderByFechaDesc(USUARIO)).thenReturn(List.of());

        assertThat(alertaService.listarAlertas(USUARIO)).isEmpty();

        verifyNoInteractions(productoRepository);
    }

    @Test
    @DisplayName("Lista las alertas en el orden recibido y oculta las de productos que ya no están a la venta")
    void listarAlertas_ocultaProductosQueYaNoEstanALaVenta() {
        Producto aLaVenta = producto(true, 3, new ObjectId());
        Producto sinStock = producto(true, 0, new ObjectId());
        String productoBorrado = new ObjectId().toHexString();
        Instant ahora = Instant.parse("2026-11-18T10:00:00Z");
        when(alertaRepository.findTop50ByUsuarioIdAndActivoTrueOrderByFechaDesc(USUARIO)).thenReturn(List.of(
                alerta("a1", aLaVenta.getId().toHexString(), false, ahora),
                alerta("a2", sinStock.getId().toHexString(), false, ahora.minusSeconds(60)),
                alerta("a3", productoBorrado, true, ahora.minusSeconds(120)),
                alerta("a4", "no-es-un-object-id", false, ahora.minusSeconds(180))));
        when(productoRepository.findAllById(anyCollection())).thenReturn(List.of(aLaVenta, sinStock));

        List<AlertaProductoNuevoDto> resultado = alertaService.listarAlertas(USUARIO);

        assertThat(resultado).singleElement().satisfies(dto -> {
            assertThat(dto.id()).isEqualTo("a1");
            assertThat(dto.productoId()).isEqualTo(aLaVenta.getId().toHexString());
            assertThat(dto.nombreProducto()).isEqualTo("Producto a1");
            assertThat(dto.categoria()).isEqualTo("Informática");
            assertThat(dto.fecha()).isEqualTo(ahora);
            assertThat(dto.leida()).isFalse();
        });
    }

    // --- Marcar como leída --------------------------------------------------------------------------------------

    @Test
    @DisplayName("Marcar una alerta pendiente la guarda como leída")
    void marcarLeida_alertaPendiente_laGuardaLeida() {
        AlertaProductoNuevo alerta = alerta("a1", new ObjectId().toHexString(), false, Instant.now());
        when(alertaRepository.findByIdAndUsuarioIdAndActivoTrue("a1", USUARIO)).thenReturn(Optional.of(alerta));

        alertaService.marcarLeida(USUARIO, "a1");

        assertThat(alerta.isLeida()).isTrue();
        verify(alertaRepository).save(alerta);
    }

    @Test
    @DisplayName("Marcar una alerta que ya estaba leída no vuelve a guardarla")
    void marcarLeida_alertaYaLeida_noGuarda() {
        AlertaProductoNuevo alerta = alerta("a1", new ObjectId().toHexString(), true, Instant.now());
        when(alertaRepository.findByIdAndUsuarioIdAndActivoTrue("a1", USUARIO)).thenReturn(Optional.of(alerta));

        alertaService.marcarLeida(USUARIO, "a1");

        verify(alertaRepository, never()).save(any());
    }

    @Test
    @DisplayName("Marcar una alerta inexistente o de otro cliente lanza 'no encontrado'")
    void marcarLeida_alertaAjenaOInexistente_lanzaNoEncontrado() {
        when(alertaRepository.findByIdAndUsuarioIdAndActivoTrue("a1", USUARIO)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> alertaService.marcarLeida(USUARIO, "a1"))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessage("No se encontró la alerta");

        verify(alertaRepository, never()).save(any());
    }

    // --- Eliminar alerta (borrado lógico) ------------------------------------------------------------------------

    @Test
    @DisplayName("Eliminar una alerta activa aplica borrado lógico (activo=false) y la guarda")
    void eliminarAlerta_alertaActiva_laDesactivaYGuarda() {
        AlertaProductoNuevo alerta = alerta("a1", new ObjectId().toHexString(), false, Instant.now());
        when(alertaRepository.findByIdAndUsuarioIdAndActivoTrue("a1", USUARIO)).thenReturn(Optional.of(alerta));

        alertaService.eliminarAlerta(USUARIO, "a1");

        assertThat(alerta.isActivo()).isFalse();
        verify(alertaRepository).save(alerta);
    }

    @Test
    @DisplayName("Eliminar una alerta inexistente, inactiva o de otro cliente lanza 404 neutro anti-fugas")
    void eliminarAlerta_alertaAjenaOInexistente_lanzaNoEncontrado() {
        when(alertaRepository.findByIdAndUsuarioIdAndActivoTrue("a1", USUARIO)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> alertaService.eliminarAlerta(USUARIO, "a1"))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessage("No se encontró la alerta");

        verify(alertaRepository, never()).save(any());
    }

    // --- Eliminar todas las alertas -----------------------------------------------------------------------------

    @Test
    @DisplayName("Eliminar todas las alertas desactiva en lote las alertas activas del cliente")
    void eliminarTodasAlertas_conAlertasActivas_lasDesactivaYGuardaTodas() {
        AlertaProductoNuevo a1 = alerta("a1", new ObjectId().toHexString(), false, Instant.now());
        AlertaProductoNuevo a2 = alerta("a2", new ObjectId().toHexString(), true, Instant.now());
        when(alertaRepository.findByUsuarioIdAndActivoTrue(USUARIO)).thenReturn(List.of(a1, a2));

        alertaService.eliminarTodasAlertas(USUARIO);

        assertThat(a1.isActivo()).isFalse();
        assertThat(a2.isActivo()).isFalse();
        verify(alertaRepository).saveAll(List.of(a1, a2));
    }

    @Test
    @DisplayName("Eliminar todas cuando no hay alertas activas no persiste nada")
    void eliminarTodasAlertas_sinAlertasActivas_noGuarda() {
        when(alertaRepository.findByUsuarioIdAndActivoTrue(USUARIO)).thenReturn(List.of());

        alertaService.eliminarTodasAlertas(USUARIO);

        verify(alertaRepository, never()).saveAll(any());
    }
}