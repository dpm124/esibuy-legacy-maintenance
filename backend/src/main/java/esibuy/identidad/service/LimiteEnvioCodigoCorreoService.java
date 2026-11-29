package esibuy.identidad.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import esibuy.identidad.dto.TipoLimiteEnvioCodigo;
import esibuy.identidad.model.RegistroEnviosCodigoCorreo;

/**
 * Aplica límites móviles de envío de códigos por usuario.
 *
 * Cada reserva aceptada se guarda en MongoDB antes de enviar el correo,
 * evitando que solicitudes concurrentes o reinicios permitan superar el límite.
 */
@Service
public class LimiteEnvioCodigoCorreoService {

    private static final int MAXIMO_POR_HORA = 3;
    private static final int MAXIMO_POR_DIA = 10;
    private static final Duration VENTANA_HORA = Duration.ofHours(1);
    private static final Duration VENTANA_DIA = Duration.ofDays(1);

    private final MongoTemplate mongoTemplate;
    private final Clock reloj;

    @Autowired
    public LimiteEnvioCodigoCorreoService(MongoTemplate mongoTemplate) {
        this(mongoTemplate, Clock.systemUTC());
    }

    LimiteEnvioCodigoCorreoService(MongoTemplate mongoTemplate, Clock reloj) {
        this.mongoTemplate = mongoTemplate;
        this.reloj = reloj;
    }

    /**
     * Registra atómicamente una solicitud de envío si no supera los límites.
     *
     * @param usuarioId usuario al que se enviará el código
     */
    public void reservarEnvio(String usuarioId) {
        if (usuarioId == null || usuarioId.isBlank()) {
            throw new IllegalArgumentException("El identificador del usuario es obligatorio");
        }

        Instant ahora = reloj.instant();
        while (true) {
            RegistroEnviosCodigoCorreo registro = mongoTemplate.findById(
                    usuarioId, RegistroEnviosCodigoCorreo.class);

            if (registro == null) {
                try {
                    mongoTemplate.insert(new RegistroEnviosCodigoCorreo(
                            usuarioId, List.of(ahora), 0));
                    return;
                } catch (DuplicateKeyException conflictoCreacionConcurrente) {
                    continue;
                }
            }

            List<Instant> enviosActivos = registro.getFechasEnvio().stream()
                    .filter(fecha -> fecha.isAfter(ahora.minus(VENTANA_DIA)))
                    .sorted()
                    .toList();

            DisponibilidadLimite disponibilidad =
                    calcularDisponibilidad(enviosActivos, ahora);
            if (disponibilidad != null) {
                throw new LimiteEnvioCodigoCorreoException(
                        disponibilidad.disponibleDesde(),
                        disponibilidad.tipoLimite());
            }

            List<Instant> siguientesEnvios = new ArrayList<>(enviosActivos);
            siguientesEnvios.add(ahora);

            Query consulta = Query.query(
                    Criteria.where("_id").is(usuarioId)
                            .and("revision").is(registro.getRevision()));
            Update actualizacion = new Update()
                    .set("fechasEnvio", siguientesEnvios)
                    .inc("revision", 1);

            if (mongoTemplate.updateFirst(
                    consulta, actualizacion, RegistroEnviosCodigoCorreo.class)
                    .getModifiedCount() == 1) {
                return;
            }
        }
    }

    static DisponibilidadLimite calcularDisponibilidad(
            List<Instant> enviosActivos,
            Instant ahora) {
        Instant disponibleDesdeHora = null;
        Instant inicioHora = ahora.minus(VENTANA_HORA);
        List<Instant> enviosUltimaHora = enviosActivos.stream()
                .filter(fecha -> fecha.isAfter(inicioHora))
                .sorted()
                .toList();

        if (enviosUltimaHora.size() >= MAXIMO_POR_HORA) {
            disponibleDesdeHora = enviosUltimaHora
                    .get(enviosUltimaHora.size() - MAXIMO_POR_HORA)
                    .plus(VENTANA_HORA);
        }

        Instant disponibleDesdeDia = null;
        if (enviosActivos.size() >= MAXIMO_POR_DIA) {
            disponibleDesdeDia = enviosActivos
                    .get(enviosActivos.size() - MAXIMO_POR_DIA)
                    .plus(VENTANA_DIA);
        }

        if (disponibleDesdeHora == null && disponibleDesdeDia == null) {
            return null;
        }
        if (disponibleDesdeDia == null) {
            return new DisponibilidadLimite(
                    disponibleDesdeHora, TipoLimiteEnvioCodigo.POR_HORA);
        }
        if (disponibleDesdeHora == null) {
            return new DisponibilidadLimite(
                    disponibleDesdeDia, TipoLimiteEnvioCodigo.POR_DIA);
        }
        if (disponibleDesdeHora.isAfter(disponibleDesdeDia)) {
            return new DisponibilidadLimite(
                    disponibleDesdeHora, TipoLimiteEnvioCodigo.POR_HORA);
        }
        if (disponibleDesdeDia.isAfter(disponibleDesdeHora)) {
            return new DisponibilidadLimite(
                    disponibleDesdeDia, TipoLimiteEnvioCodigo.POR_DIA);
        }
        return new DisponibilidadLimite(
                disponibleDesdeHora, TipoLimiteEnvioCodigo.AMBOS);
    }

    record DisponibilidadLimite(
            Instant disponibleDesde,
            TipoLimiteEnvioCodigo tipoLimite) {
    }
}
