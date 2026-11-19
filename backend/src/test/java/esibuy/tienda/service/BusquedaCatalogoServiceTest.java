package esibuy.tienda.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationResults;
import org.springframework.data.mongodb.core.query.Query;

import esibuy.exception.RecursoNoEncontradoException;
import esibuy.identidad.model.Cliente;
import esibuy.identidad.model.TipoCliente;
import esibuy.identidad.repository.ClienteRepository;
import esibuy.tienda.dto.FiltroCatalogoDto;
import esibuy.tienda.dto.ProductoCatalogoDto;
import esibuy.tienda.dto.ResumenValoracionDto;
import esibuy.tienda.model.Categoria;
import esibuy.tienda.model.ListaProductos;
import esibuy.tienda.model.Producto;
import esibuy.tienda.repository.CategoriaRepository;
import esibuy.tienda.repository.ListaProductosRepository;
import esibuy.tienda.repository.ValoracionResumenRepository;
import esibuy.tienda.service.BusquedaCatalogoService.ConteoAgregacion;
import esibuy.tienda.service.BusquedaCatalogoService.ProductoConValoracion;
import esibuy.tienda.service.BusquedaCatalogoService.ResultadoAgregacionCatalogo;

@ExtendWith(MockitoExtension.class)
class BusquedaCatalogoServiceTest {

    private static final String ID_CLIENTE = "cliente-1";
    private static final ObjectId ID_P1 = new ObjectId("aaaaaaaaaaaaaaaaaaaaaaa1");
    private static final ObjectId ID_P2 = new ObjectId("aaaaaaaaaaaaaaaaaaaaaaa2");
    private static final ObjectId ID_CAT_HOGAR = new ObjectId("bbbbbbbbbbbbbbbbbbbbbbb1");

    @Mock
    private MongoTemplate mongoTemplate;

    @Mock
    private ClienteRepository clienteRepository;

    @Mock
    private CategoriaRepository categoriaRepository;

    @Mock
    private ListaProductosRepository listaProductosRepository;

    @Mock
    private ValoracionResumenRepository valoracionResumenRepository;

    @InjectMocks
    private BusquedaCatalogoService busqueda;

    private Cliente clienteNormal;

    @BeforeEach
    void preparar() {
        clienteNormal = new Cliente();
        clienteNormal.setUsuarioId(ID_CLIENTE);
        clienteNormal.setTipoCliente(TipoCliente.NORMAL);
    }

    private static FiltroCatalogoDto sinFiltros() {
        return new FiltroCatalogoDto(null, null, null, null, null, null, false);
    }

    private static Producto producto(
            ObjectId id, String nombre, String precio, int stock, boolean soloPremium, ObjectId... categorias) {
        Producto producto = new Producto();
        producto.setId(id);
        producto.setNombre(nombre);
        producto.setPrecio(new BigDecimal(precio));
        producto.setStock(stock);
        producto.setDisponible(true);
        producto.setSoloPremium(soloPremium);
        producto.setCategorias(List.of(categorias));
        return producto;
    }

    private static Categoria categoria(ObjectId id, String nombre) {
        Categoria cat = mock(Categoria.class);
        when(cat.getId()).thenReturn(id.toHexString());
        when(cat.getNombre()).thenReturn(nombre);
        return cat;
    }

