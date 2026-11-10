package esibuy.identidad.service;

import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import esibuy.exception.RecursoNoEncontradoException;
import esibuy.identidad.dto.MetodoPagoPeticion;
import esibuy.identidad.dto.MetodoPagoRespuesta;
import esibuy.identidad.dto.TipoMetodoPagoRespuesta;
import esibuy.identidad.mapper.MetodoPagoMapper;
import esibuy.identidad.model.MetodoPago;
import esibuy.identidad.model.TipoMetodoPago;
import esibuy.identidad.repository.MetodoPagoRepository;
import esibuy.identidad.repository.TipoMetodoPagoRepository;
import esibuy.security.cifrado.CifradoDatos;

/**
 * Lógica de los métodos de pago de los clientes (HU-10 consultar, HU-11 añadir, HU-13 modificar y
 * HU-14 eliminar).
 *
 * Igual que DireccionService: está entre el controlador y los repositorios, y cada cliente solo trabaja con
 * sus propios métodos, porque el id siempre sale de su sesión y nunca de lo que envíe el navegador.
 */
@Service
public class MetodoPagoService {

    // Mensajes de la HU-11. Dicen lo mismo que el formulario de Angular debajo de cada campo (campos-metodo-pago.ts)
    static final String MENSAJE_TIPO_NO_DISPONIBLE = "Elige un método de pago de la lista";
    static final String MENSAJE_FALTA_TITULAR = "Escribe el titular";
    static final String MENSAJE_FALTA_NUMERO = "Escribe el número de la tarjeta";
    static final String MENSAJE_FALTA_CADUCIDAD = "Escribe la caducidad";
    static final String MENSAJE_FALTA_CVC = "Escribe el CVC";
    static final String MENSAJE_FALTA_TELEFONO = "Escribe el teléfono";
    static final String MENSAJE_FALTA_CORREO = "Escribe el correo";
    static final String MENSAJE_FALTA_IBAN = "Escribe el IBAN";
    static final String MENSAJE_VISA = "Una tarjeta Visa empieza por 4";
    static final String MENSAJE_MASTERCARD = "Una tarjeta Mastercard empieza por 5 o 2";
    static final String MENSAJE_CADUCADA = "La tarjeta está caducada";
    // Mensajes de la HU-13 y la HU-14
    static final String MENSAJE_NO_ENCONTRADO = "El método de pago no existe";
    static final String MENSAJE_TIPO_NO_CAMBIA = "El tipo de un método de pago no se puede cambiar: añade uno nuevo";
    static final String MENSAJE_TIPO_RETIRADO = "Este método de pago ya no se ofrece y no se puede modificar";

    private static final ZoneId ZONA_ESPANA = ZoneId.of("Europe/Madrid");
    /**
     * Con qué cifra puede empezar el número de cada marca de tarjeta y qué se dice si no empieza así.
     * Una marca que no esté aquí solo tiene que cumplir las 16 cifras.
     *
     * @param primerasCifras cifras con las que puede empezar ("25" = por 5 o por 2)
     * @param mensaje        explicación si no empieza por ninguna
     */
    private record ReglaMarca(String primerasCifras, String mensaje) {
    }

    private static final Map<String, ReglaMarca> REGLAS_MARCA = Map.of(
            "VISA", new ReglaMarca("4", MENSAJE_VISA),
            "MASTERCARD", new ReglaMarca("25", MENSAJE_MASTERCARD));

    /** Uno o más espacios seguidos (para dejar uno solo). */
    private static final Pattern ESPACIOS = Pattern.compile("\\s+");
    /** Cualquier carácter que no sea una cifra o una letra (los espacios del IBAN y del teléfono). */
    private static final Pattern NO_ALFANUMERICOS = Pattern.compile("[^A-Za-z0-9]");
    /** Caducidad bien escrita: MM/AA. */
    private static final Pattern CADUCIDAD = Pattern.compile(MetodoPagoPeticion.PATRON_CADUCIDAD);
    /** Las caducidades "AA" son del año 2000 en adelante (28 → 2028). */
    private static final int SIGLO = 2000;

    private final MetodoPagoRepository metodoPagoRepository;
    private final TipoMetodoPagoRepository tipoMetodoPagoRepository;
    private final CifradoDatos cifradoDatos;

