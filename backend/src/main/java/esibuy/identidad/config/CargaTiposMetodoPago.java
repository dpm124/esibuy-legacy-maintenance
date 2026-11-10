package esibuy.identidad.config;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

import esibuy.identidad.model.CategoriaMetodoPago;
import esibuy.identidad.model.TipoMetodoPago;
import esibuy.identidad.repository.TipoMetodoPagoRepository;

/**
 * HU-10 y HU-11: crea, al arrancar el backend, los tipos de método de pago que ofrece la plataforma.
 *
 * Qué: deja en la colección "tiposMetodoPago" los 6 tipos de ESIBuy (Visa, Mastercard, Bizum, PayPal, Google Pay
 * y cuenta bancaria) y se asegura de que el código de cada tipo sea único.
 * Para qué: que cada miembro del equipo y el servidor de Render tengan el mismo catálogo sin ejecutar ningún
 * script. Sin estos tipos, el desplegable de «Añadir método de pago» (HU-11) sale vacío.
 * Cómo: Spring ejecuta run() una vez, justo después de arrancar (por ser un ApplicationRunner). Lee los códigos que
 * ya hay y guarda solo los tipos que faltan. No modifica ni borra ningún tipo que ya exista: si en la base de datos
 * se ha retirado un tipo (activo = false) o se le ha cambiado el logo, se respeta. Por eso se puede ejecutar en cada
 * arranque sin sobrescribir los datos existentes.
 * Si MongoDB falla, lo escribe en el log y el backend arranca igual: lo único que faltaría sería el catálogo.
 */
