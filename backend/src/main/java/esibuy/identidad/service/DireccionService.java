package esibuy.identidad.service;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.regex.Pattern;

import org.bson.Document;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import esibuy.exception.RecursoNoEncontradoException;
import esibuy.identidad.dto.DireccionPeticion;
import esibuy.identidad.dto.DireccionRespuesta;
import esibuy.identidad.mapper.DireccionMapper;
import esibuy.identidad.model.Direccion;
import esibuy.identidad.model.ProvinciaEspanola;
import esibuy.identidad.repository.DireccionEnPedidoRepository;
import esibuy.identidad.repository.DireccionRepository;

/**
 * Lógica de las direcciones de envío de los clientes (HU-04 consultar, HU-05 añadir, HU-08 modificar y
 * HU-09 eliminar).
 *
 * Está entre el controlador (que recibe la petición HTTP) y el repositorio (que habla con MongoDB).
 * Cada cliente solo trabaja con sus propias direcciones: el id siempre sale de su sesión,
 * nunca de lo que envíe el navegador.
 *
 * {@code @Service}: Spring crea un único objeto de esta clase y se lo pasa a quien lo necesite (el controlador).
 */
@Service
public class DireccionService {

    /** Uno o más espacios seguidos (para dejar uno solo). */
    private static final Pattern ESPACIOS = Pattern.compile("\\s+");
    /** Cómo se guarda una dirección sin número. */
    private static final String SIN_NUMERO = "s/n";

    // Mensajes de la HU-08 y la HU-09 (la página los enseña tal cual)
    static final String MENSAJE_NO_ENCONTRADA = "La dirección no existe";
    static final String MENSAJE_EN_PEDIDO_MODIFICAR = "No puedes modificar esta dirección: la usa un pedido pagado "
            + "que todavía no ha finalizado. Podrás hacerlo cuando lo recibas.";
    static final String MENSAJE_EN_PEDIDO_ELIMINAR = "No puedes eliminar esta dirección: la usa un pedido pagado "
            + "que todavía no ha finalizado. Podrás hacerlo cuando lo recibas.";

    /** Campo de la copia de la dirección que guarda cada pedido con su fecha de creación. */
    private static final String CAMPO_FECHA_CREACION = "fechaCreacion";
    /**
     * Datos que se comparan entre una dirección guardada y la copia de un pedido: nombre del campo en la copia
     * (el mismo que en la clase Direccion) y cómo se lee de la dirección.
     */
    private static final Map<String, Function<Direccion, String>> DATOS_COMPARADOS = Map.of(
            "calle", Direccion::getCalle,
            "numero", Direccion::getNumero,
            "pisoPuerta", Direccion::getPisoPuerta,
            "codigoPostal", Direccion::getCodigoPostal,
            "ciudad", Direccion::getCiudad,
            "provincia", Direccion::getProvincia);

    private final DireccionRepository direccionRepository;
    private final DireccionEnPedidoRepository direccionEnPedidoRepository;

    /**
     * Spring llama a este constructor y le pasa los repositorios (inyección de dependencias).
     *
     * @param direccionRepository         acceso a la colección "direcciones"
     * @param direccionEnPedidoRepository direcciones de los pedidos pagados y sin finalizar (HU-08 y HU-09)
     */
    public DireccionService(DireccionRepository direccionRepository,
            DireccionEnPedidoRepository direccionEnPedidoRepository) {
        this.direccionRepository = direccionRepository;
        this.direccionEnPedidoRepository = direccionEnPedidoRepository;
    }

    /**
     * HU-04: devuelve todas las direcciones guardadas por un cliente, de la más reciente a la más antigua,
     * para mostrarlas en "Mis direcciones" y, más adelante, elegir una al pagar un pedido.
     * HU-08 y HU-09: cada dirección dice además si está en un pedido pagado sin finalizar, para que la página
     * desactive sus botones "Modificar" y "Eliminar" y explique por qué.
     *
     * @param usuarioId id del cliente que ha iniciado sesión
     * @return sus direcciones (lista vacía si todavía no ha guardado ninguna)
     */
    public List<DireccionRespuesta> listarDireccionesDelCliente(String usuarioId) {
        // 1. Se piden a MongoDB las direcciones de ese cliente, ya ordenadas
        // 2. Se leen una sola vez las direcciones de sus pedidos pagados sin finalizar (no una consulta por dirección)
        // 3. Cada Direccion se convierte en DireccionRespuesta (lo que verá el frontend), con su marca de "en pedido"
        List<Direccion> direcciones = direccionRepository.findByUsuarioIdOrderByFechaCreacionDesc(usuarioId);
        if (direcciones.isEmpty()) {
            return List.of();
        }
        List<Document> enPedidos = direccionEnPedidoRepository.direccionesDePedidosSinFinalizar(usuarioId);
        return direcciones.stream()
                .map(direccion -> DireccionMapper.aRespuesta(direccion, estaEnPedido(direccion, enPedidos)))
                .toList();
    }

