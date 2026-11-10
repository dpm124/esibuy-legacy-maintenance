package esibuy.identidad.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import esibuy.exception.ReglaUsuarioException;
import esibuy.exception.UsuarioNoEncontradoException;
import esibuy.identidad.dto.CrearAdministradorPeticion;
import esibuy.identidad.dto.UsuarioResumenDto;
import esibuy.identidad.mapper.UsuarioMapper;
import esibuy.identidad.model.Administrador;
import esibuy.identidad.model.EstadoUsuario;
import esibuy.identidad.model.RolUsuario;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.AdministradorRepository;
import esibuy.identidad.repository.SesionRepository;
import esibuy.identidad.repository.UsuarioRepository;
import esibuy.security.contrasenas.PoliticaContrasena;

class AdministradorServiceTest {

    private static final String ID_NUEVO = "admin-nuevo";
    private static final String ID_SOLICITANTE = "admin-1";
    private static final String ID_OBJETIVO = "admin-2";
    private static final String CONTRASENA_VALIDA = "ClaveSegura1!";

    private UsuarioRepository usuarioRepository;
    private AdministradorRepository administradorRepository;
    private SesionRepository sesionRepository;
    private AdministradorService servicio;

    @BeforeEach
    void preparar() {
        usuarioRepository = mock(UsuarioRepository.class);
        administradorRepository = mock(AdministradorRepository.class);
        sesionRepository = mock(SesionRepository.class);
        servicio = new AdministradorService(usuarioRepository, administradorRepository, sesionRepository,
                new PoliticaContrasena(), new BCryptPasswordEncoder(), new UsuarioMapper());
    }

    private void guardarAsignaId() {
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(invocacion -> {
            Usuario usuario = invocacion.getArgument(0);
            usuario.setId(ID_NUEVO);
            return usuario;
        });
    }

    private static CrearAdministradorPeticion peticion(String email, String password) {
        return new CrearAdministradorPeticion(" Ana ", "Pérez Ruiz", email, password, " Ciudad Real ");
    }

    private static Usuario usuario(String id, RolUsuario rol) {
        return new Usuario(id, "Nombre", "Apellidos", id + "@esibuy.com", rol, EstadoUsuario.ACTIVO, Instant.now());
    }

    @Test
    @DisplayName("Crear un administrador guarda un usuario ADMIN activo con la contraseña cifrada y su ficha")
    void crearAdministrador_datosValidos_guardaUsuarioYFicha() {
        when(usuarioRepository.existsByEmail("nuevo@esibuy.com")).thenReturn(false);
        guardarAsignaId();

        UsuarioResumenDto resumen = servicio.crearAdministrador(peticion(" Nuevo@Esibuy.com ", CONTRASENA_VALIDA));

        ArgumentCaptor<Usuario> usuarioCaptor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(usuarioCaptor.capture());
        Usuario guardado = usuarioCaptor.getValue();
        assertThat(guardado.getEmail()).isEqualTo("nuevo@esibuy.com");
        assertThat(guardado.getRol()).isEqualTo(RolUsuario.ADMIN);
        assertThat(guardado.getEstado()).isEqualTo(EstadoUsuario.ACTIVO);
        assertThat(guardado.getNombre()).isEqualTo("Ana");
        assertThat(guardado.getPasswordHash()).isNotEqualTo(CONTRASENA_VALIDA).startsWith("$2");

        ArgumentCaptor<Administrador> fichaCaptor = ArgumentCaptor.forClass(Administrador.class);
        verify(administradorRepository).save(fichaCaptor.capture());
        assertThat(fichaCaptor.getValue().getUsuarioId()).isEqualTo(ID_NUEVO);
        assertThat(fichaCaptor.getValue().getSede()).isEqualTo("Ciudad Real");
        assertThat(fichaCaptor.getValue().getFechaIncorporacion()).isNotNull();
        assertThat(resumen.rol()).isEqualTo("ADMIN");
    }

