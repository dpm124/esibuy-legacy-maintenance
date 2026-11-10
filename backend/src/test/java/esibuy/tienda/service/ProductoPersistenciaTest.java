package esibuy.tienda.service;

import static org.assertj.core.api.Assertions.assertThat;

import esibuy.identidad.model.Cliente;
import esibuy.identidad.model.TipoCliente;
import esibuy.identidad.repository.ClienteRepository;
import esibuy.tienda.dto.ProductoCatalogoDto;
import esibuy.tienda.dto.ProductoCrearDto;
import esibuy.tienda.dto.ProductoModificarDto;
import esibuy.tienda.model.Producto;
import esibuy.tienda.repository.ProductoRepository;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import javax.imageio.ImageIO;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import esibuy.tienda.service.ImagenProductoService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;

@SpringBootTest(properties = "spring.mongodb.uri=mongodb://localhost:27017/esibuy_test")
class ProductoPersistenciaTest {

    private static final String BASE_DE_PRUEBAS = "esibuy_test";
    private static final String COLECCION = "productos";
    private static final String COLECCION_CLIENTES = "clientes";

    @Autowired
    private ProductoService productoService;

    @Autowired
    private ImagenProductoService imagenProductoService;

    @Autowired
    private MongoTemplate mongoTemplate;

    @Autowired
    private ProductoRepository productoRepository;

    @Autowired
    private ClienteRepository clienteRepository;

    @BeforeEach
    void prepararBaseDePruebas() {
        assertThat(mongoTemplate.getDb().getName()).isEqualTo(BASE_DE_PRUEBAS);
        mongoTemplate.dropCollection(COLECCION);
        mongoTemplate.dropCollection(COLECCION_CLIENTES);
    }

    @AfterEach
    void limpiarBaseDePruebas() throws IOException {
        for (Document producto : mongoTemplate.getCollection(COLECCION).find()) {
            String ruta = producto.getString("imagen");
            if (ruta != null && ruta.startsWith("/api/imagenes/productos/")) {
                imagenProductoService.eliminarImagen(ruta);
            }
        }
        mongoTemplate.dropCollection(COLECCION);
        mongoTemplate.dropCollection(COLECCION_CLIENTES);
    }

    @Test
    @DisplayName("El producto se guarda en MongoDB con el vendedor y los tipos del esquema")
    void crearProducto_datosValidos_guardaDocumentoConLosTiposDelEsquema() throws IOException {
        ObjectId vendedorId = new ObjectId();
        ObjectId categoriaId = new ObjectId();
        ProductoCrearDto dto = new ProductoCrearDto("Auriculares Bluetooth", "Inalámbricos",
                49.99, 10.0, 20.0, 50, true, null, List.of(categoriaId.toHexString()));

        productoService.crearProducto(dto, vendedorId.toHexString(), imagenValida());

        Document guardado = mongoTemplate.getCollection(COLECCION).find().first();
        assertThat(guardado).isNotNull();
        assertThat(guardado.getString("imagen"))
                .startsWith("/api/imagenes/productos/")
                .endsWith(".png");
        assertThat(guardado.get("vendedorId", ObjectId.class)).isEqualTo(vendedorId);
        assertThat(guardado.get("categorias")).asList().containsExactly(categoriaId);
        assertThat(guardado.get("precio")).isInstanceOf(Double.class).isEqualTo(49.99);
        assertThat(guardado.get("descuento")).isInstanceOf(Double.class).isEqualTo(10.0);
        assertThat(guardado.get("descuentoPremium")).isInstanceOf(Double.class).isEqualTo(20.0);
        assertThat(guardado.get("stock")).isInstanceOf(Integer.class).isEqualTo(50);
        assertThat((Boolean) guardado.get("disponible")).isTrue();
        assertThat(guardado.get("fechaCreacion")).isInstanceOf(Date.class);
    }

