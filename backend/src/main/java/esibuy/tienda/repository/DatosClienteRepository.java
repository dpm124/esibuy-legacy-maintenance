package esibuy.tienda.repository;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import esibuy.tienda.dto.OpcionPedidoDto;
import esibuy.tienda.mapper.ConversorObjectId;
import esibuy.tienda.model.MetodoPagoPedido;

/*
Lee las direcciones y los métodos de pago guardados por el cliente (HU-04 y HU-10) por nombre de
colección, para no depender de clases que desarrollan otras HU. Los nombres de colección y de campo
están todos aquí como constantes, de modo que si cambian solo se tocan en este fichero.
*/
@Repository
public class DatosClienteRepository {

    private static final String COLECCION_DIRECCIONES = "direcciones";
    private static final String COLECCION_METODOS_PAGO = "metodosPago";
    private static final String COLECCION_TIPOS_METODO_PAGO = "tiposMetodoPago";
    private static final String CAMPO_ID = "_id";
    private static final String CAMPO_USUARIO_ID = "usuarioId";
    private static final String CAMPO_TIPO = "tipo";
    private static final String CAMPO_CODIGO_TIPO = "codigoTipo";
    private static final String CAMPO_CODIGO = "codigo";
    private static final String CAMPO_LOGO = "logo";
    private static final String CAMPO_ULTIMOS_DIGITOS = "ultimosDigitos";
    private static final String CAMPO_DESCRIPCION = "descripcion";
    private static final List<String> CAMPOS_DESCRIPCION_DIRECCION =
            List.of("calle", "numero", "codigoPostal", "ciudad");
    private static final String SEPARADOR_DIRECCION = ", ";
    private static final String CAMPO_NOMBRE = "nombre";

    private final MongoTemplate mongoTemplate;