    /**
     * Spring llama a este constructor y le pasa lo que necesita (inyección de dependencias).
     *
     * @param metodoPagoRepository     acceso a la colección "metodosPago"
     * @param tipoMetodoPagoRepository acceso a la colección "tiposMetodoPago"
     * @param cifradoDatos             cifra y descifra el titular y el IBAN de las cuentas bancarias
     */
    public MetodoPagoService(MetodoPagoRepository metodoPagoRepository,
            TipoMetodoPagoRepository tipoMetodoPagoRepository, CifradoDatos cifradoDatos) {
        this.metodoPagoRepository = metodoPagoRepository;
        this.tipoMetodoPagoRepository = tipoMetodoPagoRepository;
        this.cifradoDatos = cifradoDatos;
    }

    /**
     * HU-10: devuelve los métodos de pago guardados por un cliente, del más reciente al más antiguo,
     * cada uno con el nombre, la categoría y el logo de su tipo, y con sus datos sensibles ya ocultos.
     *
     * @param usuarioId id del cliente que ha iniciado sesión
     * @return sus métodos de pago (lista vacía si todavía no ha guardado ninguno)
     */
    public List<MetodoPagoRespuesta> listarMetodosPagoDelCliente(String usuarioId) {
        // 1. Los tipos de la plataforma se ponen en un mapa por código ("VISA" → tipo Visa) para encontrarlos rápido.
        //    Son pocos (6), así que se leen todos de una vez en lugar de buscar uno por cada método.
        Map<String, TipoMetodoPago> tiposPorCodigo = tipoMetodoPagoRepository.findAll().stream()
                .collect(Collectors.toMap(TipoMetodoPago::getCodigo, Function.identity(), (primero, repetido) -> primero));

        // 2. Se piden los métodos del cliente, ya ordenados, y cada uno se convierte junto a su tipo
        //    (get devuelve null si el tipo ya no existe; el mapper lo tiene en cuenta).
        //    El mapper descifra aquí, en el servidor, el titular y el IBAN de las cuentas para poder ocultarlos.
        return metodoPagoRepository.findByUsuarioIdOrderByFechaCreacionDesc(usuarioId).stream()
                .map(metodo -> MetodoPagoMapper.aRespuesta(metodo, tiposPorCodigo.get(metodo.getCodigoTipo()),
                        cifradoDatos::descifrar))
                .toList();
    }

    /**
     * HU-11: devuelve los métodos de pago que ofrece la plataforma, para el desplegable del formulario
     * "Añadir método de pago". Solo los activos y en su orden (Visa, Mastercard, Bizum…).
     *
     * @return los tipos que se pueden elegir
     */
    public List<TipoMetodoPagoRespuesta> listarTiposDisponibles() {
        return tipoMetodoPagoRepository.findByActivoTrueOrderByOrdenAsc().stream()
                .map(MetodoPagoMapper::aTipoRespuesta)
                .toList();
    }

    /**
     * HU-11: guarda un método de pago nuevo en la cuenta del cliente.
     *
     * Pasos:
     *  1. Busca el tipo elegido en la base de datos. Si no existe o ya no se ofrece, responde 400:
     *     el cliente solo puede elegir entre los métodos de la plataforma, no inventarse uno.
     *  2. Según la familia del tipo (sale de la base de datos, no del navegador), coge solo sus datos,
     *     comprueba que estén y, en las tarjetas, que el número sea de su marca y que no esté caducada.
     *     El formato de cada dato ya lo ha comprobado @Valid (MetodoPagoPeticion). Los de otras familias se ignoran.
     *  3. Crea el método con el "método de creación" de su familia (MetodoPago.tarjeta, bizum…), que decide
     *     qué se guarda: de la tarjeta, solo las 4 últimas cifras; de la cuenta, el titular y el IBAN cifrados.
     *     El CVC se comprueba, pero no se guarda nunca.
     *  4. Lo guarda y lo devuelve con los datos ya ocultos, igual que los de la lista (HU-10).
     *
     * @param usuarioId id del cliente que ha iniciado sesión (sale de su sesión)
     * @param peticion  datos del formulario (ya comprobados con @Valid: tipo elegido y formato de cada dato)
     * @return el método guardado, ya con su id y con los datos ocultos
     * @throws ResponseStatusException 400 si el tipo no se ofrece, falta un dato de su familia,
     *                                 el número no es de su marca o la tarjeta está caducada
     */
    public MetodoPagoRespuesta crearMetodoPago(String usuarioId, MetodoPagoPeticion peticion) {
        TipoMetodoPago tipo = tipoMetodoPagoRepository.findByCodigoAndActivoTrue(peticion.codigoTipo())
                .orElseThrow(() -> datoNoValido(MENSAJE_TIPO_NO_DISPONIBLE));

        // Java evalúa los argumentos de izquierda a derecha: si faltan varios, se avisa del primero del formulario
        MetodoPago metodo = switch (tipo.getCategoria()) {
            case TARJETA -> nuevaTarjeta(usuarioId, tipo, peticion);
            case BIZUM -> MetodoPago.bizum(usuarioId, tipo,
                    agruparTelefono(obligatorio(peticion.telefono(), MENSAJE_FALTA_TELEFONO)));
            case CARTERA_DIGITAL -> MetodoPago.carteraDigital(usuarioId, tipo,
                    obligatorio(peticion.correo(), MENSAJE_FALTA_CORREO));
            case CUENTA_BANCARIA -> MetodoPago.cuentaBancaria(usuarioId, tipo,
                    obligatorio(peticion.titular(), MENSAJE_FALTA_TITULAR),
                    agruparIban(obligatorio(peticion.iban(), MENSAJE_FALTA_IBAN)),
                    cifradoDatos::cifrar);
        };

        // save devuelve el método con el id que le ha puesto MongoDB
        return MetodoPagoMapper.aRespuesta(metodoPagoRepository.save(metodo), tipo, cifradoDatos::descifrar);
    }

