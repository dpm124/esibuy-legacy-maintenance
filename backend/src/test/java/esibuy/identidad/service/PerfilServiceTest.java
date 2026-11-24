package esibuy.identidad.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import esibuy.exception.RecursoNoEncontradoException;
import esibuy.identidad.dto.ActualizarFactorDto;
import esibuy.identidad.dto.ActualizarSeguridadDto;
import esibuy.identidad.dto.ConfiguracionSeguridadDto;
import esibuy.identidad.dto.ModificarPerfilPeticion;
import esibuy.identidad.dto.PerfilClienteDto;
import esibuy.identidad.model.Cliente;
import esibuy.identidad.model.ConfiguracionTotp;
import esibuy.identidad.model.EstadoUsuario;
import esibuy.identidad.model.RolUsuario;
import esibuy.identidad.model.TipoCliente;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.ClienteRepository;
import esibuy.identidad.repository.ConfiguracionTotpRepository;
import esibuy.identidad.repository.UsuarioRepository;
import esibuy.tienda.repository.CategoriaRepository;

class PerfilServiceTest {

    private static final String ID = "cliente-1";

    private UsuarioRepository usuarioRepository;
    private ClienteRepository clienteRepository;
    private CategoriaRepository categoriaRepository;
    private ClienteService clienteService;
    private ConfiguracionTotpRepository configuracionesTotp;
    private PerfilService servicio;

    @BeforeEach
    void preparar() {
        usuarioRepository = mock(UsuarioRepository.class);
        clienteRepository = mock(ClienteRepository.class);
        categoriaRepository = mock(CategoriaRepository.class);
        clienteService = new ClienteService(clienteRepository);
        configuracionesTotp = mock(ConfiguracionTotpRepository.class);
        servicio = new PerfilService(usuarioRepository, clienteRepository, categoriaRepository, clienteService, configuracionesTotp);
        when(usuarioRepository.findById(ID)).thenReturn(Optional.of(
                new Usuario(ID, "Laura", "García", "laura@esibuy.com", RolUsuario.CLIENTE,
                        EstadoUsuario.ACTIVO, Instant.parse("2026-01-01T00:00:00Z"))));
    }

    private static Cliente cliente() {
        Cliente cliente = new Cliente();
        cliente.setUsuarioId(ID);
        cliente.setDni("12345678Z");
        cliente.setTelefono("612345678");
        cliente.setFechaNacimiento(LocalDate.of(1998, 5, 14));
        cliente.setTipoCliente(TipoCliente.NORMAL);
        return cliente;
    }

    @Test
    @DisplayName("El perfil reúne los datos de la cuenta y de la ficha del cliente")
    void obtenerPerfil_devuelveDatosDelCliente() {
        when(clienteRepository.findByUsuarioId(ID)).thenReturn(Optional.of(cliente()));

        PerfilClienteDto perfil = servicio.obtenerPerfil(ID);

        assertThat(perfil.email()).isEqualTo("laura@esibuy.com");
        assertThat(perfil.telefono()).isEqualTo("612345678");
        assertThat(perfil.tipoCliente()).isEqualTo(TipoCliente.NORMAL);
    }