    public DatosClienteRepository(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    /**
     * Qué: Busca una dirección de un cliente.
     * Para qué: Obtener los datos de entrega sin usar direcciones de otros usuarios.
     * Cómo: Busca por identificador y propietario y devuelve una copia con descripción.
     */
    public Optional<Document> buscarDireccion(String direccionId, String usuarioId) {
        return buscarDelCliente(COLECCION_DIRECCIONES, direccionId, usuarioId)
                .map(this::copiarConDescripcion);
    }

    /**
     * Qué: Busca un método de pago del cliente.
     * Para qué: Utilizar en el pedido solo un método perteneciente al usuario.
     * Cómo: Consulta por identificador y propietario y convierte el documento encontrado.
     */
    public Optional<MetodoPagoPedido> buscarMetodoPago(String metodoPagoId, String usuarioId) {
        return buscarDelCliente(COLECCION_METODOS_PAGO, metodoPagoId, usuarioId)
                .map(this::aMetodoPago);
    }

    /**
     * Qué: Lista las direcciones de un cliente.
     * Para qué: Ofrecer opciones de entrega en el pedido.
     * Cómo: Consulta sus documentos y transforma cada dirección en una opción descriptiva.
     */
    public List<OpcionPedidoDto> listarDirecciones(String usuarioId) {
        return listarDelCliente(COLECCION_DIRECCIONES, usuarioId).stream()
                .map(documento -> new OpcionPedidoDto(
                        documento.getObjectId(CAMPO_ID).toHexString(),
                        describirDireccion(documento),
                        null))
                .toList();
    }

    // Solo salen los métodos que el cliente tiene guardados; el catálogo de tipos solo aporta el logo
    public List<OpcionPedidoDto> listarMetodosPago(String usuarioId) {
        Map<String, String> logosPorCodigo = obtenerLogosPorCodigo();

        return listarDelCliente(COLECCION_METODOS_PAGO, usuarioId).stream()
                .map(documento -> aOpcionDeMetodoPago(documento, logosPorCodigo))
                .toList();
    }

    /**
     * Qué: Convierte un método de pago en una opción de pedido.
     * Para qué: Mostrar su descripción y el logo correspondiente.
     * Cómo: Construye el método a partir del documento y busca el logo por código de tipo.
     */
    private OpcionPedidoDto aOpcionDeMetodoPago(Document documento, Map<String, String> logosPorCodigo) {
        MetodoPagoPedido metodo = aMetodoPago(documento);

        return new OpcionPedidoDto(
                metodo.getMetodoPagoId().toHexString(),
                metodo.describir(),
                logosPorCodigo.get(documento.getString(CAMPO_CODIGO_TIPO)));
    }

    /**
     * Qué: Obtiene los logos de tipos de pago indexados por código.
     * Para qué: Asociarlos a los métodos guardados del cliente.
     * Cómo: Lee el catálogo, descarta entradas sin código o logo y conserva el primero ante duplicados.
     */
    private Map<String, String> obtenerLogosPorCodigo() {
        return mongoTemplate.findAll(Document.class, COLECCION_TIPOS_METODO_PAGO).stream()
                .filter(tipo -> tipo.getString(CAMPO_CODIGO) != null && tipo.getString(CAMPO_LOGO) != null)
                .collect(Collectors.toMap(
                        tipo -> tipo.getString(CAMPO_CODIGO),
                        tipo -> tipo.getString(CAMPO_LOGO),
                        (primero, segundo) -> primero));
    }

    /**
     * Qué: Busca un documento de una colección perteneciente al cliente.
     * Para qué: Restringir la consulta al documento y usuario indicados.
     * Cómo: Consulta por ObjectId y acepta el identificador de usuario como texto u ObjectId.
     */
    private Optional<Document> buscarDelCliente(String coleccion, String id, String usuarioId) {
        Query consulta = Query.query(Criteria.where(CAMPO_ID).is(ConversorObjectId.aObjectId(id))
                .and(CAMPO_USUARIO_ID).in(usuarioId, ConversorObjectId.aObjectId(usuarioId)));

        return Optional.ofNullable(mongoTemplate.findOne(consulta, Document.class, coleccion));
    }

    /**
     * Qué: Lista documentos de una colección pertenecientes al cliente.
     * Para qué: Recuperar sus direcciones o métodos de pago.
     * Cómo: Consulta el campo de usuario aceptando su identificador como texto u ObjectId.
     */
    private List<Document> listarDelCliente(String coleccion, String usuarioId) {
        Query consulta = Query.query(Criteria.where(CAMPO_USUARIO_ID)
                .in(usuarioId, ConversorObjectId.aObjectId(usuarioId)));

        return mongoTemplate.find(consulta, Document.class, coleccion);
    }

    /**
     * Qué: Prepara una copia de la dirección para el pedido.
     * Para qué: Conservar sus datos y una descripción sin los identificadores originales.
     * Cómo: Copia el documento, elimina los identificadores y añade la descripción calculada.
     */
    private Document copiarConDescripcion(Document documento) {
        Document copia = new Document(documento);
        copia.remove(CAMPO_ID);
        copia.remove(CAMPO_USUARIO_ID);
        copia.put(CAMPO_DESCRIPCION, describirDireccion(documento));

        return copia;
    }

    /**
     * Qué: Convierte un documento a método de pago de pedido.
     * Para qué: Usar los datos necesarios del método al preparar el pedido.
     * Cómo: Extrae el identificador, el tipo y los últimos dígitos.
     */
    private MetodoPagoPedido aMetodoPago(Document documento) {
        ObjectId id = documento.getObjectId(CAMPO_ID);

        return new MetodoPagoPedido(id, documento.getString(CAMPO_TIPO), documento.getString(CAMPO_ULTIMOS_DIGITOS));
    }

    /**
     * Qué: Genera una descripción de una dirección.
     * Para qué: Mostrarla como opción legible para el cliente.
     * Cómo: Une los campos disponibles de calle, número, código postal y ciudad.
     */
    private String describirDireccion(Document direccion) {
        return CAMPOS_DESCRIPCION_DIRECCION.stream()
                .map(direccion::get)
                .filter(Objects::nonNull)
                .map(Object::toString)
                .collect(Collectors.joining(SEPARADOR_DIRECCION));
    }

    /**
     * Qué: Busca el logo de un tipo de método de pago.
     * Para qué: Mostrar el recurso asociado a ese tipo.
     * Cómo: Consulta el catálogo por nombre y extrae el campo del logo si existe.
     */
    public Optional<String> buscarLogoDeTipo(String nombreTipo) {
        Query consulta = Query.query(Criteria.where(CAMPO_NOMBRE).is(nombreTipo));

        return Optional.ofNullable(mongoTemplate.findOne(consulta, Document.class, COLECCION_TIPOS_METODO_PAGO))
                .map(tipo -> tipo.getString(CAMPO_LOGO));
    }
}