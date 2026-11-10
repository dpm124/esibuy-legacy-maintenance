package esibuy.identidad.model;

import java.time.Instant;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Dirección de envío de un cliente (HU-04 consultar, HU-05 añadir, HU-08 modificar y HU-09 eliminar).
 *
 * Cada objeto de esta clase es un documento de la colección "direcciones" de MongoDB
 * (eso lo indica la anotación {@code @Document}): Spring Data convierte los atributos en campos
 * del documento al guardar y al leer.
 *
 * Reglas acordadas en la reunión con el profesorado:
 *  - Solo los clientes tienen direcciones (vendedores y administradores no).
 *  - Un cliente puede tener varias y todas valen igual (no hay una "principal"):
 *    al pagar un pedido elegirá cuál usar.
 *  - {@code usuarioId} es el id del usuario cliente guardado como texto, igual que en la colección "clientes".
 */
@Document(collection = "direcciones")
public class Direccion {

    // @Id: es el "_id" del documento. Lo genera MongoDB al guardar la dirección por primera vez.
    @Id
    private String id;

    // A quién pertenece la dirección. Es la clave para que cada cliente vea solo las suyas.
    private String usuarioId;

    private String calle;

    /** Texto y no número: admite valores como "12B" o "s/n". */
    private String numero;

    /** Opcional (por ejemplo "3º B"). Si no tiene, no se guarda el campo. */
    private String pisoPuerta;

    // Texto para no perder el 0 inicial de provincias como Albacete ("02001")
    private String codigoPostal;

    private String ciudad;

    private String provincia;

    // Momento en que se creó: sirve para ordenar la lista de la más reciente a la más antigua
    private Instant fechaCreacion;

    /**
     * Constructor vacío que necesita Spring Data para leer las direcciones de MongoDB:
     * primero crea el objeto vacío y luego rellena sus atributos con los datos del documento.
     */
    protected Direccion() {
        // Spring Data rellena los campos al leer el documento
    }

    /**
     * Crea una dirección nueva de un cliente con la fecha de creación actual.
     * Lo usarán el alta de direcciones (HU-05) y las pruebas.
     *
     * @param usuarioId    id del usuario cliente al que pertenece
     * @param calle        nombre de la vía
     * @param numero       número de la vía
     * @param pisoPuerta   piso, puerta o escalera (puede ser null)
     * @param codigoPostal código postal de 5 cifras
     * @param ciudad       localidad
     * @param provincia    provincia
     */
    public Direccion(String usuarioId, String calle, String numero, String pisoPuerta,
                     String codigoPostal, String ciudad, String provincia) {
        this.usuarioId = usuarioId;
        this.calle = calle;
        this.numero = numero;
        this.pisoPuerta = pisoPuerta;
        this.codigoPostal = codigoPostal;
        this.ciudad = ciudad;
        this.provincia = provincia;
        this.fechaCreacion = Instant.now();
    }

    /**
     * HU-08: cambia los datos de la dirección. El id, el cliente y la fecha de creación no cambian nunca:
     * la fecha es la que permite reconocer la dirección en la copia que guardan los pedidos.
     *
     * @param calle        nombre de la vía
     * @param numero       número de la vía
     * @param pisoPuerta   piso, puerta o escalera (puede ser null)
     * @param codigoPostal código postal de 5 cifras
     * @param ciudad       localidad
     * @param provincia    provincia
     */
    public void modificar(String calle, String numero, String pisoPuerta, String codigoPostal, String ciudad,
            String provincia) {
        this.calle = calle;
        this.numero = numero;
        this.pisoPuerta = pisoPuerta;
        this.codigoPostal = codigoPostal;
        this.ciudad = ciudad;
        this.provincia = provincia;
    }

    // Solo hay getters: una dirección guardada solo se cambia con modificar (HU-08).

    public String getId() {
        return id;
    }

    public String getUsuarioId() {
        return usuarioId;
    }

    public String getCalle() {
        return calle;
    }

    public String getNumero() {
        return numero;
    }

    public String getPisoPuerta() {
        return pisoPuerta;
    }

    public String getCodigoPostal() {
        return codigoPostal;
    }

    public String getCiudad() {
        return ciudad;
    }

    public String getProvincia() {
        return provincia;
    }

    public Instant getFechaCreacion() {
        return fechaCreacion;
    }
}