    @Test
    @DisplayName("Sin filtros pagina directamente en MongoDB aplicando disponible == true, stock > 0, skip y limit")
    void sinFiltros_paginaEnMongoConSkipYLimitYMetadatos() {
        when(clienteRepository.findByUsuarioId(ID_CLIENTE)).thenReturn(Optional.of(clienteNormal));
        Producto p1 = producto(ID_P1, "Cafetera Italiana", "19.90", 3, false, ID_CAT_HOGAR);
        Producto p2 = producto(ID_P2, "Exclusivo Premium", "99.00", 10, true, ID_CAT_HOGAR);
        Categoria catHogar = categoria(ID_CAT_HOGAR, "Hogar");

        when(mongoTemplate.count(any(Query.class), eq(Producto.class))).thenReturn(15000L);
        when(mongoTemplate.find(any(Query.class), eq(Producto.class))).thenReturn(List.of(p1, p2));
        when(categoriaRepository.findAllById(List.of(ID_CAT_HOGAR.toHexString()))).thenReturn(List.of(catHogar));
        when(valoracionResumenRepository.resumenDeProductos(List.of(ID_P1, ID_P2)))
                .thenReturn(Map.of(ID_P1, new ResumenValoracionDto(4.5, 10)));

        Page<ProductoCatalogoDto> resultado = busqueda.buscar(ID_CLIENTE, sinFiltros(), PageRequest.of(2, 12));

        assertThat(resultado.getTotalElements()).isEqualTo(15000L);
        assertThat(resultado.getTotalPages()).isEqualTo(1250);
        assertThat(resultado.getNumber()).isEqualTo(2);
        assertThat(resultado.getSize()).isEqualTo(12);
        assertThat(resultado.getContent()).hasSize(2);
        assertThat(resultado.getContent().get(0).nombre()).isEqualTo("Cafetera Italiana");
        assertThat(resultado.getContent().get(0).pocoStock()).isTrue();
        assertThat(resultado.getContent().get(0).mediaValoracion()).isEqualTo(4.5);
        assertThat(resultado.getContent().get(0).categorias()).containsExactly("Hogar");
        assertThat(resultado.getContent().get(1).requierePremium()).isTrue();
        assertThat(resultado.getContent().get(1).mediaValoracion()).isNull();

        ArgumentCaptor<Query> queryCaptor = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).find(queryCaptor.capture(), eq(Producto.class));
        assertThat(queryCaptor.getValue().getSkip()).isEqualTo(24L);
        assertThat(queryCaptor.getValue().getLimit()).isEqualTo(12);
        String jsonQuery = queryCaptor.getValue().getQueryObject().toJson();
        assertThat(jsonQuery).contains("\"disponible\": true");
        assertThat(jsonQuery).contains("\"stock\": {\"$gt\": 0}");

