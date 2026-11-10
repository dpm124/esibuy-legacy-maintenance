package esibuy.tienda.service;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;

import org.bson.types.ObjectId;
import org.springframework.stereotype.Service;

import esibuy.tienda.dto.FiltroCatalogoDto;
import esibuy.tienda.dto.ProductoCatalogoDto;
import esibuy.tienda.dto.ResumenValoracionDto;
import esibuy.tienda.model.ListaProductos;
import esibuy.tienda.repository.ListaProductosRepository;
import esibuy.tienda.repository.ValoracionResumenRepository;

/**
 * HU-16: busca y filtra el catálogo de un cliente.
 *
 * Qué: a partir del catálogo que ya ve el cliente, devuelve solo los productos
 * que cumplen los criterios
 * elegidos (nombre, categoría, precio, valoración, disponibilidad y favoritos),
 * pudiéndose combinar.
 * Para qué: que el cliente encuentre lo que busca sin salir del catálogo
 * (condiciones de satisfacción de la HU-16).
 * Cómo: NO vuelve a decidir qué productos puede ver el cliente: reutiliza
 * {@link ProductoService#obtenerCatalogo}
 * (que ya aplica el acceso de la HU-15: activos, con stock y el marcado de los
 * exclusivos Premium) y, sobre esa
 * lista, va descartando los que no cumplen cada filtro activo. Así hay una
 * única fuente de verdad del acceso y
 * esta clase solo añade el filtrado.
 */
@Service
public class BusquedaCatalogoService {

    private final ProductoService productoService;
    private final ValoracionResumenRepository valoracionResumenRepository;
    private final ListaProductosRepository listaProductosRepository;

    /**
     * Qué: recibe las piezas que necesita para filtrar.
     * Para qué: Spring las inyecta al crear el servicio (inyección de
     * dependencias).
     * Cómo: guarda el servicio de catálogo (acceso y datos base), el de medias de
     * valoración (filtro por estrellas)
     * y el repositorio de listas (para saber cuáles son los favoritos del cliente).
     *
     * @param productoService             catálogo accesible del cliente (reutiliza
     *                                    el acceso de la HU-15)
     * @param valoracionResumenRepository medias de valoración por producto (HU-19)
     * @param listaProductosRepository    listas del cliente, para la lista de
     *                                    favoritos (HU-30)
     */
    public BusquedaCatalogoService(
            ProductoService productoService,
            ValoracionResumenRepository valoracionResumenRepository,
            ListaProductosRepository listaProductosRepository) {
        this.productoService = productoService;
        this.valoracionResumenRepository = valoracionResumenRepository;
        this.listaProductosRepository = listaProductosRepository;
    }

    /**
     * Qué: devuelve los productos del catálogo del cliente que cumplen todos los
     * filtros activos.
     * Para qué: resolver la búsqueda y el filtrado de la HU-16 en una sola llamada.
     * Cómo: parte del catálogo accesible (ProductoService) y aplica los filtros de
     * más barato a más caro: primero
     * los que miran un campo que ya está en memoria (nombre, categoría, precio,
     * disponibilidad) y, solo sobre
     * los que han sobrevivido, los que necesitan ir a la base de datos (favoritos
     * una vez, valoración por
     * producto). Si no se pasa ningún filtro, devuelve el catálogo completo. La
     * lista puede quedar vacía, y es
     * una respuesta válida: el frontend mostrará su mensaje informativo.
     *
     * @param idCliente id del usuario (cliente) de la sesión
     * @param filtro    criterios elegidos; los campos a null (o soloFavoritos a
     *                  false) no se aplican
     * @return los productos que cumplen los criterios, en el mismo orden que el
     *         catálogo
     */
    public List<ProductoCatalogoDto> buscar(String idCliente, FiltroCatalogoDto filtro) {
        List<ProductoCatalogoDto> catalogo = productoService.obtenerCatalogo(idCliente);

        Predicate<ProductoCatalogoDto> condiciones = porNombre(filtro.nombre())
                .and(porCategoria(filtro.categoria()))
                .and(porPrecioMinimo(filtro.precioMin()))
                .and(porPrecioMaximo(filtro.precioMax()))
                .and(porDisponibilidad(filtro.disponibilidad()))
                .and(porFavoritos(idCliente, filtro.soloFavoritos()))
                .and(porValoracionMinima(filtro.valoracionMin()));

        return catalogo.stream().filter(condiciones).toList();
    }

