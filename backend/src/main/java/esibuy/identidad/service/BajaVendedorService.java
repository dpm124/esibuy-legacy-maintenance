
package esibuy.identidad.service;

import java.util.List;

import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import esibuy.identidad.model.RolUsuario;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.UsuarioRepository;
import esibuy.tienda.model.EstadoPedido;
import esibuy.tienda.model.Pedido;
import esibuy.tienda.model.Producto;

@Service
public class BajaVendedorService {

    private static final String CAMPO_VENDEDOR_ID = "vendedorId";
    private static final String CAMPO_USUARIO_ID = "usuarioId";

    private final UsuarioRepository usuarios;
    private final SesionService sesiones;
    private final MongoTemplate mongoTemplate;

    public BajaVendedorService(
            UsuarioRepository usuarios,
            SesionService sesiones,
            MongoTemplate mongoTemplate) {
        this.usuarios = usuarios;
        this.sesiones = sesiones;
        this.mongoTemplate = mongoTemplate;
    }

    /**
     * Qué: Elimina la cuenta de un vendedor y sus datos asociados.
     * Para qué: Implementar la baja definitiva del vendedor (HU-37).
     * Cómo: Comprueba los pedidos pendientes y realiza las
     * eliminaciones dentro de una transacción MongoDB.
     */
    @Transactional(transactionManager = "mfaMongoTransactionManager")
    public void darDeBaja(String usuarioId) {

        Usuario usuario = usuarios.findById(usuarioId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "No se encontró el usuario"));

        if (usuario.getRol() != RolUsuario.VENDEDOR) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "La cuenta no pertenece a un vendedor");
        }

        if (!ObjectId.isValid(usuarioId)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "El identificador del vendedor no es válido");
        }

        ObjectId vendedorId = new ObjectId(usuarioId);

        Query pendientes = Query.query(
                Criteria.where(CAMPO_VENDEDOR_ID).is(vendedorId)
                        .and("estado").in(List.of(
                                EstadoPedido.PAGADO,
                                EstadoPedido.TRAMITADO)));

        if (mongoTemplate.exists(pendientes, Pedido.class)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Existen pedidos pendientes de gestionar");
        }

        // Eliminar cestas y compras aún no pagadas.
        mongoTemplate.remove(
                Query.query(Criteria.where(CAMPO_VENDEDOR_ID)
                        .is(vendedorId)
                        .and("estado").is(EstadoPedido.EN_PROCESO)),
                Pedido.class);

        // Eliminar definitivamente los productos del vendedor.
        mongoTemplate.remove(
                Query.query(Criteria.where(CAMPO_VENDEDOR_ID)
                        .is(vendedorId)),
                Producto.class);

        // Eliminar perfil comercial, incluyendo datos antiguos
        // cuyo usuarioId se almacenó como ObjectId.
        eliminarDatosUsuario(
                "vendedores", usuarioId, vendedorId);

        // Eliminar credenciales y procesos de autenticación.
        eliminarDatosUsuario(
                "configuraciones_totp", usuarioId, vendedorId);
        eliminarDatosUsuario(
                "autenticaciones_pendientes", usuarioId, vendedorId);
        eliminarDatosUsuario(
                "recuperaciones_contrasena", usuarioId, vendedorId);

        // Revocar todas las sesiones del vendedor.
        sesiones.revocarSesionesUsuario(usuarioId);

        // Eliminar finalmente la cuenta.
        usuarios.delete(usuario);
    }

    /**
     * Qué: Elimina documentos de una colección asociados al vendedor.
     * Para qué: Limpiar sus datos durante la baja.
     * Cómo: Busca por usuarioId como texto u ObjectId y elimina los documentos coincidentes.
     */
    private void eliminarDatosUsuario(
            String coleccion,
            String usuarioId,
            ObjectId vendedorId) {

        Query consulta = Query.query(
                Criteria.where(CAMPO_USUARIO_ID)
                        .in(usuarioId, vendedorId));

        mongoTemplate.remove(consulta, coleccion);
    }
}