    @Test
    @DisplayName("Sin ficha de cliente no hay perfil")
    void obtenerPerfil_sinFicha_lanzaNoEncontrado() {
        when(clienteRepository.findByUsuarioId(ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.obtenerPerfil(ID)).isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    @DisplayName("Modificar el perfil guarda ficha y nombre sin tocar el email conservando cliente Normal")
    void modificarPerfil_guardaFichaYNombre() {
        when(clienteRepository.findByUsuarioId(ID)).thenReturn(Optional.of(cliente()));
        ModificarPerfilPeticion peticion = new ModificarPerfilPeticion(" Laura María ", "García López", "87654321x",
                "600111222", LocalDate.of(1995, 3, 2), TipoCliente.NORMAL);

        PerfilClienteDto perfil = servicio.modificarPerfil(ID, peticion);

        ArgumentCaptor<Cliente> captor = ArgumentCaptor.forClass(Cliente.class);
        verify(clienteRepository).save(captor.capture());
        assertThat(captor.getValue().getTipoCliente()).isEqualTo(TipoCliente.NORMAL);
        assertThat(captor.getValue().getDni()).isEqualTo("87654321X");
        verify(usuarioRepository).actualizarDatosBasicos(ID, "Laura María", "García López", "laura@esibuy.com");
        assertThat(perfil.nombre()).isEqualTo("Laura María");
        assertThat(perfil.tipoCliente()).isEqualTo(TipoCliente.NORMAL);
    }

    @Test
    @DisplayName("HDU 329 / Tarea 330: Intento de escalada de cliente Normal a Premium desde edición de perfil lanza 403 Forbidden")
    void modificarPerfil_intentoEscaladaPremium_lanza403Forbidden() {
        Cliente clienteNormal = cliente();
        when(clienteRepository.findByUsuarioId(ID)).thenReturn(Optional.of(clienteNormal));
        ModificarPerfilPeticion peticion = new ModificarPerfilPeticion("Laura María", "García López", "87654321X",
                "600111222", LocalDate.of(1995, 3, 2), TipoCliente.PREMIUM);

        assertThatThrownBy(() -> servicio.modificarPerfil(ID, peticion))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> {
                    ResponseStatusException rse = (ResponseStatusException) ex;
                    assertThat(rse.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(rse.getReason()).contains("No está autorizado");
                });

        assertThat(clienteNormal.getTipoCliente()).isEqualTo(TipoCliente.NORMAL);
    }

    @Test
    @DisplayName("HDU 329 / Tarea 330: Modificar perfil con tipoCliente nulo preserva el estado del cliente")
    void modificarPerfil_tipoClienteNulo_preservaEstado() {
        Cliente clienteNormal = cliente();
        when(clienteRepository.findByUsuarioId(ID)).thenReturn(Optional.of(clienteNormal));
        ModificarPerfilPeticion peticion = new ModificarPerfilPeticion("Laura María", "García López", "87654321X",
                "600111222", LocalDate.of(1995, 3, 2), null);

        PerfilClienteDto perfil = servicio.modificarPerfil(ID, peticion);

        assertThat(perfil.tipoCliente()).isEqualTo(TipoCliente.NORMAL);
        assertThat(clienteNormal.getTipoCliente()).isEqualTo(TipoCliente.NORMAL);
    }

    @Test
    @DisplayName("HDU 329 / Tarea 330: Cliente ya Premium puede modificar sus datos manteniendo estado Premium")
    void modificarPerfil_clienteYaPremium_mantienePremium() {
        Cliente clientePremium = cliente();
        clientePremium.setTipoCliente(TipoCliente.PREMIUM);
        when(clienteRepository.findByUsuarioId(ID)).thenReturn(Optional.of(clientePremium));
        ModificarPerfilPeticion peticion = new ModificarPerfilPeticion("Laura María", "García López", "87654321X",
                "600111222", LocalDate.of(1995, 3, 2), TipoCliente.PREMIUM);

        PerfilClienteDto perfil = servicio.modificarPerfil(ID, peticion);

        assertThat(perfil.tipoCliente()).isEqualTo(TipoCliente.PREMIUM);
    }

    @Test
    @DisplayName("HDU 329 / Tarea 330: Alta oficial suscribe a Premium con éxito")
    void suscribirPremium_altaOficial_actualizaAPremium() {
        Cliente clienteNormal = cliente();
        when(clienteRepository.findByUsuarioId(ID)).thenReturn(Optional.of(clienteNormal));
        when(clienteRepository.save(any(Cliente.class))).thenAnswer(inv -> inv.getArgument(0));

        PerfilClienteDto perfil = servicio.suscribirPremium(ID);

        assertThat(perfil.tipoCliente()).isEqualTo(TipoCliente.PREMIUM);
        assertThat(clienteNormal.getTipoCliente()).isEqualTo(TipoCliente.PREMIUM);
        verify(clienteRepository).save(clienteNormal);
    }

    @Test
    @DisplayName("HDU 48.1: Actualizar categorías favoritas con categorías existentes guarda en el cliente")
    void actualizarCategoriasFavoritas_validas_guardaEnCliente() {
        Cliente c = cliente();
        when(clienteRepository.findByUsuarioId(ID)).thenReturn(Optional.of(c));
        when(categoriaRepository.existsById("cat-tecnologia")).thenReturn(true);
        when(categoriaRepository.existsById("cat-hogar")).thenReturn(true);

        Set<String> resultado = servicio.actualizarCategoriasFavoritas(ID, Set.of("cat-tecnologia", "cat-hogar"));

        assertThat(resultado).containsExactlyInAnyOrder("cat-tecnologia", "cat-hogar");
        verify(clienteRepository).save(c);
        assertThat(c.getCategoriasFavoritas()).containsExactlyInAnyOrder("cat-tecnologia", "cat-hogar");
    }

    @Test
    @DisplayName("HDU 48.1: Actualizar categorías favoritas con una inexistente lanza RecursoNoEncontradoException")
    void actualizarCategoriasFavoritas_inexistente_lanzaExcepcion() {
        when(clienteRepository.findByUsuarioId(ID)).thenReturn(Optional.of(cliente()));
        when(categoriaRepository.existsById("cat-inexistente")).thenReturn(false);
        when(categoriaRepository.existsByNombreIgnoreCase("cat-inexistente")).thenReturn(false);

        assertThatThrownBy(() -> servicio.actualizarCategoriasFavoritas(ID, Set.of("cat-inexistente")))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessageContaining("no existe en la plataforma");
    }

    @Test
    @DisplayName("HDU 48.1: Enviar conjunto vacío limpia las categorías favoritas")
    void actualizarCategoriasFavoritas_vacio_limpiaCategorias() {
        Cliente c = cliente();
        c.setCategoriasFavoritas(Set.of("cat-1"));
        when(clienteRepository.findByUsuarioId(ID)).thenReturn(Optional.of(c));

        Set<String> resultado = servicio.actualizarCategoriasFavoritas(ID, Set.of());

        assertThat(resultado).isEmpty();
        verify(clienteRepository).save(c);
        assertThat(c.getCategoriasFavoritas()).isEmpty();
    }

    @Test
    @DisplayName("HDU 288 / Tarea 308: Obtener categorías favoritas devuelve las asignadas al cliente")
    void obtenerCategoriasFavoritas_clienteConFavoritas_devuelveConjunto() {
        Cliente c = cliente();
        c.setCategoriasFavoritas(Set.of("cat-tecnologia", "cat-hogar"));
        when(clienteRepository.findByUsuarioId(ID)).thenReturn(Optional.of(c));

        Set<String> resultado = servicio.obtenerCategoriasFavoritas(ID);

        assertThat(resultado).containsExactlyInAnyOrder("cat-tecnologia", "cat-hogar");
    }

    @Test
    @DisplayName("HDU 288 / Tarea 308: Obtener categorías favoritas cuando no tiene asignadas devuelve conjunto vacío")
    void obtenerCategoriasFavoritas_clienteSinFavoritas_devuelveVacio() {
        Cliente c = cliente();
        c.setCategoriasFavoritas(null);
        when(clienteRepository.findByUsuarioId(ID)).thenReturn(Optional.of(c));

        Set<String> resultado = servicio.obtenerCategoriasFavoritas(ID);

        assertThat(resultado).isEmpty();
    }

    @Test
    @DisplayName("HDU 48.3: Eliminar categoría favorita existente la quita del cliente y persiste")
    void eliminarCategoriaFavorita_existente_laQuita() {
        Cliente c = cliente();
        c.setCategoriasFavoritas(new java.util.HashSet<>(Set.of("cat-tecnologia", "cat-hogar")));
        when(clienteRepository.findByUsuarioId(ID)).thenReturn(Optional.of(c));

        Set<String> resultado = servicio.eliminarCategoriaFavorita(ID, "cat-hogar");

        assertThat(resultado).containsExactly("cat-tecnologia");
        verify(clienteRepository).save(c);
        assertThat(c.getCategoriasFavoritas()).containsExactly("cat-tecnologia");
    }

    @Test
    @DisplayName("HDU 48.3: Eliminar categoría favorita inexistente o nula no altera el cliente")
    void eliminarCategoriaFavorita_inexistente_noAltera() {
        Cliente c = cliente();
        c.setCategoriasFavoritas(new java.util.HashSet<>(Set.of("cat-tecnologia")));
        when(clienteRepository.findByUsuarioId(ID)).thenReturn(Optional.of(c));

        Set<String> resultado = servicio.eliminarCategoriaFavorita(ID, "cat-otra");

        assertThat(resultado).containsExactly("cat-tecnologia");
    }

    @Test
    @DisplayName("HDU 367 / Tarea 372: Obtener configuración de seguridad de cliente")
    void obtenerConfiguracionSeguridad_devuelveEstadoActual() {
        Usuario u = new Usuario(ID, "Laura", "García", "laura@esibuy.com", RolUsuario.CLIENTE,
                EstadoUsuario.ACTIVO, Instant.now());
        u.setSegundoFactorTotpHabilitado(true);
        u.setTercerFactorCorreoHabilitado(false);
        when(usuarioRepository.findById(ID)).thenReturn(Optional.of(u));
        when(configuracionesTotp.findByUsuarioId(ID)).thenReturn(Optional.empty());

        ConfiguracionSeguridadDto dto = servicio.obtenerConfiguracionSeguridad(ID);

        assertThat(dto.segundoFactorHabilitado()).isTrue();
        assertThat(dto.tercerFactorHabilitado()).isFalse();
        assertThat(dto.totpConfigurado()).isFalse();
    }

    @Test
    @DisplayName("HDU 367 / Tarea 372: Conmutar 2FA persiste el cambio en MongoDB sin borrado físico")
    void conmutarSegundoFactor_persisteEnUsuarioSinBorradoFisico() {
        Usuario u = new Usuario(ID, "Laura", "García", "laura@esibuy.com", RolUsuario.CLIENTE,
                EstadoUsuario.ACTIVO, Instant.now());
        u.setSegundoFactorTotpHabilitado(false);
        when(usuarioRepository.findById(ID)).thenReturn(Optional.of(u));

        ConfiguracionSeguridadDto dto = servicio.conmutarSegundoFactor(ID, true);

        assertThat(u.isSegundoFactorTotpHabilitado()).isTrue();
        verify(usuarioRepository).save(u);
        assertThat(dto.segundoFactorHabilitado()).isTrue();
    }

    @Test
    @DisplayName("HDU 367 / Tarea 372: Conmutar 3FA cuando 2FA está inactivo lanza Bad Request")
    void conmutarTercerFactor_cuandoSegundoFactorInactivo_lanzaExcepcion() {
        Usuario u = new Usuario(ID, "Laura", "García", "laura@esibuy.com", RolUsuario.CLIENTE,
                EstadoUsuario.ACTIVO, Instant.now());
        u.setSegundoFactorTotpHabilitado(false);
        u.setTercerFactorCorreoHabilitado(false);
        when(usuarioRepository.findById(ID)).thenReturn(Optional.of(u));

        assertThatThrownBy(() -> servicio.conmutarTercerFactor(ID, true))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST))
                .hasMessageContaining("segundo factor");
    }

