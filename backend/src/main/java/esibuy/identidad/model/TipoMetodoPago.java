package esibuy.identidad.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Método de pago que ofrece la plataforma (Visa, Mastercard, Bizum, PayPal…). HU-10 y HU-11.
 *
 * Cada objeto es un documento de la colección "tiposMetodoPago". En la reunión con el profesorado se acordó
 * que los métodos disponibles se guardan en la base de datos y que, al añadir uno (HU-11), el cliente solo
 * puede elegir de esta lista: no se inventa métodos nuevos.
 *
 * Los 6 tipos de la plataforma los crea el backend al arrancar si faltan (identidad/config/CargaTiposMetodoPago).
 * Para ofrecer un método nuevo de una categoría que ya existe (por ejemplo, otra marca de tarjeta) basta
 * con añadir un documento: no hay que tocar el código.
 */
@Document(collection = "tiposMetodoPago")
public class TipoMetodoPago {

    // @Id: el "_id" del documento, lo genera MongoDB
    @Id
    private String id;

    /** Código fijo del tipo ("VISA", "BIZUM"…). Es lo que guarda cada método de pago para saber de qué tipo es. */
    private String codigo;

    /** Nombre que ve el cliente ("Visa", "Cuenta bancaria"…). */
    private String nombre;

    /** Familia del tipo: decide qué datos se piden y cómo se ocultan. */
    private CategoriaMetodoPago categoria;

    /** Ruta de su imagen en el backend, por ejemplo "/imagenes/metodos-pago/visa.svg". */
    private String logo;

    /** Posición en la lista de la HU-11 (1 = la primera). */
    private int orden;

    /** Si es false, ya no se ofrece para añadirlo (los métodos guardados de ese tipo se siguen viendo). */
    private boolean activo;

    /**
     * Constructor vacío que necesita Spring Data para leer los documentos de MongoDB.
     */
    protected TipoMetodoPago() {
        // Spring Data rellena los campos al leer el documento
    }

    /**
     * Crea un tipo de método de pago activo. Lo usan CargaTiposMetodoPago, al arrancar, y las pruebas.
     *
     * @param codigo    código fijo, por ejemplo "VISA"
     * @param nombre    nombre que ve el cliente
     * @param categoria familia del tipo
     * @param logo      ruta de su imagen en el backend
     * @param orden     posición en la lista
     */
    public TipoMetodoPago(String codigo, String nombre, CategoriaMetodoPago categoria, String logo, int orden) {
        this.codigo = codigo;
        this.nombre = nombre;
        this.categoria = categoria;
        this.logo = logo;
        this.orden = orden;
        this.activo = true;
    }

    /** @return id del documento en MongoDB */
    public String getId() {
        return id;
    }

    /** @return código fijo del tipo, por ejemplo "VISA" */
    public String getCodigo() {
        return codigo;
    }

    /** @return nombre que ve el cliente */
    public String getNombre() {
        return nombre;
    }

    /** @return familia del tipo */
    public CategoriaMetodoPago getCategoria() {
        return categoria;
    }

    /** @return ruta de su imagen en el backend */
    public String getLogo() {
        return logo;
    }

    /** @return posición en la lista */
    public int getOrden() {
        return orden;
    }

    /** @return true si se ofrece al añadir un método de pago */
    public boolean isActivo() {
        return activo;
    }
}
