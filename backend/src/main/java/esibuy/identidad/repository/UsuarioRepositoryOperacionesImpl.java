package esibuy.identidad.repository;

import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

import esibuy.identidad.model.Usuario;

@Repository
public class UsuarioRepositoryOperacionesImpl implements UsuarioRepositoryOperaciones {

    private final MongoTemplate mongoTemplate;

    public UsuarioRepositoryOperacionesImpl(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    /**
     * Qué: Actualiza el estado de un usuario.
     * Para qué: Cambiar ese campo sin sustituir el resto del documento.
     * Cómo: Ejecuta una actualización parcial por identificador e indica si encontró el usuario.
     */
    @Override
    public boolean actualizarEstado(String idUsuario, String estado) {
        Query consulta = Query.query(Criteria.where("_id").is(idUsuario));
        Update cambio = Update.update("estado", estado);

        // El modelo Usuario es parcial; reemplazar el documento eliminaría campos
        // obligatorios ajenos al panel.
        return mongoTemplate.updateFirst(consulta, cambio, Usuario.class).getMatchedCount() > 0;
    }

    /**
     * Qué: Actualiza solo nombre, apellidos y email del usuario indicado.
     * Para qué: No perder campos que el modelo Usuario no mapea (el modelo es
     * parcial) al guardar
     * cambios de HU-25 y HU-35.
     * Cómo: Hace un updateFirst con tres $set sobre el _id y devuelve true si
     * encontró el documento
     * (matchedCount > 0).
     */
    @Override
    public boolean actualizarDatosBasicos(String idUsuario, String nombre, String apellidos, String email) {
        Query consulta = Query.query(Criteria.where("_id").is(idUsuario));
        Update cambio = new Update()
                .set("nombre", nombre)
                .set("apellidos", apellidos)
                .set("email", email);

        // Actualización parcial por el mismo motivo que actualizarEstado: no se
        // reescribe el documento entero
        return mongoTemplate.updateFirst(consulta, cambio, Usuario.class).getMatchedCount() > 0;
    }


    @Override
    public void registrarOperacionAdministrativa() {
        Query consulta = Query.query(
                Criteria.where("_id").is("administradores_activos"));

        Update cambio = new Update().inc("revision", 1);

        long encontrados = mongoTemplate.updateFirst(
                consulta,
                cambio,
                "controles_concurrencia")
                .getMatchedCount();

        if (encontrados != 1) {
            throw new IllegalStateException(
                    "No está inicializado el control de administradores");
        }
    }

}