    /**
     * HU-13: cambia los datos de un método de pago guardado del cliente.
     *
     * Qué: busca el método (solo entre los del cliente), comprueba los datos de su familia con las mismas reglas
     * que al añadirlo (HU-11) y lo guarda. El tipo no se cambia: para usar otro tipo se añade otro método.
     * Para qué: que el cliente mantenga al día sus métodos de pago; la compra lee los datos nuevos al instante,
     * porque elige entre los métodos guardados.
     * Cómo: los datos sensibles que no se pueden enseñar (número de la tarjeta, teléfono, correo e IBAN) son
     * opcionales: si llegan vacíos se mantiene el que había. Si se cambia el número de la tarjeta, se pide el CVC
     * (que se comprueba y no se guarda) y se comprueba la marca. La caducidad siempre se comprueba.
     *
     * @param usuarioId    id del cliente que ha iniciado sesión (sale de su sesión)
     * @param metodoPagoId id del método que se modifica
     * @param peticion     datos del formulario (ya comprobados con @Valid: formato de cada dato)
     * @return el método modificado, con los datos ocultos
     * @throws RecursoNoEncontradoException 404 si no existe o es de otro cliente
     * @throws ResponseStatusException      400 si se intenta cambiar el tipo, el tipo ya no se ofrece, falta un
     *                                      dato, el número no es de su marca o la tarjeta está caducada
     */
    public MetodoPagoRespuesta modificarMetodoPago(String usuarioId, String metodoPagoId,
            MetodoPagoPeticion peticion) {
        MetodoPago metodo = buscarDelCliente(usuarioId, metodoPagoId);
        if (!metodo.getCodigoTipo().equals(peticion.codigoTipo())) {
            throw datoNoValido(MENSAJE_TIPO_NO_CAMBIA);
        }
        TipoMetodoPago tipo = tipoMetodoPagoRepository.findByCodigoAndActivoTrue(metodo.getCodigoTipo())
                .orElseThrow(() -> datoNoValido(MENSAJE_TIPO_RETIRADO));

        // Igual que al añadir: solo se usan los datos de la familia del tipo, que sale de la base de datos
        MetodoPago modificado = switch (tipo.getCategoria()) {
            case TARJETA -> modificarTarjeta(metodo, tipo, peticion);
            case BIZUM -> metodo.modificarBizum(telefonoOpcional(peticion.telefono()));
            case CARTERA_DIGITAL -> metodo.modificarCarteraDigital(opcional(peticion.correo()));
            case CUENTA_BANCARIA -> metodo.modificarCuentaBancaria(
                    obligatorio(peticion.titular(), MENSAJE_FALTA_TITULAR),
                    ibanOpcional(peticion.iban()),
                    cifradoDatos::cifrar);
        };

        // Tiene id, así que save actualiza el documento que ya existía en vez de crear otro
        return MetodoPagoMapper.aRespuesta(metodoPagoRepository.save(modificado), tipo, cifradoDatos::descifrar);
    }

