package esibuy.identidad.model;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/**
 * HU-05: las 52 provincias españolas y el número con el que empiezan sus códigos postales
 * (por ejemplo, todos los de Ciudad Real empiezan por 13).
 *
 * Sirve para comprobar que la provincia de una dirección es real y que su código postal es de esa provincia.
 * Es la misma lista que usa el desplegable del formulario (frontend/.../formulario-direccion/provincias.ts).
 */
public enum ProvinciaEspanola {
    ALAVA("01", "Álava"),
    ALBACETE("02", "Albacete"),
    ALICANTE("03", "Alicante"),
    ALMERIA("04", "Almería"),
    AVILA("05", "Ávila"),
    BADAJOZ("06", "Badajoz"),
    ILLES_BALEARS("07", "Illes Balears"),
    BARCELONA("08", "Barcelona"),
    BURGOS("09", "Burgos"),
    CACERES("10", "Cáceres"),
    CADIZ("11", "Cádiz"),
    CASTELLON("12", "Castellón"),
    CIUDAD_REAL("13", "Ciudad Real"),
    CORDOBA("14", "Córdoba"),
    A_CORUNA("15", "A Coruña"),
    CUENCA("16", "Cuenca"),
    GIRONA("17", "Girona"),
    GRANADA("18", "Granada"),
    GUADALAJARA("19", "Guadalajara"),
    GIPUZKOA("20", "Gipuzkoa"),
    HUELVA("21", "Huelva"),
    HUESCA("22", "Huesca"),
    JAEN("23", "Jaén"),
    LEON("24", "León"),
    LLEIDA("25", "Lleida"),
    LA_RIOJA("26", "La Rioja"),
    LUGO("27", "Lugo"),
    MADRID("28", "Madrid"),
    MALAGA("29", "Málaga"),
    MURCIA("30", "Murcia"),
    NAVARRA("31", "Navarra"),
    OURENSE("32", "Ourense"),
    ASTURIAS("33", "Asturias"),
    PALENCIA("34", "Palencia"),
    LAS_PALMAS("35", "Las Palmas"),
    PONTEVEDRA("36", "Pontevedra"),
    SALAMANCA("37", "Salamanca"),
    SANTA_CRUZ_DE_TENERIFE("38", "Santa Cruz de Tenerife"),
    CANTABRIA("39", "Cantabria"),
    SEGOVIA("40", "Segovia"),
    SEVILLA("41", "Sevilla"),
    SORIA("42", "Soria"),
    TARRAGONA("43", "Tarragona"),
    TERUEL("44", "Teruel"),
    TOLEDO("45", "Toledo"),
    VALENCIA("46", "Valencia"),
    VALLADOLID("47", "Valladolid"),
    BIZKAIA("48", "Bizkaia"),
    ZAMORA("49", "Zamora"),
    ZARAGOZA("50", "Zaragoza"),
    CEUTA("51", "Ceuta"),
    MELILLA("52", "Melilla");

    private final String codigo;
    private final String nombre;

    /**
     * @param codigo dos primeras cifras de los códigos postales de la provincia
     * @param nombre nombre tal y como se guarda y se muestra
     */
    ProvinciaEspanola(String codigo, String nombre) {
        this.codigo = codigo;
        this.nombre = nombre;
    }

    public String getCodigo() {
        return codigo;
    }

    public String getNombre() {
        return nombre;
    }

    /**
     * Indica si un código postal es de esta provincia (sus dos primeras cifras son el código de la provincia).
     *
     * @param codigoPostal código postal de 5 cifras
     * @return true si empieza por el código de esta provincia
     */
    public boolean esDelCodigoPostal(String codigoPostal) {
        return codigoPostal != null && codigoPostal.startsWith(codigo);
    }

    /**
     * Busca una provincia por su nombre, sin distinguir mayúsculas, tildes ni espacios de los extremos
     * ("ciudad real" y "Ciudad Real" son la misma).
     *
     * @param nombre nombre recibido (puede ser null)
     * @return la provincia, o vacío si no es una de las 52
     */
    public static Optional<ProvinciaEspanola> buscarPorNombre(String nombre) {
        if (nombre == null) {
            return Optional.empty();
        }
        String buscado = simplificar(nombre);
        return Arrays.stream(values())
                .filter(provincia -> simplificar(provincia.nombre).equals(buscado))
                .findFirst();
    }

    /**
     * Quita tildes, mayúsculas y espacios de los extremos para comparar nombres ("Ávila" → "avila").
     *
     * @param texto nombre original
     * @return el nombre simplificado
     */
    private static String simplificar(String texto) {
        String sinTildes = Normalizer.normalize(texto.trim(), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return sinTildes.toLowerCase(Locale.ROOT);
    }
}
