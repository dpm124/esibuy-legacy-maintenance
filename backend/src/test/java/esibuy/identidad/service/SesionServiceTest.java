package esibuy.identidad.service;

import esibuy.identidad.dto.SesionCreada;
import esibuy.identidad.model.Sesion;
import esibuy.identidad.repository.SesionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import esibuy.identidad.repository.UsuarioRepository;
import org.springframework.data.mongodb.core.MongoTemplate;

import esibuy.identidad.model.Usuario;
import esibuy.identidad.model.RolUsuario;
import esibuy.identidad.model.EstadoUsuario;

import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import static org.mockito.ArgumentMatchers.eq;

class SesionServiceTest {

    private static final String USUARIO_ID = "0123456789abcdef01234567";

    private SesionRepository sesionRepository;
    private SesionService sesionService;
    private UsuarioRepository usuarioRepository;
    private MongoTemplate mongoTemplate;


    @BeforeEach
    void preparar() {
        sesionRepository = mock(SesionRepository.class);
        usuarioRepository = mock(UsuarioRepository.class);
        mongoTemplate = mock(MongoTemplate.class);

        sesionService = new SesionService(
                sesionRepository,
                usuarioRepository,
                mongoTemplate);
    }


    private static String sha256(String texto) throws Exception {
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(texto.getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(hash);
    }

    @Test
    void iniciarSesionGuardaElHashDelTokenYNuncaElTokenEnClaro() throws Exception {
        Instant antes = Instant.now();

        SesionCreada creada = sesionService.iniciarSesion(USUARIO_ID);

        ArgumentCaptor<Sesion> captor = ArgumentCaptor.forClass(Sesion.class);
        verify(sesionRepository).save(captor.capture());
        Sesion guardada = captor.getValue();
        assertThat(creada.token()).hasSizeGreaterThanOrEqualTo(43);
        assertThat(guardada.getToken()).isEqualTo(sha256(creada.token())).isNotEqualTo(creada.token());
        assertThat(guardada.getUsuarioId()).isEqualTo(USUARIO_ID);
        assertThat(guardada.isActiva()).isTrue();
        assertThat(guardada.getFechaCreacion()).isBetween(antes, Instant.now());
        assertThat(Duration.between(guardada.getFechaCreacion(), guardada.getFechaExpiracion())).isEqualTo(Duration.ofHours(2));
        assertThat(creada.fechaExpiracion()).isEqualTo(guardada.getFechaExpiracion());
    }

    @Test
    void cadaInicioDeSesionGeneraUnTokenDistinto() {
        String primero = sesionService.iniciarSesion(USUARIO_ID).token();
        String segundo = sesionService.iniciarSesion(USUARIO_ID).token();

        assertThat(primero).isNotEqualTo(segundo);
    }

    @Test
    void cerrarSesionBuscaPorElHashYMarcaLaSesionComoInactiva() throws Exception {
        Sesion sesion = new Sesion(USUARIO_ID, sha256("token-de-prueba"), Instant.now(), Instant.now().plusSeconds(60));
        when(sesionRepository.findByToken(sha256("token-de-prueba"))).thenReturn(Optional.of(sesion));

        sesionService.cerrarSesion("token-de-prueba");

        assertThat(sesion.isActiva()).isFalse();
        verify(sesionRepository).save(sesion);
    }

    @Test
    void cerrarSesionConUnTokenDesconocidoNoHaceNada() {
        when(sesionRepository.findByToken(anyString())).thenReturn(Optional.empty());

        sesionService.cerrarSesion("token-inventado");

        verify(sesionRepository, never()).save(any());
    }


    @Test
    void sesionCaducaAlSuperarTiempoDeInactividad() {
        Instant inicio = Instant.parse("2026-11-09T10:00:00Z");

        Sesion sesion = new Sesion(
                USUARIO_ID,
                "hash-token-prueba",
                inicio,
                inicio.plus(Duration.ofHours(2)));

        // Cliente o vendedor: 20 minutos
        assertThat(sesion.estaVigente(
                inicio.plus(Duration.ofMinutes(19)),
                Duration.ofMinutes(20))).isTrue();

        assertThat(sesion.estaVigente(
                inicio.plus(Duration.ofMinutes(20)),
                Duration.ofMinutes(20))).isFalse();

        // Administrador: 15 minutos
        assertThat(sesion.estaVigente(
                inicio.plus(Duration.ofMinutes(15)),
                Duration.ofMinutes(15))).isFalse();
    }

    @Test
    void actividadRenuevaInactividadPeroNoCaducidadAbsoluta() {
        Instant inicio = Instant.parse("2026-11-09T10:00:00Z");

        Sesion sesion = new Sesion(
                USUARIO_ID,
                "hash-token-prueba",
                inicio,
                inicio.plus(Duration.ofHours(2)));

        // El usuario realiza actividad a los 10 minutos.
        sesion.registrarActividad(inicio.plus(Duration.ofMinutes(10)));

        // La ventana de inactividad se cuenta desde esa actividad.
        assertThat(sesion.estaVigente(
                inicio.plus(Duration.ofMinutes(29)),
                Duration.ofMinutes(20))).isTrue();

        assertThat(sesion.estaVigente(
                inicio.plus(Duration.ofMinutes(30)),
                Duration.ofMinutes(20))).isFalse();

        // La actividad nunca amplía las dos horas absolutas.
        assertThat(sesion.estaVigente(
                inicio.plus(Duration.ofHours(2)),
                Duration.ofMinutes(20))).isFalse();
    }

    @Test
    void sesionVigenteDeUsuarioActivoActualizaActividad() throws Exception {
        String token = "token-de-prueba";
        Instant ahora = Instant.now();

        Sesion sesion = new Sesion(
                USUARIO_ID,
                sha256(token),
                ahora,
                ahora.plus(Duration.ofHours(2)));

        Usuario usuario = new Usuario(
                USUARIO_ID,
                "Usuario",
                "Prueba",
                "usuario@ejemplo.test",
                RolUsuario.CLIENTE,
                EstadoUsuario.ACTIVO,
                ahora);

        when(sesionRepository.findByToken(sha256(token)))
                .thenReturn(Optional.of(sesion));

        when(usuarioRepository.findById(USUARIO_ID))
                .thenReturn(Optional.of(usuario));

        when(mongoTemplate.findAndModify(
                any(Query.class),
                any(Update.class),
                any(FindAndModifyOptions.class),
                eq(Sesion.class)))
                .thenReturn(sesion);

        assertThat(sesionService.buscarSesionVigente(token))
                .contains(sesion);

        verify(mongoTemplate).findAndModify(
                any(Query.class),
                any(Update.class),
                any(FindAndModifyOptions.class),
                eq(Sesion.class));
    }

    @Test
    void usuarioBloqueadoNoPuedeRenovarSesion() throws Exception {
        String token = "token-de-prueba";
        Instant ahora = Instant.now();

        Sesion sesion = new Sesion(
                USUARIO_ID,
                sha256(token),
                ahora,
                ahora.plus(Duration.ofHours(2)));

        Usuario usuario = new Usuario(
                USUARIO_ID,
                "Usuario",
                "Prueba",
                "usuario@ejemplo.test",
                RolUsuario.CLIENTE,
                EstadoUsuario.BLOQUEADO,
                ahora);

        when(sesionRepository.findByToken(sha256(token)))
                .thenReturn(Optional.of(sesion));

        when(usuarioRepository.findById(USUARIO_ID))
                .thenReturn(Optional.of(usuario));

        assertThat(sesionService.buscarSesionVigente(token))
                .isEmpty();

        verify(mongoTemplate, never()).findAndModify(
                any(Query.class),
                any(Update.class),
                any(FindAndModifyOptions.class),
                eq(Sesion.class));
    }


}