@Component
public class CargaTiposMetodoPago implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(CargaTiposMetodoPago.class);

    /** Ruta pública de los logos: están en backend/src/main/resources/static/imagenes/metodos-pago/. */
    static final String CARPETA_LOGOS = "/imagenes/metodos-pago/";

    /** Campo de TipoMetodoPago que identifica cada tipo ("VISA", "BIZUM"…) y que tiene que ser único. */
    private static final String CAMPO_CODIGO = "codigo";

    private final TipoMetodoPagoRepository tipoMetodoPagoRepository;
    private final MongoTemplate mongoTemplate;

    /**
     * Qué: recibe lo que necesita para leer y escribir la colección "tiposMetodoPago".
     * Para qué: Spring crea esta clase al arrancar y le pasa sus dependencias (inyección de dependencias).
     * Cómo: guarda el repositorio (para leer y guardar tipos) y MongoTemplate (para crear el índice).
     *
     * @param tipoMetodoPagoRepository acceso a la colección "tiposMetodoPago"
     * @param mongoTemplate            acceso genérico a MongoDB, para el índice único del código
     */
    public CargaTiposMetodoPago(TipoMetodoPagoRepository tipoMetodoPagoRepository, MongoTemplate mongoTemplate) {
        this.tipoMetodoPagoRepository = tipoMetodoPagoRepository;
        this.mongoTemplate = mongoTemplate;
    }

    /**
     * Qué: prepara el catálogo de tipos de método de pago al arrancar el backend.
     * Para qué: que nadie tenga que acordarse de ejecutar el script para poder añadir métodos de pago.
     * Cómo: primero asegura el índice único del código y después crea los tipos que falten. Un fallo de MongoDB
     *     (DataAccessException) se escribe en el log como aviso y no para el arranque.
     *
     * @param argumentos argumentos de arranque de la aplicación (no se usan)
     */
    @Override
    public void run(ApplicationArguments argumentos) {
        try {
            asegurarCodigoUnico();
            List<String> creados = crearTiposQueFalten();
            if (!creados.isEmpty()) {
                log.info("Tipos de método de pago creados al arrancar: {}", creados);
            }
        } catch (DataAccessException excepcion) {
            log.warn("No se pudieron preparar los tipos de método de pago. El resto del backend funciona, pero no "
                    + "se podrán añadir métodos de pago hasta que existan", excepcion);
        }
    }

    /**
     * Qué: guarda los tipos de la plataforma que todavía no están en la base de datos.
     * Para qué: completar el catálogo sin tocar lo que ya hay.
     * Cómo: reúne los códigos que ya existen, se queda con los tipos de tiposDeLaPlataforma() cuyo código no
     *     está y los guarda todos de una vez. Si no falta ninguno, no escribe nada.
     *
     * @return los códigos de los tipos creados, en orden (lista vacía si ya estaban todos)
     */
    List<String> crearTiposQueFalten() {
        Set<String> existentes = tipoMetodoPagoRepository.findAll().stream()
                .map(TipoMetodoPago::getCodigo)
                .collect(Collectors.toSet());

        List<TipoMetodoPago> faltan = tiposDeLaPlataforma().stream()
                .filter(tipo -> !existentes.contains(tipo.getCodigo()))
                .toList();

        if (!faltan.isEmpty()) {
            tipoMetodoPagoRepository.saveAll(faltan);
        }
        return faltan.stream().map(TipoMetodoPago::getCodigo).toList();
    }

    /**
     * Qué: crea en MongoDB el índice único del campo "codigo".
     * Para qué: que nunca haya dos tipos con el mismo código, aunque el backend arranque dos veces a la vez. Si los
     *     hubiera, la HU-11 no sabría cuál usar.
     * Cómo: con indexOps().createIndex() sobre codigo; si ya existe, MongoDB no hace nada.
     */
    private void asegurarCodigoUnico() {
        mongoTemplate.indexOps(TipoMetodoPago.class)
                .createIndex(new Index().on(CAMPO_CODIGO, Sort.Direction.ASC).unique());
    }

    /**
     * Qué: los 6 tipos de método de pago que ofrece ESIBuy, en el orden en que salen en la HU-11.
     * Para qué: es la lista que se carga al arrancar.
     * Cómo: crea objetos nuevos en cada llamada (al guardarlos, Spring les pone su id).
     *
     * @return Visa, Mastercard, Bizum, PayPal, Google Pay y cuenta bancaria, todos activos
     */
    static List<TipoMetodoPago> tiposDeLaPlataforma() {
        return List.of(
                tipo("VISA", "Visa", CategoriaMetodoPago.TARJETA, "visa.svg", 1),
                tipo("MASTERCARD", "Mastercard", CategoriaMetodoPago.TARJETA, "mastercard.svg", 2),
                tipo("BIZUM", "Bizum", CategoriaMetodoPago.BIZUM, "bizum.png", 3),
                tipo("PAYPAL", "PayPal", CategoriaMetodoPago.CARTERA_DIGITAL, "paypal.png", 4),
                tipo("GOOGLE_PAY", "Google Pay", CategoriaMetodoPago.CARTERA_DIGITAL, "google-pay.png", 5),
                tipo("CUENTA_BANCARIA", "Cuenta bancaria", CategoriaMetodoPago.CUENTA_BANCARIA,
                        "cuenta-bancaria.svg", 6));
    }

    /**
     * Qué: crea un tipo activo con su logo de la carpeta de logos.
     * Para qué: no repetir la carpeta en cada uno de los 6 tipos.
     * Cómo: usa el constructor de TipoMetodoPago, que lo deja activo.
     *
     * @param codigo      código fijo, por ejemplo "VISA"
     * @param nombre      nombre que ve el cliente
     * @param categoria   familia del tipo
     * @param archivoLogo nombre del archivo del logo, por ejemplo "visa.svg"
     * @param orden       posición en la lista (1 = la primera)
     * @return el tipo, todavía sin guardar
     */
    private static TipoMetodoPago tipo(String codigo, String nombre, CategoriaMetodoPago categoria,
            String archivoLogo, int orden) {
        return new TipoMetodoPago(codigo, nombre, categoria, CARPETA_LOGOS + archivoLogo, orden);
    }
}
