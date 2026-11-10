package esibuy.identidad.model;

import java.time.Instant;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Método de pago guardado por un cliente (HU-10 consultar, HU-11 añadir, HU-13 modificar y HU-14 eliminar).
 *
 * Cada objeto es un documento de la colección "metodosPago". Reglas acordadas con el profesorado:
 *  - Solo los clientes tienen métodos de pago, y pueden tener varios, incluso del mismo tipo (dos Visa).
 *  - El tipo se elige entre los que ofrece la plataforma (colección "tiposMetodoPago").
 *  - Los datos son texto libre: no se valida su formato.
 *
 * Solo se rellenan los datos de su categoría (el resto se queda en null):
 *  - TARJETA: titular, ultimosDigitos y caducidad. Del número de la tarjeta NUNCA se guarda más que el final.
 *  - BIZUM: telefono (y ultimosDigitos, sus 3 últimas cifras).
 *  - CARTERA_DIGITAL (PayPal, Google Pay): correo.
 *  - CUENTA_BANCARIA: titular e iban, los dos CIFRADOS (CifradoDatos), y ultimosDigitos, sus 4 últimas cifras en claro.
 *
 * Los campos "tipo" y "ultimosDigitos" son además los que lee la pantalla de compra para el desplegable
 * "Método de pago" ("Visa terminada en 4242"), así que no se deben renombrar.
 */
@Document(collection = "metodosPago")
public class MetodoPago {

    /** Cifras que se guardan del final de cada número para reconocerlo sin exponerlo. */
    private static final int CIFRAS_TARJETA = 4;
    private static final int CIFRAS_TELEFONO = 3;
    private static final int CIFRAS_IBAN = 4;
    /** Cualquier carácter que no sea una cifra (espacios, guiones, letras del IBAN…). */
    private static final Pattern NO_CIFRAS = Pattern.compile("\\D");

    // @Id: el "_id" del documento, lo genera MongoDB al guardarlo
    @Id
    private String id;

    // A quién pertenece. Es la clave para que cada cliente vea solo los suyos (como en "direcciones")
    private String usuarioId;

    /** Código del tipo en "tiposMetodoPago" ("VISA", "BIZUM"…): de ahí salen su logo y su categoría. */
    private String codigoTipo;

    /** Nombre del tipo ("Visa"). Se copia aquí para que la pantalla de compra no tenga que buscarlo. */
    private String tipo;

    private String titular;

    /** Últimas cifras para reconocer el método sin exponerlo (tarjeta: 4; Bizum: 3; cuenta: 4). */
    private String ultimosDigitos;

    /** Caducidad de la tarjeta, por ejemplo "12/28". */
    private String caducidad;

    private String telefono;

    private String correo;

    private String iban;

    // Momento en que se guardó: sirve para ordenar la lista del más reciente al más antiguo
    private Instant fechaCreacion;

    /**
     * Constructor vacío que necesita Spring Data para leer los documentos de MongoDB.
     */
    protected MetodoPago() {
        // Spring Data rellena los campos al leer el documento
    }

    /**
     * Parte común de los cuatro métodos de creación de abajo: dueño, tipo y fecha de creación.
     *
     * @param usuarioId id del usuario cliente al que pertenece
     * @param tipo      tipo elegido de "tiposMetodoPago"
     */
    private MetodoPago(String usuarioId, TipoMetodoPago tipo) {
        this.usuarioId = usuarioId;
        this.codigoTipo = tipo.getCodigo();
        this.tipo = tipo.getNombre();
        this.fechaCreacion = Instant.now();
    }

