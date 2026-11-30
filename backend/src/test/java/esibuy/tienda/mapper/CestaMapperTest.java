package esibuy.tienda.mapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import esibuy.tienda.dto.CestaRespuestaDto;
import esibuy.tienda.model.LineaPedido;
import esibuy.tienda.model.Pedido;

class CestaMapperTest {

    private static final ObjectId ID_VENDEDOR = new ObjectId();
    private static final ObjectId ID_PRODUCTO = new ObjectId();

    @Test
    void laCestaVaciaNoTieneTiendasNiArticulos() {
        CestaRespuestaDto cesta = CestaMapper.cestaVacia();

        assertTrue(cesta.tiendas().isEmpty());
        assertEquals(0, cesta.numeroArticulos());
    }

    @Test
    void cadaCestaSeConvierteEnUnaTiendaConSuNombreYSuStock() {
        Pedido cesta = crearCesta(ID_VENDEDOR, 3);

        CestaRespuestaDto respuesta = CestaMapper.aRespuesta(
                List.of(cesta), Map.of(ID_VENDEDOR, "TechStore"), Map.of(ID_PRODUCTO, 10), Set.of());

        assertEquals(1, respuesta.tiendas().size());
        assertEquals("TechStore", respuesta.tiendas().get(0).nombreTienda());
        assertEquals(10, respuesta.tiendas().get(0).lineas().get(0).stockDisponible());
        assertEquals(3, respuesta.numeroArticulos());
    }

    @Test
    void unaTiendaSinNombreSeLlamaTiendaDesconocidaYSuProductoSinStockTieneCero() {
        CestaRespuestaDto respuesta = CestaMapper.aRespuesta(
                List.of(crearCesta(ID_VENDEDOR, 1)), Map.of(), Map.of(), Set.of());

        assertEquals("Tienda desconocida", respuesta.tiendas().get(0).nombreTienda());
        assertEquals(0, respuesta.tiendas().get(0).lineas().get(0).stockDisponible());
    }

    @Test
    void elTotalDeArticulosSumaLasCantidadesDeTodasLasTiendas() {
        ObjectId otroVendedor = new ObjectId();

        CestaRespuestaDto respuesta = CestaMapper.aRespuesta(
                List.of(crearCesta(ID_VENDEDOR, 2), crearCesta(otroVendedor, 4)), Map.of(), Map.of(), Set.of());

        assertEquals(2, respuesta.tiendas().size());
        assertEquals(6, respuesta.numeroArticulos());
    }

    @Test
    void marcaComoBloqueadoElProductoExclusivoParaUnClienteNormal() {
        CestaRespuestaDto respuesta = CestaMapper.aRespuesta(
                List.of(crearCesta(ID_VENDEDOR, 1)), Map.of(), Map.of(), Set.of(ID_PRODUCTO));

        assertTrue(respuesta.tiendas().get(0).lineas().get(0).bloqueadoPorPremium());
    }

    private Pedido crearCesta(ObjectId vendedorId, int cantidad) {
        Pedido cesta = Pedido.nuevaCesta(new ObjectId(), vendedorId);
        ReflectionTestUtils.setField(cesta, "id", new ObjectId());
        cesta.establecerLinea(new LineaPedido(ID_PRODUCTO, vendedorId, "Teclado", null,
                new BigDecimal("20.00"), BigDecimal.ZERO, cantidad));

        return cesta;
    }
}