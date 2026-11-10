package esibuy.identidad.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Date;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;

import esibuy.identidad.dto.CrearAdministradorPeticion;
import esibuy.identidad.dto.UsuarioResumenDto;

/**
 * Prueba contra MongoDB real: la ficha de administrador debe guardarse con los
 * tipos del esquema
 * (usuarioId ObjectId, fechaIncorporacion date) y borrarse al dar de baja al
 * administrador.
 */
@SpringBootTest(properties = "spring.mongodb.uri=mongodb://localhost:27017/esibuy_test")
class AdministradorPersistenciaTest {

    private static final String BASE_DE_PRUEBAS = "esibuy_test";
    private static final String ADMINISTRADORES = "administradores";
    private static final String USUARIOS = "usuarios";
    private static final String SESIONES = "sesiones";
    private static final String CONTROLES_CONCURRENCIA =
        "controles_concurrencia";

    @Autowired
    private AdministradorService administradorService;

    @Autowired
    private MongoTemplate mongoTemplate;


    @BeforeEach
    void preparar() {
        assertThat(mongoTemplate.getDb().getName())
                .isEqualTo(BASE_DE_PRUEBAS);

        limpiar();

        mongoTemplate.getCollection(CONTROLES_CONCURRENCIA)
                .insertOne(new Document("_id", "administradores_activos")
                        .append("revision", 0L));
    }

    @AfterEach
    void limpiar() {
        mongoTemplate.dropCollection(ADMINISTRADORES);
        mongoTemplate.dropCollection(USUARIOS);
        mongoTemplate.dropCollection(SESIONES);
        mongoTemplate.dropCollection(CONTROLES_CONCURRENCIA);
    }


    @Test
    @DisplayName("Crear un administrador guarda su ficha con usuarioId ObjectId y fecha de tipo date")
    void crearAdministrador_guardaFichaConLosTiposDelEsquema() {
        UsuarioResumenDto creado = administradorService.crearAdministrador(
                new CrearAdministradorPeticion("Nuevo", "Admin", "nuevo@esibuy.com", "Esibuy2026!", "Ciudad Real"));

        Document ficha = mongoTemplate.getCollection(ADMINISTRADORES).find().first();
        assertThat(ficha).isNotNull();
        assertThat(ficha.get("usuarioId")).isEqualTo(new ObjectId(creado.id()));
        assertThat(ficha.get("fechaIncorporacion")).isInstanceOf(Date.class);
        assertThat(ficha.get("sede")).isEqualTo("Ciudad Real");
    }


    @Test
    @DisplayName("Dar de baja a un administrador elimina sus datos y conserva otro administrador activo")
    void darDeBaja_borraUsuarioSesionesYFicha() {
        UsuarioResumenDto solicitante = administradorService.crearAdministrador(
                new CrearAdministradorPeticion(
                        "Admin", "Principal", "principal@esibuy.com",
                        "Esibuy2026!", "Ciudad Real"));

        UsuarioResumenDto objetivo = administradorService.crearAdministrador(
                new CrearAdministradorPeticion(
                        "Baja", "Admin", "baja@esibuy.com",
                        "Esibuy2026!", null));

        mongoTemplate.getCollection(SESIONES)
                .insertOne(new Document(
                        "usuarioId", new ObjectId(objetivo.id()))
                        .append("token", "hash-prueba")
                        .append("fechaCreacion", new Date())
                        .append("fechaExpiracion",
                                new Date(System.currentTimeMillis() + 3_600_000))
                        .append("activa", true));

        administradorService.darDeBaja(
                objetivo.id(), solicitante.id());

        assertThat(mongoTemplate.getCollection(ADMINISTRADORES)
                .countDocuments()).isEqualTo(1);

        assertThat(mongoTemplate.getCollection(USUARIOS)
                .countDocuments()).isEqualTo(1);

        assertThat(mongoTemplate.getCollection(SESIONES)
                .countDocuments()).isZero();

        assertThat(mongoTemplate.getCollection(USUARIOS)
                .find(new Document("_id", new ObjectId(solicitante.id())))
                .first()).isNotNull();

        assertThat(mongoTemplate.getCollection(USUARIOS)
                .find(new Document("_id", new ObjectId(objetivo.id())))
                .first()).isNull();
    }

}