    @Test
    @DisplayName("HDU 367 / Tarea 372: Conmutar 3FA cuando 2FA está activo persiste el cambio sin borrado físico")
    void conmutarTercerFactor_cuandoSegundoFactorActivo_persisteEnUsuarioSinBorradoFisico() {
        Usuario u = new Usuario(ID, "Laura", "García", "laura@esibuy.com", RolUsuario.CLIENTE,
                EstadoUsuario.ACTIVO, Instant.now());
        u.setSegundoFactorTotpHabilitado(true);
        u.setTercerFactorCorreoHabilitado(false);
        when(usuarioRepository.findById(ID)).thenReturn(Optional.of(u));

        ConfiguracionSeguridadDto dto = servicio.conmutarTercerFactor(ID, true);

        assertThat(u.isTercerFactorCorreoHabilitado()).isTrue();
        verify(usuarioRepository).save(u);
        assertThat(dto.tercerFactorHabilitado()).isTrue();
    }

    @Test
    @DisplayName("HDU 367 / Tarea 372: Desactivar 2FA desactiva en cascada el 3FA para no violar la jerarquía de factores")
    void conmutarSegundoFactor_alDesactivarSegundoFactor_desactivaTambienTercerFactor() {
        Usuario u = new Usuario(ID, "Laura", "García", "laura@esibuy.com", RolUsuario.CLIENTE,
                EstadoUsuario.ACTIVO, Instant.now());
        u.setSegundoFactorTotpHabilitado(true);
        u.setTercerFactorCorreoHabilitado(true);
        when(usuarioRepository.findById(ID)).thenReturn(Optional.of(u));

        ConfiguracionSeguridadDto dto = servicio.conmutarSegundoFactor(ID, false);

        assertThat(u.isSegundoFactorTotpHabilitado()).isFalse();
        assertThat(u.isTercerFactorCorreoHabilitado()).isFalse();
        verify(usuarioRepository).save(u);
        assertThat(dto.segundoFactorHabilitado()).isFalse();
        assertThat(dto.tercerFactorHabilitado()).isFalse();
    }