    /**
     * Crea una tarjeta (Visa, Mastercard…). Del número solo se guardan las 4 últimas cifras:
     * el número entero no se guarda nunca, ni siquiera llega a ser un atributo de esta clase.
     * Lo usan el alta (HU-11, MetodoPagoService.crearMetodoPago) y las pruebas.
     *
     * @param usuarioId     id del usuario cliente al que pertenece
     * @param tipo          tipo elegido (de categoría TARJETA)
     * @param titular       titular de la tarjeta
     * @param numeroTarjeta número tal y como lo escribe el cliente (con o sin espacios)
     * @param caducidad     caducidad, por ejemplo "12/28"
     * @return la tarjeta, sin guardar todavía
     */
    public static MetodoPago tarjeta(String usuarioId, TipoMetodoPago tipo, String titular, String numeroTarjeta,
            String caducidad) {
        MetodoPago tarjeta = new MetodoPago(usuarioId, tipo);
        tarjeta.titular = titular;
        tarjeta.ultimosDigitos = ultimasCifras(numeroTarjeta, CIFRAS_TARJETA);
        tarjeta.caducidad = caducidad;
        return tarjeta;
    }

    /**
     * Crea una cuenta de Bizum. Se guardan el teléfono y sus 3 últimas cifras (para el desplegable de la compra).
     *
     * @param usuarioId id del usuario cliente al que pertenece
     * @param tipo      tipo elegido (de categoría BIZUM)
     * @param telefono  teléfono de la cuenta de Bizum
     * @return la cuenta de Bizum, sin guardar todavía
     */
    public static MetodoPago bizum(String usuarioId, TipoMetodoPago tipo, String telefono) {
        MetodoPago bizum = new MetodoPago(usuarioId, tipo);
        bizum.telefono = telefono;
        bizum.ultimosDigitos = ultimasCifras(telefono, CIFRAS_TELEFONO);
        return bizum;
    }

    /**
     * Crea una cartera digital (PayPal, Google Pay), que solo necesita el correo de la cuenta.
     *
     * @param usuarioId id del usuario cliente al que pertenece
     * @param tipo      tipo elegido (de categoría CARTERA_DIGITAL)
     * @param correo    correo de la cuenta
     * @return la cartera digital, sin guardar todavía
     */
    public static MetodoPago carteraDigital(String usuarioId, TipoMetodoPago tipo, String correo) {
        MetodoPago cartera = new MetodoPago(usuarioId, tipo);
        cartera.correo = correo;
        return cartera;
    }

    /**
     * Crea una cuenta bancaria. El titular y el IBAN se guardan CIFRADOS: en la base de datos no se pueden leer.
     * Las 4 últimas cifras del IBAN se sacan antes de cifrarlo y se guardan en claro, porque son las que enseñan
     * la lista ("ES•• •••• 1332") y la pantalla de compra ("Cuenta bancaria terminada en 1332").
     *
     * @param usuarioId id del usuario cliente al que pertenece
     * @param tipo      tipo elegido (de categoría CUENTA_BANCARIA)
     * @param titular   titular de la cuenta, en claro
     * @param iban      IBAN, en claro
     * @param cifrar    cómo se cifra cada dato (en la aplicación, CifradoDatos::cifrar)
     * @return la cuenta bancaria, sin guardar todavía
     */
    public static MetodoPago cuentaBancaria(String usuarioId, TipoMetodoPago tipo, String titular, String iban,
            UnaryOperator<String> cifrar) {
        MetodoPago cuenta = new MetodoPago(usuarioId, tipo);
        cuenta.ultimosDigitos = ultimasCifras(iban, CIFRAS_IBAN);
        cuenta.titular = cifrar.apply(titular);
        cuenta.iban = cifrar.apply(iban);
        return cuenta;
    }

    /**
     * Saca las últimas cifras de un texto, sin espacios ni símbolos ("4242 4242 4242 1881" → "1881").
     *
     * @param texto    número escrito por el cliente (puede ser null)
     * @param cuantas  cuántas cifras se quieren
     * @return las últimas cifras (menos si no hay tantas) o null si no hay ninguna
     */
    private static String ultimasCifras(String texto, int cuantas) {
        String cifras = texto == null ? "" : NO_CIFRAS.matcher(texto).replaceAll("");
        if (cifras.isEmpty()) {
            return null;
        }
        return cifras.substring(Math.max(0, cifras.length() - cuantas));
    }

