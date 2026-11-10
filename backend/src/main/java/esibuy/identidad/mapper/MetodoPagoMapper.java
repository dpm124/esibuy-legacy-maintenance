package esibuy.identidad.mapper;

import java.util.Locale;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

import esibuy.identidad.dto.MetodoPagoRespuesta;
import esibuy.identidad.dto.TipoMetodoPagoRespuesta;
import esibuy.identidad.model.CategoriaMetodoPago;
import esibuy.identidad.model.MetodoPago;
import esibuy.identidad.model.TipoMetodoPago;

/**
 * Convierte los métodos de pago guardados ({@code MetodoPago}) en lo que recibe el frontend
 * ({@code MetodoPagoRespuesta}) y oculta sus datos sensibles (HU-10: "sin exponer datos sensibles").
 *
 * Qué se enseña de cada categoría:
 *  - Tarjeta: "•••• 4242" (solo las 4 últimas cifras, que es lo único que se guarda).
 *  - Bizum: "••• ••• 678" (las 3 últimas cifras del teléfono).
 *  - Cartera digital (PayPal, Google Pay): "l•••@example.com" (la primera letra y el dominio del correo).
 *  - Cuenta bancaria: "ES•• •••• 1332" (el país y las 4 últimas cifras del IBAN).
 *
 * Los métodos que ocultan son públicos para poder probarlos uno a uno (MetodoPagoMapperTest).
 *
 * El titular y el IBAN de las cuentas bancarias están cifrados en la base de datos: quien llama pasa la función que
 * los descifra (en la aplicación, CifradoDatos::descifrar). Se descifran solo aquí, en el servidor, para ocultarlos;
 * el IBAN completo nunca sale de la API.
 *
 * HU-11: también convierte los tipos que ofrece la plataforma ({@code TipoMetodoPago}) en lo que recibe el
 * desplegable del formulario "Añadir método de pago" ({@code TipoMetodoPagoRespuesta}).
 */
public final class MetodoPagoMapper {

    /** Carácter que sustituye a lo que se oculta. */
    private static final String PUNTOS = "••••";
    private static final int CIFRAS_VISIBLES_TELEFONO = 3;
    private static final int CIFRAS_VISIBLES_IBAN = 4;
    /** Cualquier carácter que no sea una cifra. */
    private static final Pattern NO_CIFRAS = Pattern.compile("\\D");
    /** Cualquier carácter que no sea una letra o una cifra (espacios del IBAN). */
    private static final Pattern NO_ALFANUMERICOS = Pattern.compile("[^A-Za-z0-9]");

    /**
     * Clase de utilidad: solo tiene métodos estáticos, así que nadie debe crear objetos de ella.
     */
    private MetodoPagoMapper() {
    }

    /**
     * Pasa un método de pago guardado a su versión para el frontend, con los datos sensibles ya ocultos.
     *
     * @param metodo    método de pago leído de MongoDB
     * @param tipo      su tipo en "tiposMetodoPago" (logo y categoría); null si ese tipo ya no existe
     * @param descifrar cómo se descifran el titular y el IBAN de las cuentas bancarias (deja igual lo que no está cifrado)
     * @return los datos que se muestran al cliente
     */
    public static MetodoPagoRespuesta aRespuesta(MetodoPago metodo, TipoMetodoPago tipo,
            UnaryOperator<String> descifrar) {
        // Si el tipo ya no existe en la plataforma se sigue enseñando el método, con su nombre guardado y sin logo
        CategoriaMetodoPago categoria = tipo == null ? null : tipo.getCategoria();
        return new MetodoPagoRespuesta(
                metodo.getId(),
                metodo.getCodigoTipo(),
                tipo == null ? metodo.getTipo() : tipo.getNombre(),
                categoria == null ? null : categoria.name(),
                tipo == null ? null : tipo.getLogo(),
                // El de las tarjetas no está cifrado: descifrar lo deja igual
                descifrar.apply(metodo.getTitular()),
                detalleOculto(metodo, categoria, descifrar),
                metodo.getCaducidad());
    }

    /**
     * HU-11: pasa un tipo de la plataforma a su versión para el desplegable del formulario.
     *
     * @param tipo tipo leído de "tiposMetodoPago"
     * @return código, nombre, categoría y logo del tipo
     */
    public static TipoMetodoPagoRespuesta aTipoRespuesta(TipoMetodoPago tipo) {
        return new TipoMetodoPagoRespuesta(tipo.getCodigo(), tipo.getNombre(), tipo.getCategoria().name(),
                tipo.getLogo());
    }

