package esibuy.identidad.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;

import esibuy.identidad.mapper.UsuarioMapper;
import esibuy.identidad.model.EstadoUsuario;
import esibuy.identidad.model.RolUsuario;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.UsuarioRepository;

class UsuarioPaginacionServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private MongoTemplate mongoTemplate;

    private UsuarioService servicio;

    @BeforeEach
    void preparar() {
        MockitoAnnotations.openMocks(this);
        servicio = new UsuarioService(usuarioRepository, new UsuarioMapper(), mongoTemplate);
    }

    @Test
    void obtenerTodos_aplicaFiltrosAntesDePaginar_yDevuelveMetadatosSinCamposSensibles() {
        Usuario primero = usuario("cliente-1", "ana@example.com");
        Usuario segundo = usuario("cliente-2", "ana2@example.com");
        when(mongoTemplate.count(any(Query.class), eq(Usuario.class))).thenReturn(25L);
        when(mongoTemplate.find(any(Query.class), eq(Usuario.class))).thenReturn(List.of(primero, segundo));

        Page<?> resultado = servicio.obtenerTodos(
                RolUsuario.CLIENTE,
                EstadoUsuario.ACTIVO,
                "ana",
                PageRequest.of(1, 10));

        assertThat(resultado.getContent()).hasSize(2);
        assertThat(resultado.getTotalElements()).isEqualTo(25);
        assertThat(resultado.getTotalPages()).isEqualTo(3);
        assertThat(resultado.getNumber()).isEqualTo(1);
        assertThat(resultado.getSize()).isEqualTo(10);
        assertThat(resultado.getContent().get(0)).isInstanceOf(esibuy.identidad.dto.UsuarioResumenDto.class);
        assertThat(resultado.getContent().get(0).toString()).doesNotContain("hash-secreto");

        ArgumentCaptor<Query> consultas = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).count(consultas.capture(), eq(Usuario.class));
        Query consultaConteo = consultas.getValue();
        assertThat(consultaConteo.getQueryObject().toString())
                .contains("rol")
                .contains("CLIENTE")
                .contains("estado")
                .contains("ACTIVO")
                .contains("$or")
                .contains("ana");
        assertThat(consultaConteo.getSkip()).isZero();
        assertThat(consultaConteo.getLimit()).isZero();

        verify(mongoTemplate).find(consultas.capture(), eq(Usuario.class));
        Query consultaPagina = consultas.getValue();
        assertThat(consultaPagina.getQueryObject().toString())
                .contains("rol")
                .contains("CLIENTE")
                .contains("estado")
                .contains("ACTIVO")
                .contains("$or")
                .contains("ana");
        assertThat(consultaPagina.getSkip()).isEqualTo(10);
        assertThat(consultaPagina.getLimit()).isEqualTo(10);
        assertThat(consultaPagina.getFieldsObject().get("passwordHash")).isEqualTo(0);
    }

    private static Usuario usuario(String id, String email) {
        Usuario usuario = new Usuario(id, "Ana", "Apellidos", email,
                RolUsuario.CLIENTE, EstadoUsuario.ACTIVO, Instant.now());
        usuario.setPasswordHash("hash-secreto");
        return usuario;
    }
}
