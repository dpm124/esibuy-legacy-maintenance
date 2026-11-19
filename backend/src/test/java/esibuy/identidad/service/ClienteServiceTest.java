package esibuy.identidad.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import esibuy.exception.RecursoNoEncontradoException;
import esibuy.identidad.model.Cliente;
import esibuy.identidad.model.TipoCliente;
import esibuy.identidad.repository.ClienteRepository;

class ClienteServiceTest {

    private static final String ID_USUARIO = "cliente-123";

    private ClienteRepository clienteRepository;
    private ClienteService clienteService;

    @BeforeEach
    void setUp() {
        clienteRepository = mock(ClienteRepository.class);
        clienteService = new ClienteService(clienteRepository);
    }

    @Test
    @DisplayName("esPremium devuelve true si el cliente tiene tipo PREMIUM")
    void esPremium_clientePremium_devuelveTrue() {
        Cliente cliente = new Cliente();
        cliente.setUsuarioId(ID_USUARIO);
        cliente.setTipoCliente(TipoCliente.PREMIUM);
        when(clienteRepository.findByUsuarioId(ID_USUARIO)).thenReturn(Optional.of(cliente));

        assertThat(clienteService.esPremium(ID_USUARIO)).isTrue();
    }

    @Test
    @DisplayName("esPremium devuelve false si el cliente es NORMAL o no existe")
    void esPremium_clienteNormalONoExiste_devuelveFalse() {
        Cliente cliente = new Cliente();
        cliente.setUsuarioId(ID_USUARIO);
        cliente.setTipoCliente(TipoCliente.NORMAL);
        when(clienteRepository.findByUsuarioId(ID_USUARIO)).thenReturn(Optional.of(cliente));

        assertThat(clienteService.esPremium(ID_USUARIO)).isFalse();

        when(clienteRepository.findByUsuarioId("inexistente")).thenReturn(Optional.empty());
        assertThat(clienteService.esPremium("inexistente")).isFalse();
    }

    @Test
    @DisplayName("HDU 329 / Tarea 330: validarActualizacionTipoCliente rechaza con 403 Forbidden cuando un cliente Normal intenta pasar a Premium")
    void validarActualizacionTipoCliente_normalAPremium_lanza403Forbidden() {
        Cliente cliente = new Cliente();
        cliente.setUsuarioId(ID_USUARIO);
        cliente.setTipoCliente(TipoCliente.NORMAL);

        assertThatThrownBy(() -> clienteService.validarActualizacionTipoCliente(cliente, TipoCliente.PREMIUM))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> {
                    ResponseStatusException rse = (ResponseStatusException) ex;
                    assertThat(rse.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(rse.getReason()).contains("No está autorizado");
                });
    }

    @Test
    @DisplayName("HDU 329 / Tarea 330: validarActualizacionTipoCliente permite cambios cuando no hay escalada a Premium")
    void validarActualizacionTipoCliente_sinEscalada_noLanzaExcepcion() {
        Cliente clienteNormal = new Cliente();
        clienteNormal.setUsuarioId(ID_USUARIO);
        clienteNormal.setTipoCliente(TipoCliente.NORMAL);

        assertThatCode(() -> clienteService.validarActualizacionTipoCliente(clienteNormal, TipoCliente.NORMAL))
                .doesNotThrowAnyException();
        assertThatCode(() -> clienteService.validarActualizacionTipoCliente(clienteNormal, null))
                .doesNotThrowAnyException();

        Cliente clientePremium = new Cliente();
        clientePremium.setUsuarioId(ID_USUARIO);
        clientePremium.setTipoCliente(TipoCliente.PREMIUM);

        assertThatCode(() -> clienteService.validarActualizacionTipoCliente(clientePremium, TipoCliente.PREMIUM))
                .doesNotThrowAnyException();
        assertThatCode(() -> clienteService.validarActualizacionTipoCliente(clientePremium, TipoCliente.NORMAL))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("HDU 329 / Tarea 330: darDeAltaPremium actualiza a PREMIUM y guarda en base de datos")
    void darDeAltaPremium_clienteExistente_actualizaAPremium() {
        Cliente cliente = new Cliente();
        cliente.setUsuarioId(ID_USUARIO);
        cliente.setTipoCliente(TipoCliente.NORMAL);
        when(clienteRepository.findByUsuarioId(ID_USUARIO)).thenReturn(Optional.of(cliente));
        when(clienteRepository.save(any(Cliente.class))).thenAnswer(inv -> inv.getArgument(0));

        Cliente resultado = clienteService.darDeAltaPremium(ID_USUARIO);

        assertThat(resultado.getTipoCliente()).isEqualTo(TipoCliente.PREMIUM);
        verify(clienteRepository).save(cliente);
    }

    @Test
    @DisplayName("HDU 329 / Tarea 330: darDeAltaPremium con cliente inexistente lanza RecursoNoEncontradoException")
    void darDeAltaPremium_clienteInexistente_lanzaExcepcion() {
        when(clienteRepository.findByUsuarioId(ID_USUARIO)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> clienteService.darDeAltaPremium(ID_USUARIO))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }
}