    /**
     * Elige qué dato identifica el método según su categoría y lo devuelve oculto.
     *
     * @param metodo    método de pago guardado
     * @param categoria su categoría (null si el tipo ya no existe)
     * @param descifrar cómo se descifra el IBAN
     * @return el dato oculto, o null si el método no tiene ese dato
     */
    private static String detalleOculto(MetodoPago metodo, CategoriaMetodoPago categoria,
            UnaryOperator<String> descifrar) {
        if (categoria == null) {
            // Tipo desconocido: solo se enseñan las últimas cifras, que nunca son un dato sensible completo
            return ocultarTarjeta(metodo.getUltimosDigitos());
        }
        return switch (categoria) {
            case TARJETA -> ocultarTarjeta(metodo.getUltimosDigitos());
            case BIZUM -> ocultarTelefono(metodo.getTelefono());
            case CARTERA_DIGITAL -> ocultarCorreo(metodo.getCorreo());
            case CUENTA_BANCARIA -> ocultarCuenta(descifrar.apply(metodo.getIban()), metodo.getUltimosDigitos());
        };
    }

    /**
     * Oculta una tarjeta: solo se enseñan sus 4 últimas cifras.
     *
     * @param ultimosDigitos las 4 últimas cifras de la tarjeta
     * @return "•••• 4242", o null si no hay cifras
     */
    public static String ocultarTarjeta(String ultimosDigitos) {
        return estaVacio(ultimosDigitos) ? null : PUNTOS + " " + ultimosDigitos;
    }

    /**
     * Oculta un teléfono de Bizum: solo se enseñan sus 3 últimas cifras.
     *
     * @param telefono teléfono tal y como se guardó ("+34 612 345 678")
     * @return "••• ••• 678", o null si no hay teléfono
     */
    public static String ocultarTelefono(String telefono) {
        String cifras = telefono == null ? "" : NO_CIFRAS.matcher(telefono).replaceAll("");
        if (cifras.isEmpty()) {
            return null;
        }
        if (cifras.length() <= CIFRAS_VISIBLES_TELEFONO) {
            // Tan corto que enseñar sus últimas cifras sería enseñarlo entero
            return PUNTOS;
        }
        return "••• ••• " + ultimos(cifras, CIFRAS_VISIBLES_TELEFONO);
    }

    /**
     * Oculta el correo de una cartera digital: se enseñan la primera letra y el dominio, que bastan para reconocerlo.
     *
     * @param correo correo tal y como se guardó ("laura.garcia@example.com")
     * @return "l•••@example.com" (o "••••" si no parece un correo), o null si no hay correo
     */
    public static String ocultarCorreo(String correo) {
        if (estaVacio(correo)) {
            return null;
        }
        String limpio = correo.trim();
        int arroba = limpio.indexOf('@');
        // Sin arroba (o sin nada delante) no se sabe qué parte es segura de enseñar: se oculta entero
        if (arroba < 1) {
            return PUNTOS;
        }
        return limpio.charAt(0) + "•••" + limpio.substring(arroba);
    }

    /**
     * Oculta una cuenta bancaria. Si el IBAN no se ha podido descifrar (por ejemplo, porque se cifró con otra clave),
     * se enseñan solo sus últimas cifras guardadas, para que el cliente la siga reconociendo.
     *
     * @param iban           IBAN ya descifrado (null si no se ha podido)
     * @param ultimosDigitos sus 4 últimas cifras, guardadas en claro
     * @return "ES•• •••• 1332", "•••• 1332" o null si no hay ningún dato
     */
    private static String ocultarCuenta(String iban, String ultimosDigitos) {
        String oculto = ocultarIban(iban);
        return oculto != null ? oculto : ocultarTarjeta(ultimosDigitos);
    }

    /**
     * Oculta un IBAN: se enseñan el país y sus 4 últimas cifras, como hacen los bancos.
     *
     * @param iban IBAN tal y como se guardó ("ES91 2100 0418 4502 0005 1332")
     * @return "ES•• •••• 1332", o null si no hay IBAN
     */
    public static String ocultarIban(String iban) {
        String limpio = iban == null ? "" : NO_ALFANUMERICOS.matcher(iban).replaceAll("").toUpperCase(Locale.ROOT);
        if (limpio.length() <= CIFRAS_VISIBLES_IBAN) {
            // Tan corto que enseñar sus últimas cifras sería enseñarlo entero
            return limpio.isEmpty() ? null : PUNTOS;
        }
        String pais = Character.isLetter(limpio.charAt(0)) && Character.isLetter(limpio.charAt(1))
                ? limpio.substring(0, 2) : "";
        return pais + "•• " + PUNTOS + " " + ultimos(limpio, CIFRAS_VISIBLES_IBAN);
    }

    /**
     * Coge el final de un texto.
     *
     * @param texto    texto del que se cogen los últimos caracteres
     * @param cuantos  cuántos se quieren
     * @return los últimos caracteres (todos si hay menos)
     */
    private static String ultimos(String texto, int cuantos) {
        return texto.substring(Math.max(0, texto.length() - cuantos));
    }

    /**
     * Indica si un dato está vacío.
     *
     * @param texto texto que se comprueba
     * @return true si es null o solo tiene espacios
     */
    private static boolean estaVacio(String texto) {
        return texto == null || texto.isBlank();
    }
}
