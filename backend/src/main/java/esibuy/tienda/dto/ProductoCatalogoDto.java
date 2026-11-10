package esibuy.tienda.dto;

import java.math.BigDecimal;
import java.util.List;

public record ProductoCatalogoDto(
        String id,
        String nombre,
        BigDecimal precio,
        String imagen,
        List<String> categorias,
        boolean pocoStock,
        boolean requierePremium,
        Double mediaValoracion) {

    /**
     * Qué: Conserva el constructor del DTO anterior a las valoraciones.
     * Para qué: Mantener compatibles los consumidores y pruebas que no necesitan
     * valoraciones.
     * Cómo: Delega en el constructor principal con media nula.
     */
    public ProductoCatalogoDto(
            String id,
            String nombre,
            BigDecimal precio,
            String imagen,
            List<String> categorias,
            boolean pocoStock,
            boolean requierePremium) {
        this(id, nombre, precio, imagen, categorias, pocoStock, requierePremium, null);
    }

    public ProductoCatalogoDto(
            String id,
            String nombre,
            BigDecimal precio,
            String imagen,
            List<String> categorias,
            boolean pocoStock) {
        this(id, nombre, precio, imagen, categorias, pocoStock, false);
    }

    /**
     * Qué: Conserva el constructor previo del DTO del catálogo.
     * Para qué: Mantener compatibles los consumidores que solo usan los datos
     * básicos.
     * Cómo: Completa categorías y aviso de stock con valores vacíos y false.
     */
    public ProductoCatalogoDto(String id, String nombre, BigDecimal precio, String imagen) {
        this(id, nombre, precio, imagen, List.of(), false, false);
    }
}