    /**
     * HU-14: elimina un método de pago guardado del cliente.
     *
     * Qué: busca el método (solo entre los del cliente) y lo borra.
     * Para qué: que deje de aparecer en "Mis métodos de pago" y ya no se pueda elegir al pagar una compra.
     * Cómo: los pedidos guardan una copia del método elegido (tipo y últimas cifras), así que borrarlo no cambia
     * los pedidos ya hechos.
     *
     * @param usuarioId    id del cliente que ha iniciado sesión (sale de su sesión)
     * @param metodoPagoId id del método que se elimina
     * @throws RecursoNoEncontradoException 404 si no existe o es de otro cliente
     */
    public void eliminarMetodoPago(String usuarioId, String metodoPagoId) {
        metodoPagoRepository.delete(buscarDelCliente(usuarioId, metodoPagoId));
    }

    /**
     * Busca un método de pago solo entre los del cliente de la sesión.
     *
     * @param usuarioId    id del cliente
     * @param metodoPagoId id del método
     * @return el método
     * @throws RecursoNoEncontradoException 404 si no existe o es de otro cliente (no se le dice cuál de las dos)
     */
    private MetodoPago buscarDelCliente(String usuarioId, String metodoPagoId) {
        return metodoPagoRepository.findByIdAndUsuarioId(metodoPagoId, usuarioId)
                .orElseThrow(() -> new RecursoNoEncontradoException(MENSAJE_NO_ENCONTRADO));
    }

    /**
     * HU-13: comprueba los datos nuevos de una tarjeta y los guarda en ella.
     * Titular y caducidad son obligatorios; el número es opcional (vacío = se mantiene), pero si se cambia hay que
     * escribir el CVC y tiene que ser de su marca.
     *
     * @param metodo   tarjeta guardada
     * @param tipo     su tipo (de categoría TARJETA)
     * @param peticion datos del formulario
     * @return la tarjeta, ya modificada (sin guardar todavía)
     * @throws ResponseStatusException 400 si falta un dato, el número no es de su marca o está caducada
     */
    private static MetodoPago modificarTarjeta(MetodoPago metodo, TipoMetodoPago tipo,
            MetodoPagoPeticion peticion) {
        String titular = obligatorio(peticion.titular(), MENSAJE_FALTA_TITULAR);
        String numero = opcional(peticion.numeroTarjeta());
        String caducidad = obligatorio(peticion.caducidad(), MENSAJE_FALTA_CADUCIDAD);
        if (numero != null) {
            obligatorio(peticion.cvc(), MENSAJE_FALTA_CVC);
            comprobarMarca(tipo, numero);
        }
        comprobarQueNoEstaCaducada(caducidad);
        return metodo.modificarTarjeta(titular, numero, caducidad);
    }

    /**
     * @param telefono teléfono del formulario (puede venir vacío)
     * @return el teléfono en grupos de 3, o null si viene vacío (se mantiene el que había)
     */
    private static String telefonoOpcional(String telefono) {
        String valor = opcional(telefono);
        return valor == null ? null : agruparTelefono(valor);
    }

    /**
     * @param iban IBAN del formulario (puede venir vacío)
     * @return el IBAN en grupos de 4, o null si viene vacío (se mantiene el que había)
     */
    private static String ibanOpcional(String iban) {
        String valor = opcional(iban);
        return valor == null ? null : agruparIban(valor);
    }

    /**
     * Dato que se puede dejar vacío al modificar: vacío significa "mantener el que había".
     *
     * @param valor dato recibido (puede ser null o estar vacío)
     * @return el dato ordenado (sin espacios en los extremos ni repetidos), o null si está vacío
     */
    private static String opcional(String valor) {
        return valor == null || valor.isBlank() ? null : ESPACIOS.matcher(valor.trim()).replaceAll(" ");
    }

    /**
     * Comprueba los datos de una tarjeta y la crea.
     *
     * @param usuarioId id del cliente
     * @param tipo      tipo elegido (de categoría TARJETA)
     * @param peticion  datos del formulario
     * @return la tarjeta, sin guardar todavía (sin el CVC)
     * @throws ResponseStatusException 400 si falta un dato, el número no es de su marca o está caducada
     */
    private static MetodoPago nuevaTarjeta(String usuarioId, TipoMetodoPago tipo, MetodoPagoPeticion peticion) {
        String titular = obligatorio(peticion.titular(), MENSAJE_FALTA_TITULAR);
        String numero = obligatorio(peticion.numeroTarjeta(), MENSAJE_FALTA_NUMERO);
        String caducidad = obligatorio(peticion.caducidad(), MENSAJE_FALTA_CADUCIDAD);
        // El CVC tiene que estar (y su formato ya lo ha comprobado @Valid), pero no se guarda en ningún sitio
        obligatorio(peticion.cvc(), MENSAJE_FALTA_CVC);
        comprobarMarca(tipo, numero);
        comprobarQueNoEstaCaducada(caducidad);
        return MetodoPago.tarjeta(usuarioId, tipo, titular, numero, caducidad);
    }

