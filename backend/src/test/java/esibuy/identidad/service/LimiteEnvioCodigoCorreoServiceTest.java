package esibuy.identidad.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.lenient;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import com.mongodb.client.result.UpdateResult;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import esibuy.identidad.dto.TipoLimiteEnvioCodigo;
import esibuy.identidad.model.RegistroEnviosCodigoCorreo;

@ExtendWith(MockitoExtension.class)
class LimiteEnvioCodigoCorreoServiceTest {

    private static final Instant AHORA =
            Instant.parse("2026-11-28T15:00:00Z");

    @Mock
    private MongoTemplate mongoTemplate;

    private final Map<String, RegistroEnviosCodigoCorreo> registros =
            new HashMap<>();

    private LimiteEnvioCodigoCorreoService servicio;

    @BeforeEach
    void preparar() {
        registros.clear();
        servicio = new LimiteEnvioCodigoCorreoService(
                mongoTemplate,
                Clock.fixed(AHORA, ZoneOffset.UTC));

        when(mongoTemplate.findById(
                anyString(), eq(RegistroEnviosCodigoCorreo.class)))
                .thenAnswer(invocacion ->
                        registros.get(invocacion.getArgument(0)));
        lenient().when(mongoTemplate.insert(any(RegistroEnviosCodigoCorreo.class)))
                .thenAnswer(invocacion -> {
                    RegistroEnviosCodigoCorreo registro =
                            invocacion.getArgument(0);
                    if (registros.containsKey(registro.getUsuarioId())) {
                        throw new DuplicateKeyException("Registro duplicado");
                    }
                    registros.put(registro.getUsuarioId(), registro);
                    return registro;
                });
        when(mongoTemplate.updateFirst(
                any(Query.class),
                any(Update.class),
                eq(RegistroEnviosCodigoCorreo.class)))
                .thenAnswer(invocacion -> actualizarRegistro(
                        invocacion.getArgument(0),
                        invocacion.getArgument(1)));
    }

    @Test
    void permiteTresEnviosPorHoraYRechazaElCuartoConFechaDisponible() {
        servicio.reservarEnvio("usuario-1");
        servicio.reservarEnvio("usuario-1");
        servicio.reservarEnvio("usuario-1");

        LimiteEnvioCodigoCorreoException error = assertThrows(
                LimiteEnvioCodigoCorreoException.class,
                () -> servicio.reservarEnvio("usuario-1"));

        assertEquals(AHORA.plusSeconds(60 * 60), error.getDisponibleDesde());
        assertEquals(TipoLimiteEnvioCodigo.POR_HORA, error.getTipoLimite());
    }

    @Test
    void permiteDiezEnviosPorDiaYRechazaElUndecimo() {
        List<Instant> enviosPrevios = IntStream.rangeClosed(1, 9)
                .mapToObj(horas -> AHORA.minus(Duration.ofHours(horas * 2L)))
                .toList();
        registros.put("usuario-1",
                new RegistroEnviosCodigoCorreo("usuario-1", enviosPrevios, 0));

        servicio.reservarEnvio("usuario-1");

        LimiteEnvioCodigoCorreoException error = assertThrows(
                LimiteEnvioCodigoCorreoException.class,
                () -> servicio.reservarEnvio("usuario-1"));

        assertEquals(enviosPrevios.get(enviosPrevios.size() - 1)
                        .plus(Duration.ofDays(1)),
                error.getDisponibleDesde());
        assertEquals(TipoLimiteEnvioCodigo.POR_DIA, error.getTipoLimite());
    }

    @Test
    void aplicaLosLimitesDeFormaIndependientePorUsuario() {
        servicio.reservarEnvio("usuario-1");
        servicio.reservarEnvio("usuario-1");
        servicio.reservarEnvio("usuario-1");

        servicio.reservarEnvio("usuario-2");

        assertEquals(3, registros.get("usuario-1").getFechasEnvio().size());
        assertEquals(1, registros.get("usuario-2").getFechasEnvio().size());
    }

    private UpdateResult actualizarRegistro(Query consulta, Update actualizacion) {
        Document criterio = consulta.getQueryObject();
        String usuarioId = criterio.getString("_id");
        RegistroEnviosCodigoCorreo registro = registros.get(usuarioId);
        if (registro == null
                || registro.getRevision()
                        != ((Number) criterio.get("revision")).longValue()) {
            return UpdateResult.acknowledged(0, 0L, null);
        }

        Document modificacion = actualizacion.getUpdateObject();
        Document valores = (Document) modificacion.get("$set");
        @SuppressWarnings("unchecked")
        List<Instant> fechas = (List<Instant>) valores.get("fechasEnvio");
        registros.put(usuarioId, new RegistroEnviosCodigoCorreo(
                usuarioId, fechas, registro.getRevision() + 1));
        return UpdateResult.acknowledged(1, 1L, null);
    }
}