    /**
     * Qué: filtro de búsqueda por nombre.
     * Para qué: condición «el cliente puede buscar productos por su nombre».
     * Cómo: compara sin distinguir mayúsculas ni acentos y acepta coincidencias
     * parciales (texto contenido), para
     * que «cafe» encuentre «Cafetera de Café». Si el texto es null o está en
     * blanco, no filtra nada.
     *
     * @param nombre texto buscado
     * @return condición que cumple cada producto cuyo nombre contiene el texto
     */
    private Predicate<ProductoCatalogoDto> porNombre(String nombre) {
        if (estaEnBlanco(nombre)) {
            return producto -> true;
        }
        String buscado = normalizar(nombre);
        return producto -> normalizar(producto.nombre()).contains(buscado);
    }

    /**
     * Qué: filtro por categoría.
     * Para qué: parte de «filtrar los productos por categoría».
     * Cómo: deja pasar los productos que tienen esa categoría entre las suyas
     * (comparando sin mayúsculas ni
     * acentos). Si no se indica categoría, no filtra.
     *
     * @param categoria nombre de la categoría elegida
     * @return condición que cumple cada producto que pertenece a esa categoría
     */
    private Predicate<ProductoCatalogoDto> porCategoria(String categoria) {
        if (estaEnBlanco(categoria)) {
            return producto -> true;
        }
        String buscada = normalizar(categoria);
        return producto -> producto.categorias().stream()
                .anyMatch(nombre -> normalizar(nombre).equals(buscada));
    }

    /**
     * Qué: filtro de precio mínimo (incluido).
     * Para qué: parte de «filtrar los productos por precio».
     * Cómo: deja pasar los productos cuyo precio es mayor o igual que el mínimo. Si
     * no se indica, no filtra.
     *
     * @param precioMin precio mínimo
     * @return condición que cumple cada producto con precio &gt;= precioMin
     */
    private Predicate<ProductoCatalogoDto> porPrecioMinimo(BigDecimal precioMin) {
        if (precioMin == null) {
            return producto -> true;
        }
        return producto -> producto.precio() != null && producto.precio().compareTo(precioMin) >= 0;
    }

    /**
     * Qué: filtro de precio máximo (incluido).
     * Para qué: parte de «filtrar los productos por precio».
     * Cómo: deja pasar los productos cuyo precio es menor o igual que el máximo. Si
     * no se indica, no filtra.
     *
     * @param precioMax precio máximo
     * @return condición que cumple cada producto con precio &lt;= precioMax
     */
    private Predicate<ProductoCatalogoDto> porPrecioMaximo(BigDecimal precioMax) {
        if (precioMax == null) {
            return producto -> true;
        }
        return producto -> producto.precio() != null && producto.precio().compareTo(precioMax) <= 0;
    }

    /**
     * Qué: filtro por disponibilidad.
     * Para qué: filtrar los productos por disponibilidad. En el catálogo todos
     * los productos están disponibles
     * (activos y con stock), así que el dato de disponibilidad que se le enseña al
     * cliente es el aviso de poco
     * stock; este filtro usa precisamente ese aviso.
     * Cómo: "HOLGADO" deja solo los que NO tienen el aviso «¡Poco stock!»; "POCO"
     * deja solo los que sí lo tienen;
     * cualquier otro valor (incluido null) no filtra.
     *
     * @param disponibilidad "HOLGADO", "POCO" o null
     * @return condición que cumple cada producto según su nivel de stock
     */
    private Predicate<ProductoCatalogoDto> porDisponibilidad(String disponibilidad) {
        if (FiltroCatalogoDto.DISPONIBILIDAD_HOLGADO.equals(disponibilidad)) {
            return producto -> !producto.pocoStock();
        }
        if (FiltroCatalogoDto.DISPONIBILIDAD_POCO.equals(disponibilidad)) {
            return ProductoCatalogoDto::pocoStock;
        }
        return producto -> true;
    }