    /**
     * HU-13: cambia los datos de una tarjeta. El tipo, el dueño y la fecha de creación no cambian.
     * Si no llega número nuevo (null), se conservan sus últimas cifras; si llega, solo se guardan sus 4 últimas.
     *
     * @param titular       titular nuevo
     * @param numeroTarjeta número nuevo, o null para mantener el que tenía
     * @param caducidad     caducidad nueva, por ejemplo "12/28"
     * @return esta misma tarjeta, ya modificada (sin guardar todavía)
     */
    public MetodoPago modificarTarjeta(String titular, String numeroTarjeta, String caducidad) {
        this.titular = titular;
        if (numeroTarjeta != null) {
            this.ultimosDigitos = ultimasCifras(numeroTarjeta, CIFRAS_TARJETA);
        }
        this.caducidad = caducidad;
        return this;
    }

    /**
     * HU-13: cambia el teléfono de una cuenta de Bizum (y sus 3 últimas cifras).
     *
     * @param telefono teléfono nuevo, o null para mantener el que tenía
     * @return esta misma cuenta de Bizum (sin guardar todavía)
     */
    public MetodoPago modificarBizum(String telefono) {
        if (telefono != null) {
            this.telefono = telefono;
            this.ultimosDigitos = ultimasCifras(telefono, CIFRAS_TELEFONO);
        }
        return this;
    }

    /**
     * HU-13: cambia el correo de una cartera digital.
     *
     * @param correo correo nuevo, o null para mantener el que tenía
     * @return esta misma cartera digital (sin guardar todavía)
     */
    public MetodoPago modificarCarteraDigital(String correo) {
        if (correo != null) {
            this.correo = correo;
        }
        return this;
    }

    /**
     * HU-13: cambia los datos de una cuenta bancaria. El titular y el IBAN se vuelven a guardar CIFRADOS, y del IBAN
     * nuevo se sacan sus 4 últimas cifras antes de cifrarlo (como al crearla).
     *
     * @param titular titular nuevo, en claro
     * @param iban    IBAN nuevo en claro, o null para mantener el que tenía
     * @param cifrar  cómo se cifra cada dato (en la aplicación, CifradoDatos::cifrar)
     * @return esta misma cuenta bancaria (sin guardar todavía)
     */
    public MetodoPago modificarCuentaBancaria(String titular, String iban, UnaryOperator<String> cifrar) {
        this.titular = cifrar.apply(titular);
        if (iban != null) {
            this.ultimosDigitos = ultimasCifras(iban, CIFRAS_IBAN);
            this.iban = cifrar.apply(iban);
        }
        return this;
    }

    // Getters: el resto de cambios solo se hacen con los métodos de arriba (HU-13).

    /** @return id del documento en MongoDB */
    public String getId() {
        return id;
    }

    /** @return id del usuario cliente al que pertenece */
    public String getUsuarioId() {
        return usuarioId;
    }

    /** @return código del tipo, por ejemplo "VISA" */
    public String getCodigoTipo() {
        return codigoTipo;
    }

    /** @return nombre del tipo, por ejemplo "Visa" */
    public String getTipo() {
        return tipo;
    }

    /** @return titular de la tarjeta, o de la cuenta (cifrado); null en Bizum y en las carteras digitales */
    public String getTitular() {
        return titular;
    }

    /** @return últimas cifras de la tarjeta, del teléfono o del IBAN (null en las carteras digitales) */
    public String getUltimosDigitos() {
        return ultimosDigitos;
    }

    /** @return caducidad de la tarjeta (null si no es tarjeta) */
    public String getCaducidad() {
        return caducidad;
    }

    /** @return teléfono de Bizum (null si no es Bizum) */
    public String getTelefono() {
        return telefono;
    }

    /** @return correo de la cartera digital (null si no es una cartera digital) */
    public String getCorreo() {
        return correo;
    }

    /** @return IBAN de la cuenta bancaria, cifrado (null si no es cuenta bancaria) */
    public String getIban() {
        return iban;
    }

    /** @return momento en que se guardó */
    public Instant getFechaCreacion() {
        return fechaCreacion;
    }
}