    /**
     * HU-05: guarda una dirección nueva en la cuenta del cliente, para que después pueda
     * elegirla al pagar un pedido.
     *
     * Los datos ya llegan validados (lo hace el controlador con @Valid); aquí solo se ordenan para que
     * todas las direcciones se guarden igual:
     *  - sin espacios en los extremos ni espacios repetidos ("Calle  Toledo" → "Calle Toledo");
     *  - el número con la letra en mayúscula ("12b" → "12B") y "S/N" como "s/n";
     *  - la provincia con su nombre oficial ("ciudad real" → "Ciudad Real");
     *  - un piso/puerta vacío como "sin piso" (null).
     *
     * @param usuarioId id del cliente que ha iniciado sesión (sale de su sesión)
     * @param peticion  datos del formulario
     * @return la dirección guardada, ya con su id, en el formato del frontend
     */
    public DireccionRespuesta crearDireccion(String usuarioId, DireccionPeticion peticion) {
        Direccion direccion = new Direccion(
                usuarioId,
                limpiar(peticion.calle()),
                normalizarNumero(peticion.numero()),
                textoOpcional(peticion.pisoPuerta()),
                limpiar(peticion.codigoPostal()),
                limpiar(peticion.ciudad()),
                nombreOficialDeProvincia(peticion.provincia()));
        // save devuelve la dirección con el id que le ha puesto MongoDB
        return DireccionMapper.aRespuesta(direccionRepository.save(direccion));
    }

    /**
     * HU-08: cambia los datos de una dirección guardada del cliente.
     *
     * Qué: busca la dirección (solo entre las del cliente), comprueba que se pueda modificar y guarda los datos
     * nuevos, ordenados igual que al añadirla. Conserva su id y su fecha de creación.
     * Para qué: que el cliente mantenga al día sus direcciones sin tener que borrarlas y crearlas de nuevo.
     * Cómo: los datos ya llegan validados (@Valid en el controlador, las mismas reglas que al añadir).
     *
     * @param usuarioId   id del cliente que ha iniciado sesión (sale de su sesión)
     * @param direccionId id de la dirección que se modifica
     * @param peticion    datos nuevos del formulario
     * @return la dirección modificada, en el formato del frontend
     * @throws RecursoNoEncontradoException 404 si no existe o es de otro cliente
     * @throws ResponseStatusException      409 si está en un pedido pagado que todavía no ha finalizado
     */
    public DireccionRespuesta modificarDireccion(String usuarioId, String direccionId, DireccionPeticion peticion) {
        Direccion direccion = buscarDelCliente(usuarioId, direccionId);
        comprobarQueNoEstaEnPedido(usuarioId, direccion, MENSAJE_EN_PEDIDO_MODIFICAR);
        direccion.modificar(
                limpiar(peticion.calle()),
                normalizarNumero(peticion.numero()),
                textoOpcional(peticion.pisoPuerta()),
                limpiar(peticion.codigoPostal()),
                limpiar(peticion.ciudad()),
                nombreOficialDeProvincia(peticion.provincia()));
        // Tiene id, así que save actualiza el documento que ya existía en vez de crear otro
        return DireccionMapper.aRespuesta(direccionRepository.save(direccion));
    }

    /**
     * HU-09: elimina una dirección guardada del cliente.
     *
     * Qué: busca la dirección (solo entre las del cliente), comprueba que se pueda eliminar y la borra.
     * Para qué: que el cliente quite las direcciones que ya no usa y deje de verlas al hacer un pedido.
     * Cómo: los pedidos guardan una copia de la dirección, así que borrarla no cambia los pedidos ya hechos.
     *
     * @param usuarioId   id del cliente que ha iniciado sesión (sale de su sesión)
     * @param direccionId id de la dirección que se elimina
     * @throws RecursoNoEncontradoException 404 si no existe o es de otro cliente
     * @throws ResponseStatusException      409 si está en un pedido pagado que todavía no ha finalizado
     */
    public void eliminarDireccion(String usuarioId, String direccionId) {
        Direccion direccion = buscarDelCliente(usuarioId, direccionId);
        comprobarQueNoEstaEnPedido(usuarioId, direccion, MENSAJE_EN_PEDIDO_ELIMINAR);
        direccionRepository.delete(direccion);
    }

    /**
     * Busca una dirección solo entre las del cliente de la sesión.
     *
     * @param usuarioId   id del cliente
     * @param direccionId id de la dirección
     * @return la dirección
     * @throws RecursoNoEncontradoException 404 si no existe o es de otro cliente (no se le dice cuál de las dos)
     */
    private Direccion buscarDelCliente(String usuarioId, String direccionId) {
        return direccionRepository.findByIdAndUsuarioId(direccionId, usuarioId)
                .orElseThrow(() -> new RecursoNoEncontradoException(MENSAJE_NO_ENCONTRADA));
    }