    /**
     * Comprueba que el número empiece como los de su marca (Visa por 4; Mastercard por 5 o 2).
     *
     * @param tipo   tipo elegido
     * @param numero número de la tarjeta (16 cifras, con o sin espacios)
     * @throws ResponseStatusException 400 si no empieza como los de su marca
     */
    private static void comprobarMarca(TipoMetodoPago tipo, String numero) {
        ReglaMarca regla = REGLAS_MARCA.get(tipo.getCodigo());
        if (regla != null && regla.primerasCifras().indexOf(numero.charAt(0)) < 0) {
            throw datoNoValido(regla.mensaje());
        }
    }

    /**
     * Comprueba que la tarjeta no esté caducada: vale hasta el último día de su mes (08/30 vale hasta el 31 de
     * agosto de 2030).
     *
     * @param caducidad caducidad MM/AA
     * @throws ResponseStatusException 400 si no tiene el formato MM/AA o ya ha caducado
     */
    private static void comprobarQueNoEstaCaducada(String caducidad) {
        if (!CADUCIDAD.matcher(caducidad).matches()) {
            throw datoNoValido(MetodoPagoPeticion.MENSAJE_CADUCIDAD);
        }
        YearMonth vence = YearMonth.of(SIGLO + Integer.parseInt(caducidad.substring(3)),
                Integer.parseInt(caducidad.substring(0, 2)));
        if (vence.isBefore(YearMonth.now(ZONA_ESPANA))) {
            throw datoNoValido(MENSAJE_CADUCADA);
        }
    }

    /**
     * Escribe el teléfono siempre igual: "612345678" o "612 345678" → "612 345 678".
     *
     * @param telefono móvil de 9 cifras (formato ya comprobado)
     * @return el móvil en grupos de 3
     */
    private static String agruparTelefono(String telefono) {
        String cifras = NO_ALFANUMERICOS.matcher(telefono).replaceAll("");
        return cifras.substring(0, 3) + " " + cifras.substring(3, 6) + " " + cifras.substring(6);
    }

    /**
     * Escribe el IBAN siempre igual: en grupos de 4 ("ES9121000418…" → "ES91 2100 0418 …").
     *
     * @param iban IBAN español (formato ya comprobado)
     * @return el IBAN en grupos de 4
     */
    private static String agruparIban(String iban) {
        String compacto = NO_ALFANUMERICOS.matcher(iban).replaceAll("");
        StringBuilder agrupado = new StringBuilder();
        for (int i = 0; i < compacto.length(); i += 4) {
            if (i > 0) {
                agrupado.append(' ');
            }
            agrupado.append(compacto, i, Math.min(i + 4, compacto.length()));
        }
        return agrupado.toString();
    }

    /**
     * Comprueba que un dato obligatorio de la familia elegida tenga algo escrito y lo devuelve ordenado:
     * sin espacios en los extremos y con un solo espacio entre palabras ("Laura  García " → "Laura García").
     *
     * @param valor   dato recibido (puede ser null si el formulario no lo ha enviado)
     * @param mensaje explicación que recibe el cliente si está vacío
     * @return el dato ordenado
     * @throws ResponseStatusException 400 con el mensaje si está vacío o solo tiene espacios
     */
    private static String obligatorio(String valor, String mensaje) {
        if (valor == null || valor.isBlank()) {
            throw datoNoValido(mensaje);
        }
        return ESPACIOS.matcher(valor.trim()).replaceAll(" ");
    }

    /**
     * Crea el error 400 (petición no válida) con su explicación. ManejadorGlobalExcepciones lo convierte en
     * el JSON de error de siempre: { "estado": 400, "mensaje": "..." }.
     *
     * @param mensaje explicación para el cliente
     * @return la excepción, lista para lanzarla
     */
    private static ResponseStatusException datoNoValido(String mensaje) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, mensaje);
    }
}
