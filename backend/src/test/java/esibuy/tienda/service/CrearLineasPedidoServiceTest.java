package esibuy.tienda.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;

import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import esibuy.tienda.model.LineaPedido;
import esibuy.tienda.model.Producto;

class CrearLineasPedidoServiceTest {

    private final CrearLineasPedidoService servicio = new CrearLineasPedidoService();

    @ParameterizedTest
    @CsvSource({
        "10, 20, false, 10",
        "10, 20, true, 30",
        "0, 5, true, 5",
        "0, 5, false, 0",
        "80, 30, true, 100"
    })
    void elDescuentoPremiumSeSumaAlEstandarSinPasarDelCien(
            String descuento, String descuentoPremium, boolean premium, String esperado) {
        Producto producto = crearProducto(descuento, descuentoPremium, 10, true);

        LineaPedido linea = servicio.crear(producto, 1, premium);

        assertEquals(0, new BigDecimal(esperado).compareTo(linea.getDescuentoAplicado()));
    }

    @Test
    void unDescuentoSinDefinirCuentaComoCero() {
        Producto producto = crearProducto(null, null, 10, true);

        LineaPedido linea = servicio.crear(producto, 2, true);

        assertEquals(0, BigDecimal.ZERO.compareTo(linea.getDescuentoAplicado()));
        assertEquals(2, linea.getCantidad());
    }

    @Test
    void laLineaCopiaLosDatosDelProducto() {
        Producto producto = crearProducto("0", "0", 10, true);

        LineaPedido linea = servicio.crear(producto, 3, false);

        assertEquals(producto.getId(), linea.getProductoId());
        assertEquals(producto.getVendedorId(), linea.getVendedorId());
        assertEquals("Teclado", linea.getNombre());
    }

    @Test
    void validarDisponibilidadRechazaUnProductoNoDisponible() {
        Producto producto = crearProducto("0", "0", 10, false);

        ResponseStatusException excepcion = assertThrows(ResponseStatusException.class,
                () -> servicio.validarDisponibilidad(producto, 1));

        assertEquals(HttpStatus.CONFLICT, excepcion.getStatusCode());
    }

    @Test
    void validarDisponibilidadRechazaUnaCantidadSuperiorAlStock() {
        Producto producto = crearProducto("0", "0", 3, true);

        ResponseStatusException excepcion = assertThrows(ResponseStatusException.class,
                () -> servicio.validarDisponibilidad(producto, 4));

        assertEquals(HttpStatus.CONFLICT, excepcion.getStatusCode());
    }

    private Producto crearProducto(String descuento, String descuentoPremium, int stock, boolean disponible) {
        Producto producto = new Producto();
        producto.setId(new ObjectId());
        producto.setVendedorId(new ObjectId());
        producto.setNombre("Teclado");
        producto.setPrecio(new BigDecimal("20.00"));
        producto.setDescuento(descuento == null ? null : new BigDecimal(descuento));
        producto.setDescuentoPremium(descuentoPremium == null ? null : new BigDecimal(descuentoPremium));
        producto.setStock(stock);
        producto.setDisponible(disponible);

        return producto;
    }
}