    @Test
    @DisplayName("Un email ya registrado se rechaza con 409 sin guardar nada")
    void crearAdministrador_emailRepetido_devuelveConflicto() {
        when(usuarioRepository.existsByEmail("repetido@esibuy.com")).thenReturn(true);
        CrearAdministradorPeticion peticion = peticion("repetido@esibuy.com", CONTRASENA_VALIDA);

        assertThatThrownBy(() -> servicio.crearAdministrador(peticion))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        excepcion -> assertThat(excepcion.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("Una contraseña débil se rechaza con 400 sin guardar nada")
    void crearAdministrador_contrasenaDebil_devuelveBadRequest() {
        CrearAdministradorPeticion peticion = peticion("nuevo@esibuy.com", "abc");

        assertThatThrownBy(() -> servicio.crearAdministrador(peticion))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        excepcion -> assertThat(excepcion.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("Si falla el guardado de la ficha no queda el usuario huérfano")
    void crearAdministrador_falloAlGuardarFicha_borraElUsuario() {
        guardarAsignaId();
        when(administradorRepository.save(any(Administrador.class))).thenThrow(new IllegalStateException("fallo"));
        CrearAdministradorPeticion peticion = peticion("nuevo@esibuy.com", CONTRASENA_VALIDA);

        assertThatThrownBy(() -> servicio.crearAdministrador(peticion)).isInstanceOf(IllegalStateException.class);
        verify(usuarioRepository).deleteById(ID_NUEVO);
    }

    @Test
    @DisplayName("Un administrador no puede darse de baja a sí mismo")
    void darDeBaja_aSiMismo_lanzaRegla() {
        assertThatThrownBy(() -> servicio.darDeBaja(ID_SOLICITANTE, ID_SOLICITANTE))
                .isInstanceOf(ReglaUsuarioException.class);
        verify(usuarioRepository, never()).deleteById(anyString());
    }

    @Test
    @DisplayName("Solo se puede dar de baja a un administrador")
    void darDeBaja_objetivoNoAdministrador_lanzaRegla() {
        when(usuarioRepository.findById("cliente-1")).thenReturn(Optional.of(usuario("cliente-1", RolUsuario.CLIENTE)));

        assertThatThrownBy(() -> servicio.darDeBaja("cliente-1", ID_SOLICITANTE))
                .isInstanceOf(ReglaUsuarioException.class);
        verify(usuarioRepository, never()).deleteById(anyString());
        verify(sesionRepository, never()).deleteByUsuarioId(anyString());
    }

    @Test
    @DisplayName("Dar de baja a un usuario inexistente devuelve no encontrado")
    void darDeBaja_usuarioInexistente_lanzaNoEncontrado() {
        when(usuarioRepository.findById(ID_OBJETIVO)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.darDeBaja(ID_OBJETIVO, ID_SOLICITANTE))
                .isInstanceOf(UsuarioNoEncontradoException.class);
    }

    @Test
    @DisplayName("La baja borra primero sesiones y ficha y el usuario el último")
    void darDeBaja_administrador_borraEnOrden() {
        when(usuarioRepository.findById(ID_OBJETIVO)).thenReturn(Optional.of(usuario(ID_OBJETIVO, RolUsuario.ADMIN)));
        when(usuarioRepository.countByRolAndEstado(
            RolUsuario.ADMIN, EstadoUsuario.ACTIVO))
            .thenReturn(2L);
        servicio.darDeBaja(ID_OBJETIVO, ID_SOLICITANTE);

        InOrder orden = inOrder(sesionRepository, administradorRepository, usuarioRepository);
        orden.verify(sesionRepository).deleteByUsuarioId(ID_OBJETIVO);
        orden.verify(administradorRepository).deleteByUsuarioId(ID_OBJETIVO);
        orden.verify(usuarioRepository).deleteById(ID_OBJETIVO);
    }

    @Test
    @DisplayName("Si falla el borrado de la ficha el usuario no se elimina")
    void darDeBaja_falloAlBorrarFicha_noBorraElUsuario() {
        when(usuarioRepository.findById(ID_OBJETIVO)).thenReturn(Optional.of(usuario(ID_OBJETIVO, RolUsuario.ADMIN)));
        when(usuarioRepository.countByRolAndEstado(
            RolUsuario.ADMIN, EstadoUsuario.ACTIVO))
            .thenReturn(2L);
        doThrow(new IllegalStateException("fallo")).when(administradorRepository).deleteByUsuarioId(ID_OBJETIVO);

        assertThatThrownBy(() -> servicio.darDeBaja(ID_OBJETIVO, ID_SOLICITANTE))
                .isInstanceOf(IllegalStateException.class);
        verify(usuarioRepository, never()).deleteById(anyString());
    }

    @Test
    @DisplayName("No se puede eliminar al último administrador activo")
    void darDeBaja_ultimoAdministradorActivo_lanzaRegla() {
        when(usuarioRepository.findById(ID_OBJETIVO))
                .thenReturn(Optional.of(
                        usuario(ID_OBJETIVO, RolUsuario.ADMIN)));

        when(usuarioRepository.countByRolAndEstado(
                RolUsuario.ADMIN, EstadoUsuario.ACTIVO))
                .thenReturn(1L);

        assertThatThrownBy(() ->
                servicio.darDeBaja(ID_OBJETIVO, ID_SOLICITANTE))
                .isInstanceOf(ReglaUsuarioException.class);

        verify(usuarioRepository, never()).deleteById(anyString());
        verify(administradorRepository, never()).deleteByUsuarioId(anyString());
        verify(sesionRepository, never()).deleteByUsuarioId(anyString());
    }

    @Test
    @DisplayName("No permite usar el identificador del correo en la contraseña")
    void crearAdministrador_contrasenaConDatosPersonales_devuelveBadRequest() {
        CrearAdministradorPeticion peticion =
                peticion("nuevo@esibuy.com", "NuevoSeguro1!");

        assertThatThrownBy(() -> servicio.crearAdministrador(peticion))
                .isInstanceOfSatisfying(
                        ResponseStatusException.class,
                        excepcion -> assertThat(excepcion.getStatusCode())
                                .isEqualTo(HttpStatus.BAD_REQUEST));

        verify(usuarioRepository, never()).save(any());
    }


}