        verify(valoracionResumenRepository, never()).resumenDeProducto(any());
        verify(listaProductosRepository, never()).findByUsuarioIdAndEsFavoritosTrue(anyString());
    }

    @Test
    @DisplayName("Si no existe el perfil del cliente lanza RecursoNoEncontradoException sin consultar MongoDB")
    void sinPerfilCliente_lanzaRecursoNoEncontrado() {
        when(clienteRepository.findByUsuarioId(ID_CLIENTE)).thenReturn(Optional.empty());
        PageRequest pagina = PageRequest.of(0, 12);

        assertThatThrownBy(() -> busqueda.buscar(ID_CLIENTE, sinFiltros(), pagina))
                .isInstanceOf(RecursoNoEncontradoException.class);
        verifyNoInteractions(mongoTemplate, categoriaRepository, valoracionResumenRepository);
    }

    @Test
    @DisplayName("Construye criterios de nombre sin acentos, precio, categoría y disponibilidad en MongoDB")
    void filtrosDinamicos_construyenConsultaMongoCorrecta() {
        when(clienteRepository.findByUsuarioId(ID_CLIENTE)).thenReturn(Optional.of(clienteNormal));
        Categoria catHogar = categoria(ID_CAT_HOGAR, "Hogar");
        when(categoriaRepository.findAll()).thenReturn(List.of(catHogar));
        when(mongoTemplate.count(any(Query.class), eq(Producto.class))).thenReturn(0L);

        FiltroCatalogoDto filtro = new FiltroCatalogoDto(
                "Café (Pro)", "hogar", new BigDecimal("5.50"), new BigDecimal("25.00"),
                null, FiltroCatalogoDto.DISPONIBILIDAD_HOLGADO, false);

        Page<ProductoCatalogoDto> resultado = busqueda.buscar(ID_CLIENTE, filtro, PageRequest.of(0, 12));

        assertThat(resultado.getContent()).isEmpty();
        assertThat(resultado.getTotalElements()).isZero();

        ArgumentCaptor<Query> queryCaptor = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).count(queryCaptor.capture(), eq(Producto.class));
        String json = queryCaptor.getValue().getQueryObject().toJson();
        assertThat(json).contains("\"disponible\": true");
        assertThat(json).contains("\"stock\": {\"$gte\": 5}");
        assertThat(json).contains("\"precio\": {\"$gte\": 5.5, \"$lte\": 25.0}");
        assertThat(json).contains(ID_CAT_HOGAR.toHexString());
        assertThat(json).contains("\"nombre\"");
        verify(mongoTemplate, never()).find(any(Query.class), eq(Producto.class));
    }

    @Test
    @DisplayName("El filtro POCO stock aplica 0 < stock < 5 en MongoDB")
    void disponibilidadPoco_aplicaRangoStockEnMongo() {
        when(clienteRepository.findByUsuarioId(ID_CLIENTE)).thenReturn(Optional.of(clienteNormal));
        when(mongoTemplate.count(any(Query.class), eq(Producto.class))).thenReturn(0L);

        FiltroCatalogoDto filtro = new FiltroCatalogoDto(
                null, null, null, null, null, FiltroCatalogoDto.DISPONIBILIDAD_POCO, false);

        busqueda.buscar(ID_CLIENTE, filtro, PageRequest.of(0, 12));

        ArgumentCaptor<Query> queryCaptor = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).count(queryCaptor.capture(), eq(Producto.class));
        assertThat(queryCaptor.getValue().getQueryObject().toJson())
                .contains("\"stock\": {\"$gt\": 0, \"$lt\": 5}");
    }

    @Test
    @DisplayName("Si la categoría no existe o precioMin > precioMax devuelve página vacía sin consultar productos")
    void categoriaInexistenteORangoPrecioInvertido_cortocircuitaVacio() {
        when(clienteRepository.findByUsuarioId(ID_CLIENTE)).thenReturn(Optional.of(clienteNormal));
        when(categoriaRepository.findAll()).thenReturn(List.of());

        Page<ProductoCatalogoDto> sinCategoria = busqueda.buscar(
                ID_CLIENTE,
                new FiltroCatalogoDto(null, "Inexistente", null, null, null, null, false),
                PageRequest.of(0, 12));
        Page<ProductoCatalogoDto> rangoInvertido = busqueda.buscar(
                ID_CLIENTE,
                new FiltroCatalogoDto(null, null, new BigDecimal("50"), new BigDecimal("10"), null, null, false),
                PageRequest.of(0, 12));

        assertThat(sinCategoria.getContent()).isEmpty();
        assertThat(sinCategoria.getTotalElements()).isZero();
        assertThat(rangoInvertido.getContent()).isEmpty();
        assertThat(rangoInvertido.getTotalElements()).isZero();
        verifyNoInteractions(mongoTemplate);
    }

    @Test
    @DisplayName("Con soloFavoritos y sin lista de favoritos devuelve página vacía sin consultar productos")
    void soloFavoritos_sinLista_devuelvePaginaVacia() {
        when(clienteRepository.findByUsuarioId(ID_CLIENTE)).thenReturn(Optional.of(clienteNormal));
        when(listaProductosRepository.findByUsuarioIdAndEsFavoritosTrue(ID_CLIENTE)).thenReturn(Optional.empty());

        Page<ProductoCatalogoDto> resultado = busqueda.buscar(
                ID_CLIENTE,
                new FiltroCatalogoDto(null, null, null, null, null, null, true),
                PageRequest.of(0, 12));

        assertThat(resultado.getContent()).isEmpty();
        assertThat(resultado.getTotalElements()).isZero();
        verifyNoInteractions(mongoTemplate);
    }

    @Test
    @DisplayName("Filtro por estrellas ejecuta UNA única tubería de agregación ($lookup/$group/$match/$facet) sin N+1")
    void filtroValoracionMinima_ejecutaAgregacionUnicaCombinadaConFiltrosYPaginacion() {
        Cliente clientePremium = new Cliente();
        clientePremium.setUsuarioId(ID_CLIENTE);
        clientePremium.setTipoCliente(TipoCliente.PREMIUM);
        when(clienteRepository.findByUsuarioId(ID_CLIENTE)).thenReturn(Optional.of(clientePremium));

        Categoria catHogar = categoria(ID_CAT_HOGAR, "Hogar");
        when(categoriaRepository.findAll()).thenReturn(List.of(catHogar));
        when(categoriaRepository.findAllById(List.of(ID_CAT_HOGAR.toHexString()))).thenReturn(List.of(catHogar));

        ListaProductos favoritos = new ListaProductos(ID_CLIENTE, "Favoritos", true);
        favoritos.anadirProducto(ID_P1.toHexString());
        when(listaProductosRepository.findByUsuarioIdAndEsFavoritosTrue(ID_CLIENTE))
                .thenReturn(Optional.of(favoritos));

        Producto p1 = producto(ID_P1, "Cafetera Premium", "49.90", 8, true, ID_CAT_HOGAR);
        ResultadoAgregacionCatalogo resultadoFacet = crearResultadoFacet(25L, List.of(crearItem(p1, 4.5)));
        AggregationResults<ResultadoAgregacionCatalogo> resultados = new AggregationResults<>(
                List.of(resultadoFacet), new Document());

        when(mongoTemplate.aggregate(any(Aggregation.class), eq("productos"), eq(ResultadoAgregacionCatalogo.class)))
                .thenReturn(resultados);

        FiltroCatalogoDto filtro = new FiltroCatalogoDto(
                "cafe", "Hogar", new BigDecimal("10.00"), new BigDecimal("80.00"),
                4, FiltroCatalogoDto.DISPONIBILIDAD_HOLGADO, true);

        Page<ProductoCatalogoDto> pagina = busqueda.buscar(
                ID_CLIENTE, filtro, PageRequest.of(1, 12, Sort.by("precio")));

        assertThat(pagina.getTotalElements()).isEqualTo(25L);
        assertThat(pagina.getTotalPages()).isEqualTo(3);
        assertThat(pagina.getNumber()).isEqualTo(1);
        assertThat(pagina.getSize()).isEqualTo(12);
        assertThat(pagina.getContent()).singleElement().satisfies(dto -> {
            assertThat(dto.id()).isEqualTo(ID_P1.toHexString());
            assertThat(dto.nombre()).isEqualTo("Cafetera Premium");
            assertThat(dto.mediaValoracion()).isEqualTo(4.5);
            assertThat(dto.requierePremium()).isFalse();
            assertThat(dto.categorias()).containsExactly("Hogar");
        });

        ArgumentCaptor<Aggregation> aggCaptor = ArgumentCaptor.forClass(Aggregation.class);
        verify(mongoTemplate).aggregate(aggCaptor.capture(), eq("productos"), eq(ResultadoAgregacionCatalogo.class));
        String pipeline = aggCaptor.getValue().toString();
        assertThat(pipeline).contains("$match");
        assertThat(pipeline).contains("$lookup");
        assertThat(pipeline).contains("valoraciones");
        assertThat(pipeline).contains("$unwind");
        assertThat(pipeline).contains("$group");
        assertThat(pipeline).contains("mediaValoracion");
        assertThat(pipeline).contains("$facet");
        assertThat(pipeline).contains("$skip");
        assertThat(pipeline).contains("$limit");
        assertThat(pipeline).contains("producto.precio");

        // Cero consultas N+1 a valoraciones
        verifyNoInteractions(valoracionResumenRepository);
        verify(mongoTemplate, never()).count(any(Query.class), eq(Producto.class));
        verify(mongoTemplate, never()).find(any(Query.class), eq(Producto.class));
    }

    @Test
    @DisplayName("Si la agregación de estrellas no devuelve coincidencias retorna página vacía con totalElements = 0")
    void filtroValoracionMinima_sinResultados_devuelvePaginaVacia() {
        when(clienteRepository.findByUsuarioId(ID_CLIENTE)).thenReturn(Optional.of(clienteNormal));
        AggregationResults<ResultadoAgregacionCatalogo> resultadosVacios = new AggregationResults<>(
                List.of(), new Document());
        when(mongoTemplate.aggregate(any(Aggregation.class), eq("productos"), eq(ResultadoAgregacionCatalogo.class)))
                .thenReturn(resultadosVacios);

        FiltroCatalogoDto filtro = new FiltroCatalogoDto(null, null, null, null, 5, null, false);
        Page<ProductoCatalogoDto> pagina = busqueda.buscar(ID_CLIENTE, filtro, PageRequest.of(0, 12));

        assertThat(pagina.getContent()).isEmpty();
        assertThat(pagina.getTotalElements()).isZero();
        assertThat(pagina.getTotalPages()).isZero();
        verifyNoInteractions(valoracionResumenRepository);
    }

    @Test
    @DisplayName("El patrón sin acentos escapa metacaracteres regex evitando inyección")
    void construirPatronSinAcentos_escapaMetacaracteres() {
        String patron = BusquedaCatalogoService.construirPatronSinAcentos("Café.*(1)");
        assertThat(patron).contains("[cç]").contains("[aáàäâãå]").contains("[eéèëê]");
        assertThat(patron).contains("\\Q.\\E").contains("\\Q*\\E").contains("\\Q(\\E");
    }

    private static ProductoConValoracion crearItem(Producto producto, Double media) {
        ProductoConValoracion item = new ProductoConValoracion();
        item.setProducto(producto);
        item.setMediaValoracion(media);
        return item;
    }

    private static ResultadoAgregacionCatalogo crearResultadoFacet(long total, List<ProductoConValoracion> datos) {
        ConteoAgregacion conteo = new ConteoAgregacion();
        conteo.setTotal(total);
        ResultadoAgregacionCatalogo resultado = new ResultadoAgregacionCatalogo();
        resultado.setMetadatos(List.of(conteo));
        resultado.setDatos(datos);
        return resultado;
    }
}