    /**
     * Qué: Verifica el filtrado del catálogo contra MongoDB real.
     * Para qué: Asegurar que stock, disponibilidad y tipo de cliente se aplican al consultar.
     * Cómo: Persiste productos normales, Premium, no disponibles y antiguos y compara ambos catálogos.
     */
    @Test
    @DisplayName("El catálogo filtra productos por stock, disponibilidad y tipo de cliente")
    void obtenerCatalogo_filtraProductosSegunClienteYDisponibilidad() {
        String idClienteNormal = new ObjectId().toHexString();
        String idClientePremium = new ObjectId().toHexString();
        Cliente clienteNormal = new Cliente();
        clienteNormal.setUsuarioId(idClienteNormal);
        clienteNormal.setFechaNacimiento(java.time.LocalDate.of(2000, 1, 1));
        clienteNormal.setTipoCliente(TipoCliente.NORMAL);
        clienteRepository.save(clienteNormal);
        Cliente clientePremium = new Cliente();
        clientePremium.setUsuarioId(idClientePremium);
        clientePremium.setFechaNacimiento(java.time.LocalDate.of(2000, 1, 1));
        clientePremium.setTipoCliente(TipoCliente.PREMIUM);
        clienteRepository.save(clientePremium);

        productoRepository.save(producto("Producto estándar", 5, true, false));
        productoRepository.save(producto("Producto exclusivo", 5, true, true));
        productoRepository.save(producto("Producto sin stock", 0, true, false));
        productoRepository.save(producto("Producto deshabilitado", 5, false, false));
        insertarProductoLegadoSinMarcaPremium("Producto anterior", 3, true);

        List<ProductoCatalogoDto> catalogoNormal = productoService.obtenerCatalogo(idClienteNormal);
        List<ProductoCatalogoDto> catalogoPremium = productoService.obtenerCatalogo(idClientePremium);

        assertThat(catalogoNormal).extracting(ProductoCatalogoDto::nombre)
                .containsExactlyInAnyOrder("Producto estándar", "Producto exclusivo", "Producto anterior");
        assertThat(catalogoPremium).extracting(ProductoCatalogoDto::nombre)
                .containsExactlyInAnyOrder("Producto estándar", "Producto exclusivo", "Producto anterior");
        assertThat(catalogoNormal.stream()
                .filter(producto -> producto.nombre().equals("Producto exclusivo"))
                .findFirst().orElseThrow().requierePremium()).isTrue();
        assertThat(catalogoPremium.stream()
                .filter(producto -> producto.nombre().equals("Producto exclusivo"))
                .findFirst().orElseThrow().requierePremium()).isFalse();
        assertThat(catalogoNormal).allSatisfy(producto -> {
                assertThat(producto.id()).isNotBlank();
                assertThat(producto.precio()).isNotNull();
        });
    }