    /**
     * Qué: filtro «solo mis favoritos».
     * Para qué: condición «el cliente puede activar un filtro para mostrar
     * únicamente sus productos favoritos».
     * Cómo: si está activo, lee UNA sola vez la lista de favoritos del cliente y
     * deja pasar solo los productos cuyo
     * id esté en ella; si el cliente no tiene lista de favoritos, no pasa ninguno.
     * Si no está activo, no filtra.
     * La lectura se hace aquí (y no por producto) para no repetir la consulta en
     * cada comparación.
     *
     * @param idCliente     id del usuario (cliente)
     * @param soloFavoritos true si el filtro está activado
     * @return condición que cumple cada producto favorito del cliente
     */
    private Predicate<ProductoCatalogoDto> porFavoritos(String idCliente, boolean soloFavoritos) {
        if (!soloFavoritos) {
            return producto -> true;
        }
        Set<String> idsFavoritos = listaProductosRepository
                .findByUsuarioIdAndEsFavoritosTrue(idCliente)
                .map(ListaProductos::getProductosId)
                .map(Set::copyOf)
                .orElseGet(Set::of);
        return producto -> idsFavoritos.contains(producto.id());
    }

    /**
     * Qué: filtro por valoración media mínima.
     * Para qué: parte de «filtrar los productos por valoración».
     * Cómo: deja pasar los productos cuya media de estrellas (HU-19) es mayor o
     * igual que el mínimo pedido. Un
     * producto sin valoraciones (media nula) no cumple ningún mínimo positivo, así
     * que se descarta. Si no se
     * pide valoración (null o 0), no filtra, y así se evita ir a la base de datos
     * por cada producto.
     *
     * @param valoracionMin valoración media mínima en estrellas (1 a 5), o null/0
     *                      para no filtrar
     * @return condición que cumple cada producto suficientemente valorado
     */
    private Predicate<ProductoCatalogoDto> porValoracionMinima(Integer valoracionMin) {
        if (valoracionMin == null || valoracionMin <= 0) {
            return producto -> true;
        }
        return producto -> {
            ResumenValoracionDto resumen = valoracionResumenRepository.resumenDeProducto(new ObjectId(producto.id()));
            return resumen.media() != null && resumen.media() >= valoracionMin;
        };
    }

    /**
     * Qué: indica si un texto es nulo o solo espacios.
     * Para qué: tratar igual «sin filtro» y «filtro vacío».
     * Cómo: comprueba null y, si no, que al quitar espacios no quede nada.
     *
     * @param texto texto a comprobar
     * @return true si no hay texto útil
     */
    private static boolean estaEnBlanco(String texto) {
        return texto == null || texto.isBlank();
    }

    /**
     * Qué: deja un texto en minúsculas y sin acentos.
     * Para qué: comparar nombres y categorías sin que las mayúsculas o las tildes
     * cambien el resultado.
     * Cómo: descompone los acentos con Normalizer, borra las marcas diacríticas y
     * pasa a minúsculas; recorta los
     * espacios de los extremos. Usa Locale.ROOT para que el paso a minúsculas sea
     * siempre igual.
     *
     * @param texto texto original
     * @return el mismo texto en minúsculas, sin acentos y recortado
     */
    private static String normalizar(String texto) {
        String sinAcentos = Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "");
        return sinAcentos.trim().toLowerCase(Locale.ROOT);
    }
}
