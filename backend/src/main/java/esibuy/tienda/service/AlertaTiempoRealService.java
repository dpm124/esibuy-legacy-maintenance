package esibuy.tienda.service;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;

import org.bson.BsonDocument;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.mongodb.client.ChangeStreamIterable;
import com.mongodb.client.MongoChangeStreamCursor;
import com.mongodb.client.model.Aggregates;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.changestream.ChangeStreamDocument;

/**
 * Distribuye en tiempo real las alertas persistidas. Cada instancia mantiene un único Change Stream
 * compartido para la colección y solo envía cada evento a las conexiones locales del cliente destino.
 */
@Service
public class AlertaTiempoRealService {

    private static final Logger LOGGER = LoggerFactory.getLogger(AlertaTiempoRealService.class);
    private static final String COLECCION_ALERTAS = "alertas_producto_nuevo";
    private static final long TIEMPO_EMISOR_MS = 0L;
    private static final long INTERVALO_LATIDO_SEGUNDOS = 20L;

    private final MongoTemplate mongoTemplate;
    private final Map<String, Set<SseEmitter>> emisoresPorUsuario = new ConcurrentHashMap<>();
    private final ScheduledExecutorService latidos = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread hilo = new Thread(runnable, "alertas-sse-latidos");
        hilo.setDaemon(true);
        return hilo;
    });
    private final AtomicReference<Thread> hiloChangeStream = new AtomicReference<>();
    private volatile BsonDocument tokenReanudacion;

    public AlertaTiempoRealService(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @PostConstruct
    void iniciar() {
        try {
            if (!mongoTemplate.collectionExists(COLECCION_ALERTAS)) {
                mongoTemplate.createCollection(COLECCION_ALERTAS);
            }
        } catch (Exception error) {
            // Otro nodo puede crearla a la vez; el Change Stream reintentará si Mongo aún no está disponible.
            LOGGER.debug("No se pudo preparar la colección de alertas antes de abrir el Change Stream", error);
        }
        hiloChangeStream.set(
                Thread.ofVirtual().name("alertas-mongo-change-stream").start(this::escucharCambios));
        latidos.scheduleAtFixedRate(this::enviarLatidos, INTERVALO_LATIDO_SEGUNDOS,
                INTERVALO_LATIDO_SEGUNDOS, TimeUnit.SECONDS);
    }

    public SseEmitter conectar(String usuarioId) {
        SseEmitter emisor = new SseEmitter(TIEMPO_EMISOR_MS);
        emisoresPorUsuario.computeIfAbsent(usuarioId, ignorado -> ConcurrentHashMap.newKeySet()).add(emisor);
        emisor.onCompletion(() -> quitarEmisor(usuarioId, emisor));
        emisor.onTimeout(() -> quitarEmisor(usuarioId, emisor));
        emisor.onError(error -> quitarEmisor(usuarioId, emisor));
        try {
            emisor.send(SseEmitter.event().name("conectado").data("ok"));
        } catch (Exception error) {
            quitarEmisor(usuarioId, emisor);
            emisor.completeWithError(error);
        }
        return emisor;
    }

    @PreDestroy
    void detener() {
        Thread hilo = hiloChangeStream.getAndSet(null);
        if (hilo != null) {
            hilo.interrupt();
        }
        latidos.shutdownNow();
        emisoresPorUsuario.values().forEach(emisores -> emisores.forEach(SseEmitter::complete));
        emisoresPorUsuario.clear();
    }

    private void escucharCambios() {
        List<Bson> filtroInserciones = List.of(
                Aggregates.match(Filters.eq("operationType", "insert")));
        while (!Thread.currentThread().isInterrupted()) {
            try {
                consumirChangeStream(filtroInserciones);
            } catch (Exception error) {
                manejarErrorChangeStream(error);
            }
        }
    }

    private void consumirChangeStream(List<Bson> filtroInserciones) {
        ChangeStreamIterable<Document> flujo = mongoTemplate.getCollection(COLECCION_ALERTAS)
                .watch(filtroInserciones, Document.class)
                .maxAwaitTime(1, TimeUnit.SECONDS);
        BsonDocument token = tokenReanudacion;
        if (token != null) {
            flujo = flujo.resumeAfter(token);
        }
        try (MongoChangeStreamCursor<ChangeStreamDocument<Document>> cursor = flujo.cursor()) {
            while (!Thread.currentThread().isInterrupted() && cursor.hasNext()) {
                ChangeStreamDocument<Document> cambio = cursor.next();
                tokenReanudacion = cambio.getResumeToken();
                Document alerta = cambio.getFullDocument();
                if (alerta != null) {
                    notificar(alerta.getString("usuarioId"));
                }
            }
        }
    }

    private void manejarErrorChangeStream(Exception error) {
        if (Thread.currentThread().isInterrupted()) {
            return;
        }
        LOGGER.warn("Se ha interrumpido el Change Stream de alertas; se reintentará", error);
        try {
            Thread.sleep(1_000L);
        } catch (InterruptedException interrumpido) {
            Thread.currentThread().interrupt();
        }
    }

    private void notificar(String usuarioId) {
        if (usuarioId == null) {
            return;
        }
        Set<SseEmitter> emisores = emisoresPorUsuario.get(usuarioId);
        if (emisores == null) {
            return;
        }
        emisores.forEach(emisor -> {
            try {
                emisor.send(SseEmitter.event().name("alerta").data("actualizar"));
            } catch (Exception error) {
                quitarEmisor(usuarioId, emisor);
                emisor.completeWithError(error);
            }
        });
    }

    private void enviarLatidos() {
        emisoresPorUsuario.forEach((usuarioId, emisores) -> emisores.forEach(emisor -> {
            try {
                emisor.send(SseEmitter.event().comment("latido"));
            } catch (Exception error) {
                quitarEmisor(usuarioId, emisor);
                emisor.completeWithError(error);
            }
        }));
    }

    private void quitarEmisor(String usuarioId, SseEmitter emisor) {
        emisoresPorUsuario.computeIfPresent(usuarioId, (ignorado, emisores) -> {
            emisores.remove(emisor);
            return emisores.isEmpty() ? null : emisores;
        });
    }
}
