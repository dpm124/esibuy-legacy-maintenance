package esibuy.tienda.dto;

import java.math.BigDecimal;

/**
 * HU-16: criterios con los que un cliente busca y filtra el catálogo.
 *
 * Qué: agrupa en un solo objeto todos los filtros que puede aplicar el cliente
 * (búsqueda por nombre,
 * categoría, rango de precio, valoración mínima, disponibilidad y "solo
 * favoritos").
 * Para qué: pasar los criterios de la petición al servicio de una sola vez.
 * Cómo: es un record inmutable. Cualquier campo a null (o soloFavoritos a
 * false) significa "ese filtro no se
 * aplica"; así, un filtro vacío equivale a pedir el catálogo completo.
 *
 * @param nombre         texto a buscar dentro del nombre del producto; null o
 *                       en blanco = no se busca por nombre
 * @param categoria      nombre exacto de la categoría a mostrar; null o en
 *                       blanco = todas las categorías
 * @param precioMin      precio mínimo (incluido); null = sin límite inferior
 * @param precioMax      precio máximo (incluido); null = sin límite superior
 * @param valoracionMin  valoración media mínima en estrellas (1 a 5); null o 0
 *                       = no se filtra por valoración
 * @param disponibilidad "HOLGADO" (sin aviso de poco stock) o "POCO" (con el
 *                       aviso «¡Poco stock!»); null = cualquiera
 * @param soloFavoritos  true para mostrar únicamente los productos favoritos
 *                       del cliente
 */
public record FiltroCatalogoDto(
        String nombre,
        String categoria,
        BigDecimal precioMin,
        BigDecimal precioMax,
        Integer valoracionMin,
        String disponibilidad,
        boolean soloFavoritos) {

    /**
     * Valor de {@link #disponibilidad} para pedir solo productos con stock holgado
     * (sin aviso de poco stock).
     */
    public static final String DISPONIBILIDAD_HOLGADO = "HOLGADO";

    /**
     * Valor de {@link #disponibilidad} para pedir solo productos con el aviso
     * «¡Poco stock!».
     */
    public static final String DISPONIBILIDAD_POCO = "POCO";
}
