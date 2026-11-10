
package esibuy.identidad.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import esibuy.identidad.repository.UsuarioRepository;
import esibuy.identidad.service.ControlIntentosAutenticacionService.Factor;

class LoginServiceTest {

    @Test
    void devuelve429ConRetryAfterAlSuperarLimite() {
        UsuarioRepository usuarios = mock(UsuarioRepository.class);
        PasswordEncoder codificador = mock(PasswordEncoder.class);
        ControlIntentosAutenticacionService control =
                mock(ControlIntentosAutenticacionService.class);

        when(control.permitirIntento(
                Factor.CONTRASENA, "usuario@ejemplo.test"))
                .thenReturn(false);

        when(control.permitirIntento(
                Factor.CONTRASENA_IP, "127.0.0.1"))
                .thenReturn(true);

        LoginService servicio =
                new LoginService(usuarios, codificador, control);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> servicio.validarCredenciales(
                        "usuario@ejemplo.test",
                        "Contrasena123!",
                        "127.0.0.1"));

        assertEquals(
                HttpStatus.TOO_MANY_REQUESTS,
                error.getStatusCode());

        String cabecera = error.getHeaders()
                .getFirst(HttpHeaders.RETRY_AFTER);

        assertNotNull(cabecera);

        long segundos = Long.parseLong(cabecera);

        assertTrue(segundos >= 1 && segundos <= 300);

        verifyNoInteractions(usuarios, codificador);
    }
}