    /**
     * Condición de la HU-08 y la HU-09: no se puede modificar ni eliminar una dirección vinculada a un pedido
     * pagado que todavía no ha finalizado. Si el pedido aún no se ha pagado, o ya ha finalizado, sí se puede.
     *
     * @param usuarioId id del cliente
     * @param direccion dirección que se quiere cambiar o borrar
     * @param mensaje   explicación para el cliente si no se puede
     * @throws ResponseStatusException 409 (conflicto) si la dirección está en uno de esos pedidos
     */
    private void comprobarQueNoEstaEnPedido(String usuarioId, Direccion direccion, String mensaje) {
        if (estaEnPedido(direccion, direccionEnPedidoRepository.direccionesDePedidosSinFinalizar(usuarioId))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, mensaje);
        }
    }

        /**
     * Qué: dice si una dirección guardada es la de alguno de los pedidos indicados.
     * Por qué así: cada pedido guarda una copia de la dirección elegida al confirmarlo, con sus datos y su
     * fecha de creación, pero sin su id. Por eso se compara la fecha de creación (que no cambia nunca, ni al
     * modificar la dirección) junto con los datos: dos direcciones distintas no pueden coincidir a la vez
     * en la fecha y en los datos.
     * Cómo: la fecha se compara en milisegundos, que es la precisión con la que MongoDB guarda las fechas.
     *
     * @param direccion dirección guardada del cliente
     * @param enPedidos copias de las direcciones de sus pedidos pagados sin finalizar
     * @return true si coincide con alguna
     */
    private static boolean estaEnPedido(Direccion direccion, List<Document> enPedidos) {
        return enPedidos.stream().anyMatch(copia -> esLaMisma(direccion, copia));
    }

    /**
     * @param direccion dirección guardada del cliente
     * @param copia     copia de una dirección guardada en un pedido
     * @return true si la copia es de esa dirección (misma fecha de creación y mismos datos)
     */
    private static boolean esLaMisma(Direccion direccion, Document copia) {
        return mismaFechaDeCreacion(direccion, copia) && mismosDatos(direccion, copia);
    }

    /**
     * @param direccion dirección guardada del cliente
     * @param copia     copia de una dirección guardada en un pedido
     * @return true si las dos tienen la misma fecha de creación (al milisegundo)
     */
    private static boolean mismaFechaDeCreacion(Direccion direccion, Document copia) {
        var fecha = copia.getDate(CAMPO_FECHA_CREACION);

        return fecha != null
                && direccion.getFechaCreacion() != null
                && fecha.toInstant().toEpochMilli() == direccion.getFechaCreacion().toEpochMilli();
    }

    /**
     * @param direccion dirección guardada del cliente
     * @param copia     copia de una dirección guardada en un pedido
     * @return true si coinciden calle, número, piso, código postal, ciudad y provincia (un piso que falta vale null)
     */
    private static boolean mismosDatos(Direccion direccion, Document copia) {
        return DATOS_COMPARADOS.entrySet().stream()
                .allMatch(dato -> Objects.equals(copia.get(dato.getKey()), dato.getValue().apply(direccion)));
    }

    /**
     * Quita los espacios de los extremos y deja un solo espacio entre palabras.
     *
     * @param texto texto recibido (ya validado, no es null)
     * @return el texto ordenado
     */
    private static String limpiar(String texto) {
        return ESPACIOS.matcher(texto.trim()).replaceAll(" ");
    }

    /**
     * Convierte un texto opcional vacío o con solo espacios en null, para no guardar "pisos" en blanco.
     *
     * @param texto texto recibido (puede ser null)
     * @return el texto ordenado, o null si no tiene contenido
     */
    private static String textoOpcional(String texto) {
        return texto == null || texto.isBlank() ? null : limpiar(texto);
    }

    /**
     * Escribe el número siempre igual: "s/n" en minúsculas y la letra del número en mayúscula.
     *
     * @param numero número recibido ("12b", "S/N"…)
     * @return el número ordenado ("12B", "s/n"…)
     */
    private static String normalizarNumero(String numero) {
        String limpio = limpiar(numero);
        return SIN_NUMERO.equalsIgnoreCase(limpio) ? SIN_NUMERO : limpio.toUpperCase(Locale.ROOT);
    }

    /**
     * Devuelve el nombre oficial de la provincia, aunque llegue en minúsculas o sin tildes.
     *
     * @param provincia provincia recibida (ya validada: es una de la lista)
     * @return su nombre como está en ProvinciaEspanola
     */
    private static String nombreOficialDeProvincia(String provincia) {
        return ProvinciaEspanola.buscarPorNombre(provincia)
                .map(ProvinciaEspanola::getNombre)
                .orElse(limpiar(provincia));
    }
}