    @Test
    @DisplayName("La modificación guarda la exclusividad Premium y la aplica al catálogo")
    void modificarProducto_guardaExclusividadYFiltraCatalogoEstandar() {
        ObjectId vendedorId = new ObjectId();
        ObjectId categoriaId = new ObjectId();
        String idClienteNormal = new ObjectId().toHexString();
        String idClientePremium = new ObjectId().toHexString();
        Cliente clienteNormal = new Cliente();
        clienteNormal.setUsuarioId(idClienteNormal);
        clienteNormal.setFechaNacimiento(java.time.LocalDate.of(2000, 1, 1));
        clienteNormal.setTipoCliente(TipoCliente.NORMAL);
        clienteRepository.save(clienteNormal);
        Cliente clientePremium = new Cliente();
        clientePremium.setUsuarioId(idClientePremium);
        clientePremium.setFechaNacimiento(java.time.LocalDate.of(2000, 1, 1));
        clientePremium.setTipoCliente(TipoCliente.PREMIUM);
        clienteRepository.save(clientePremium);

        Producto producto = producto("Producto modificable", 8, true, false);
        producto.setVendedorId(vendedorId);
        producto.setCategorias(List.of(categoriaId));
        producto = productoRepository.save(producto);

        ProductoModificarDto cambios = new ProductoModificarDto(
                "Producto exclusivo", "Actualizado", 29.99, 5.0, 10.0, 6, true,
                null, List.of(categoriaId.toHexString()), true);
        productoService.modificarProducto(cambios, vendedorId.toHexString(), producto.getId().toHexString());

        Producto guardado = productoRepository.findById(producto.getId()).orElseThrow();
        assertThat(guardado.isSoloPremium()).isTrue();
        assertThat(guardado.getStock()).isEqualTo(6);
        assertThat(guardado.isDisponible()).isTrue();
        assertThat(productoService.obtenerCatalogo(idClienteNormal))
                .extracting(ProductoCatalogoDto::nombre)
                .contains("Producto exclusivo");
        assertThat(productoService.obtenerCatalogo(idClienteNormal).stream()
                .filter(productoCatalogo -> productoCatalogo.nombre().equals("Producto exclusivo"))
                .findFirst().orElseThrow().requierePremium()).isTrue();
        assertThat(productoService.obtenerCatalogo(idClientePremium))
                .extracting(ProductoCatalogoDto::nombre)
                .contains("Producto exclusivo");

        ProductoModificarDto quitarExclusividad = new ProductoModificarDto(
                "Producto estándar", "Actualizado", 29.99, 5.0, 10.0, 6, true,
                null, List.of(categoriaId.toHexString()), false);
        productoService.modificarProducto(
                quitarExclusividad, vendedorId.toHexString(), producto.getId().toHexString());

        assertThat(productoRepository.findById(producto.getId()).orElseThrow().isSoloPremium()).isFalse();
        assertThat(productoService.obtenerCatalogo(idClienteNormal))
                .extracting(ProductoCatalogoDto::nombre)
                .contains("Producto estándar");

        ProductoModificarDto desactivar = new ProductoModificarDto(
                "Producto estándar", "Actualizado", 29.99, 5.0, 10.0, 6, false,
                null, List.of(categoriaId.toHexString()), false);
        productoService.modificarProducto(
                desactivar, vendedorId.toHexString(), producto.getId().toHexString());

        assertThat(productoRepository.findById(producto.getId()).orElseThrow().isDisponible()).isFalse();
        assertThat(productoService.obtenerCatalogo(idClientePremium))
                .extracting(ProductoCatalogoDto::nombre)
                .doesNotContain("Producto estándar");
    }

    /**
     * Qué: Construye un producto de prueba con su marca de exclusividad.
     * Para qué: Preparar registros Mongo para comprobar el filtrado del catálogo.
     * Cómo: Asigna los campos requeridos y genera identificadores de prueba.
     */
    private Producto producto(String nombre, int stock, boolean disponible, boolean soloPremium) {
        Producto producto = new Producto();
        producto.setId(new ObjectId());
        producto.setNombre(nombre);
        producto.setPrecio(new BigDecimal("19.99"));
        producto.setStock(stock);
        producto.setDisponible(disponible);
        producto.setSoloPremium(soloPremium);
        producto.setVendedorId(new ObjectId());
        producto.setCategorias(List.of(new ObjectId()));
        producto.setFechaCreacion(Instant.now());
        return producto;
    }

    /**
     * Qué: Inserta un producto con el formato anterior, sin soloPremium.
     * Para qué: Verificar que los documentos existentes siguen apareciendo en el catálogo estándar.
     * Cómo: Añade directamente a Mongo un documento que omite ese campo.
     */
    private void insertarProductoLegadoSinMarcaPremium(String nombre, int stock, boolean disponible) {
        mongoTemplate.getCollection(COLECCION).insertOne(new Document("_id", new ObjectId())
                .append("nombre", nombre)
                .append("precio", 12.5)
                .append("stock", stock)
                .append("disponible", disponible)
                .append("vendedorId", new ObjectId())
                .append("categorias", List.of(new ObjectId()))
                .append("fechaCreacion", new Date()));
    }

    private static MockMultipartFile imagenValida() throws IOException {
        BufferedImage imagen = new BufferedImage(128, 128, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        if (!ImageIO.write(imagen, "png", salida)) {
            throw new IllegalStateException("No se pudo crear la imagen de prueba");
        }
        return new MockMultipartFile(
                "imagen", "producto.png", MediaType.IMAGE_PNG_VALUE, salida.toByteArray());
    }
}
