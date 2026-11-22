package esibuy.tienda.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ProductoTest {

    @Test
    @DisplayName("El producto no queda disponible al establecer stock cero")
    void setStock_cero_fuerzaNoDisponible() {
        Producto producto = new Producto();
        producto.setStock(5);
        producto.setDisponible(true);

        producto.setStock(0);

        assertThat(producto.isDisponible()).isFalse();
    }

    @Test
    @DisplayName("No se puede activar un producto con stock negativo")
    void setDisponible_trueConStockNegativo_fuerzaNoDisponible() {
        Producto producto = new Producto();
        producto.setStock(-1);

        producto.setDisponible(true);

        assertThat(producto.isDisponible()).isFalse();
    }
}
