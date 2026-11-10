
package esibuy.security.correo;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

/**
 * Pruebas unitarias del servicio de correo electrónico.
 *
 * No realizan conexiones SMTP ni envían mensajes reales.
 */
@ExtendWith(MockitoExtension.class)
class CorreoServiceTest {

    private static final String REMITENTE =
            "no-reply@esibuy.test";

    private static final String DESTINATARIO =
            "usuario@ejemplo.test";

    private static final String CODIGO = "123456";

    @Mock
    private ObjectProvider<JavaMailSender> proveedorCorreo;

    @Mock
    private JavaMailSender servidorCorreo;

    private CorreoService servicio;

    @BeforeEach
    void preparar() {
        servicio = new CorreoService(
                proveedorCorreo,
                REMITENTE);
    }

    @Test
    void debeEnviarCodigoCorrectamente() {
        when(proveedorCorreo.getIfAvailable())
                .thenReturn(servidorCorreo);

        servicio.enviarCodigoAutenticacion(
                DESTINATARIO, CODIGO);

        ArgumentCaptor<SimpleMailMessage> captor =
                ArgumentCaptor.forClass(SimpleMailMessage.class);

        verify(servidorCorreo).send(captor.capture());

        SimpleMailMessage mensaje = captor.getValue();

        assertEquals(REMITENTE, mensaje.getFrom());

        assertArrayEquals(
                new String[] { DESTINATARIO },
                mensaje.getTo());

        assertEquals(
                "ESIBuy - Código de verificación",
                mensaje.getSubject());

        assertNotNull(mensaje.getText());
        assertTrue(mensaje.getText().contains(CODIGO));
        assertTrue(mensaje.getText().contains("10 minutos"));
    }

    @Test
    void debeRechazarEnvioSinServidorConfigurado() {
        when(proveedorCorreo.getIfAvailable())
                .thenReturn(null);

        assertThrows(
                IllegalStateException.class,
                () -> servicio.enviarCodigoAutenticacion(
                        DESTINATARIO, CODIGO));
    }

    @Test
    void debeRechazarRemitenteNoConfigurado() {
        CorreoService sinRemitente = new CorreoService(
                proveedorCorreo, "");

        when(proveedorCorreo.getIfAvailable())
                .thenReturn(servidorCorreo);

        assertThrows(
                IllegalStateException.class,
                () -> sinRemitente.enviarCodigoAutenticacion(
                        DESTINATARIO, CODIGO));

        verifyNoInteractions(servidorCorreo);
    }

    @Test
    void debeRechazarDestinatarioVacio() {
        assertThrows(
                IllegalArgumentException.class,
                () -> servicio.enviarCodigoAutenticacion(
                        " ", CODIGO));

        verifyNoInteractions(proveedorCorreo);
    }

    @Test
    void debeRechazarCodigosInvalidos() {
        assertAll(
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> servicio.enviarCodigoAutenticacion(
                                DESTINATARIO, "12345")),

                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> servicio.enviarCodigoAutenticacion(
                                DESTINATARIO, "1234567")),

                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> servicio.enviarCodigoAutenticacion(
                                DESTINATARIO, "12AB56"))
        );

        verifyNoInteractions(proveedorCorreo);
    }

    @Test
    void debePropagarErrorDelServidorSmtp() {
        when(proveedorCorreo.getIfAvailable())
                .thenReturn(servidorCorreo);

        doThrow(new MailSendException(
                "Servidor SMTP no disponible"))
                .when(servidorCorreo)
                .send(any(SimpleMailMessage.class));

        assertThrows(
                MailSendException.class,
                () -> servicio.enviarCodigoAutenticacion(
                        DESTINATARIO, CODIGO));
    }
}

