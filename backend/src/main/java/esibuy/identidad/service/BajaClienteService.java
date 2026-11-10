package esibuy.identidad.service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.bson.types.ObjectId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import esibuy.identidad.model.RolUsuario;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.UsuarioRepository;

/**
 * Baja de la cuenta de un cliente (HU-36).
 *
 * Elimina la cuenta del cliente y sus datos personales, direcciones, métodos de pago, cestas, favoritos y
 * listas. Los pedidos ya cerrados (FINALIZADO o CANCELADO) no se borran: se desvinculan del cliente para
 * conservar el histórico y que el vendedor los siga viendo. Si el cliente tiene pedidos en curso (PAGADO o
 * TRAMITADO) la baja se rechaza, porque solo él puede confirmar su recepción.
 *
 * Trabaja con MongoTemplate y nombres de colección para no depender de clases de otras HU. Como el
 * usuarioId se ha guardado unas veces como String y otras como ObjectId, todas las consultas buscan por
 * las dos formas.
 */
@Service
public class BajaClienteService {

    private static final Logger log = LoggerFactory.getLogger(BajaClienteService.class);

    static final String MENSAJE_NO_ENCONTRADO = "No se encontró el usuario";
    static final String MENSAJE_NO_ES_CLIENTE = "La cuenta no pertenece a un cliente";
    static final String MENSAJE_PEDIDOS_EN_CURSO =
            "No puedes darte de baja mientras tengas pedidos en curso. "
                    + "Espera a recibirlos o cancélalos antes de eliminar tu cuenta.";

    static final String COLECCION_PEDIDOS = "pedidos";
    static final List<String> COLECCIONES_DEL_USUARIO = List.of(
            "clientes",
            "direcciones",
            "metodosPago",
            "listas_productos",
            "configuraciones_totp",
            "autenticaciones_pendientes",
            "recuperaciones_contrasena");

    private static final String CAMPO_USUARIO_ID = "usuarioId";
    private static final String CAMPO_CLIENTE_ID = "clienteId";
    private static final String CAMPO_ESTADO = "estado";
    private static final String ESTADO_EN_PROCESO = "EN_PROCESO";
    private static final List<String> ESTADOS_EN_CURSO = List.of("PAGADO", "TRAMITADO");
    private static final List<String> ESTADOS_CERRADOS = List.of("FINALIZADO", "CANCELADO");

    private final UsuarioRepository usuarios;
    private final SesionService sesiones;
    private final ImagenPerfilService imagenes;
    private final MongoTemplate mongoTemplate;

    public BajaClienteService(UsuarioRepository usuarios, SesionService sesiones,
            ImagenPerfilService imagenes, MongoTemplate mongoTemplate) {
        this.usuarios = usuarios;
        this.sesiones = sesiones;
        this.imagenes = imagenes;
        this.mongoTemplate = mongoTemplate;
    }

    /**
     * Qué: Elimina la cuenta del cliente autenticado y la información asociada que ya no es necesaria.
     * Para qué: Permitir que un cliente se dé de baja (HU-36).
     * Cómo: Dentro de una transacción comprueba que es cliente y que no tiene pedidos en curso, borra
     *     sus cestas, desvincula sus pedidos cerrados, borra sus datos, revoca sus sesiones y borra el
     *     usuario el último. Si algo falla, la transacción deshace los cambios. La foto de perfil se borra
     *     solo cuando la transacción ha terminado bien, porque borrar un fichero no se puede deshacer.
     *
     * @param usuarioId id del usuario de la sesión
     */
    @Transactional(transactionManager = "mfaMongoTransactionManager")
    public void darDeBaja(String usuarioId) {
        Usuario usuario = usuarios.findById(usuarioId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, MENSAJE_NO_ENCONTRADO));

        if (usuario.getRol() != RolUsuario.CLIENTE) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, MENSAJE_NO_ES_CLIENTE);
        }

        List<Object> ids = idsDelUsuario(usuarioId);

        if (mongoTemplate.exists(pedidosDelCliente(ids, ESTADOS_EN_CURSO), COLECCION_PEDIDOS)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, MENSAJE_PEDIDOS_EN_CURSO);
        }

        // Cestas y compras sin pagar: no tienen stock reservado (se reserva al pagar).
        mongoTemplate.remove(pedidosDelCliente(ids, List.of(ESTADO_EN_PROCESO)), COLECCION_PEDIDOS);

        // Pedidos cerrados: se conservan sin el cliente para mantener el histórico.
        mongoTemplate.updateMulti(pedidosDelCliente(ids, ESTADOS_CERRADOS),
                new Update().unset(CAMPO_CLIENTE_ID), COLECCION_PEDIDOS);

        // Datos personales, direcciones, métodos de pago, favoritos, listas y datos de autenticación.
        Query delUsuario = Query.query(Criteria.where(CAMPO_USUARIO_ID).in(ids));
        COLECCIONES_DEL_USUARIO.forEach(coleccion -> mongoTemplate.remove(delUsuario, coleccion));

        sesiones.revocarSesionesUsuario(usuarioId);

        // El usuario se borra el último: si algo falla antes, la cuenta sigue entera.
        usuarios.delete(usuario);

        eliminarImagenTrasConfirmar(usuario.getImagen());
    }

    /**
     * Qué: Construye una consulta de pedidos del cliente por estado.
     * Para qué: Seleccionar los pedidos afectados durante la baja.
     * Cómo: Filtra por las variantes del identificador y los estados proporcionados.
     */
    private static Query pedidosDelCliente(List<Object> ids, List<String> estados) {
        return Query.query(Criteria.where(CAMPO_CLIENTE_ID).in(ids).and(CAMPO_ESTADO).in(estados));
    }

    /**
     * Qué: Reúne las representaciones del identificador del usuario.
     * Para qué: Localizar referencias guardadas como texto o como ObjectId.
     * Cómo: Añade el texto y, si es válido, su equivalente ObjectId.
     */
    private static List<Object> idsDelUsuario(String usuarioId) {
        List<Object> ids = new ArrayList<>();
        ids.add(usuarioId);
        if (ObjectId.isValid(usuarioId)) {
            ids.add(new ObjectId(usuarioId));
        }
        return ids;
    }

    /**
     * Qué: Borra la foto de perfil cuando la baja ya se ha guardado.
     * Para qué: No dejar la foto del cliente en el servidor sin arriesgar la baja si el fichero falla.
     * Cómo: Si hay transacción activa, espera a afterCommit; si no, la borra al momento. Un fallo al
     *     borrar el fichero solo se registra en el log: la cuenta ya está eliminada.
     */
    private void eliminarImagenTrasConfirmar(String rutaImagen) {
        if (rutaImagen == null) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    eliminarImagen(rutaImagen);
                }
            });
        } else {
            eliminarImagen(rutaImagen);
        }
    }

    /**
     * Qué: Intenta eliminar la imagen de perfil del cliente.
     * Para qué: Limpiar el archivo después de completar la baja.
     * Cómo: Delega en el servicio de imágenes y registra los errores de eliminación.
     */
    private void eliminarImagen(String rutaImagen) {
        try {
            imagenes.eliminarImagen(rutaImagen);
        } catch (IOException | IllegalArgumentException excepcion) {
            log.warn("No se pudo borrar la foto de perfil {} tras la baja del cliente", rutaImagen, excepcion);
        }
    }
}