    @Test
    @DisplayName("HDU 367 / Tarea 372: Actualizar configuración intentando activar 3FA sin 2FA lanza Bad Request")
    void actualizarConfiguracionSeguridad_cuandoTercerFactorActivoYSegundoInactivo_lanzaExcepcion() {
        Usuario u = new Usuario(ID, "Laura", "García", "laura@esibuy.com", RolUsuario.CLIENTE,
                EstadoUsuario.ACTIVO, Instant.now());
        u.setSegundoFactorTotpHabilitado(false);
        u.setTercerFactorCorreoHabilitado(false);
        when(usuarioRepository.findById(ID)).thenReturn(Optional.of(u));

        ActualizarSeguridadDto peticion = new ActualizarSeguridadDto(false, true);

        assertThatThrownBy(() -> servicio.actualizarConfiguracionSeguridad(ID, peticion))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST))
                .hasMessageContaining("segundo factor");
    }

    @Test
    @DisplayName("HDU 367 / Tarea 372: Actualizar configuración de seguridad de ambos factores con 2FA activo")
    void actualizarConfiguracionSeguridad_actualizaAmbosFactores() {
        Usuario u = new Usuario(ID, "Laura", "García", "laura@esibuy.com", RolUsuario.CLIENTE,
                EstadoUsuario.ACTIVO, Instant.now());
        u.setSegundoFactorTotpHabilitado(false);
        u.setTercerFactorCorreoHabilitado(false);
        when(usuarioRepository.findById(ID)).thenReturn(Optional.of(u));

        ActualizarSeguridadDto peticion = new ActualizarSeguridadDto(true, true);
        ConfiguracionSeguridadDto dto = servicio.actualizarConfiguracionSeguridad(ID, peticion);

        assertThat(u.isSegundoFactorTotpHabilitado()).isTrue();
        assertThat(u.isTercerFactorCorreoHabilitado()).isTrue();
        verify(usuarioRepository).save(u);
        assertThat(dto.segundoFactorHabilitado()).isTrue();
        assertThat(dto.tercerFactorHabilitado()).isTrue();
    }
}
