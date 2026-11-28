

package esibuy.security.correo;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

/**
 * Servicio centralizado de envío de correos electrónicos.
 *
 * Reutilizable para autenticación multifactor y recuperación
 * de contraseñas.
 *
 * Las credenciales SMTP se configuran externamente.
 * Si el servidor de correo no está configurado, el envío falla
 * sin simular que el mensaje se ha entregado.
 */
@Service
public class CorreoService {

    private static final String ASUNTO_AUTENTICACION =
            "ESIBuy - Código de verificación";

    private static final String ASUNTO_RECUPERACION =
            "ESIBuy - Recuperación de contraseña";

    private static final String ASUNTO_CAMBIO_CONTRASENA =
            "ESIBuy - Contraseña modificada";

    private final ObjectProvider<JavaMailSender> proveedorCorreo;
    private final String remitente;

    public CorreoService(
            ObjectProvider<JavaMailSender> proveedorCorreo,
            @Value("${ESIBUY_MAIL_FROM:}") String remitente) {

        this.proveedorCorreo = proveedorCorreo;
        this.remitente = remitente;
    }

    /**
     * Envía un código temporal de verificación MFA.
     *
     * No genera, almacena ni valida códigos OTP.
     */
    public void enviarCodigoAutenticacion(
            String destinatario,
            String codigo) {

        validarDatosCodigo(destinatario, codigo);

        String contenido =
                "Tu código de verificación de ESIBuy es: "
                + codigo
                + "\n\nEste código tiene una validez máxima "
                + "de 10 minutos y solo puede utilizarse una vez."
                + "\n\nSi no has solicitado este código, "
                + "ignora el mensaje."
                + "\n\nNo compartas este código con nadie.";

        enviarMensaje(
                destinatario,
                ASUNTO_AUTENTICACION,
                contenido
        );
    }

    /**
     * HU-06: envía el enlace temporal de recuperación.
     *
     * El enlace debe generarse previamente en el servicio
     * de recuperación de contraseñas.
     */
    public void enviarEnlaceRecuperacion(
        String destinatario,
        String enlace) {

    if (enlace == null || enlace.isBlank()) {
        throw new IllegalArgumentException(
                "El enlace de recuperación es obligatorio");
    }

    String contenido = """
            <p>Has solicitado recuperar tu contraseña de ESIBuy.</p>

            <p>Puedes establecer una nueva contraseña
            accediendo al siguiente enlace:</p>

            <p>
                <a href="%s">Recupera tu contraseña</a>
            </p>

            <p>Este enlace caduca a los 10 minutos
            y solo puede utilizarse una vez.</p>

            <p>Si no has solicitado esta recuperación,
            ignora este mensaje.</p>

            <p>No compartas este enlace con nadie.</p>
            """.formatted(HtmlUtils.htmlEscape(enlace));

    enviarMensajeHtml(
            destinatario,
            ASUNTO_RECUPERACION,
            contenido
    );
}
    /**
     * HU-06: notifica que la contraseña ha sido modificada.
     *
     * No incluye contraseñas ni tokens de recuperación.
     */
    public void enviarConfirmacionCambioContrasena(
            String destinatario) {

        String contenido = """
                La contraseña de tu cuenta de ESIBuy se ha modificado correctamente.

                Si has realizado este cambio, no necesitas hacer nada más.

                Si no reconoces esta operación, contacta con el soporte de ESIBuy lo antes posible.""";

        enviarMensaje(
                destinatario,
                ASUNTO_CAMBIO_CONTRASENA,
                contenido
        );
    }

    /**
     * HM-02: Notifica por correo cuando se activa o desactiva un factor de seguridad.
     */
    public void enviarNotificacionCambioSeguridad(
            String destinatario,
            String factor,
            boolean activado) {

        String estado = activado ? "activado" : "desactivado";
        String contenido = """
                Se ha %s el %s en tu cuenta de ESIBuy.

                Si has realizado este cambio, no necesitas hacer nada más.

                Si no reconoces esta operación, entra a tu cuenta y cambia tu contraseña de inmediato.""".formatted(estado, factor);

        enviarMensaje(
                destinatario,
                "ESIBuy - Modificación de seguridad en tu cuenta",
                contenido
        );
    }

    /**
     * Centraliza la configuración y el envío SMTP.
     */
    private void enviarMensaje(
            String destinatario,
            String asunto,
            String contenido) {

        validarDestinatario(destinatario);

        JavaMailSender servidorCorreo =
                proveedorCorreo.getIfAvailable();

        if (servidorCorreo == null
                || remitente == null
                || remitente.isBlank()) {

            throw new IllegalStateException(
                    "El servicio de correo no está configurado");
        }

        SimpleMailMessage mensaje = new SimpleMailMessage();

        mensaje.setFrom(remitente);
        mensaje.setTo(destinatario);
        mensaje.setSubject(asunto);
        mensaje.setText(contenido);

        servidorCorreo.send(mensaje);
    }

        /**
         * Qué: Envía un mensaje de correo HTML.
         * Para qué: Entregar contenido con formato al destinatario.
         * Cómo: Valida el destinatario, comprueba la configuración y prepara y envía un MIME UTF-8.
         */
        private void enviarMensajeHtml(
                String destinatario,
                String asunto,
                String contenidoHtml) {

        validarDestinatario(destinatario);

        JavaMailSender servidorCorreo =
                proveedorCorreo.getIfAvailable();

        if (servidorCorreo == null
                || remitente == null
                || remitente.isBlank()) {

                throw new IllegalStateException(
                        "El servicio de correo no está configurado");
        }

        try {
                MimeMessage mensaje = servidorCorreo.createMimeMessage();

                MimeMessageHelper helper =
                        new MimeMessageHelper(mensaje, "UTF-8");

                helper.setFrom(remitente);
                helper.setTo(destinatario);
                helper.setSubject(asunto);
                helper.setText(contenidoHtml, true);

                servidorCorreo.send(mensaje);

        } catch (MessagingException excepcion) {
                throw new IllegalStateException(
                        "No se pudo preparar el correo HTML",
                        excepcion);
        }
        }

    /**
     * Qué: Comprueba el destinatario de un correo.
     * Para qué: Evitar preparar envíos sin dirección.
     * Cómo: Rechaza los valores nulos o en blanco.
     */
    private static void validarDestinatario(
            String destinatario) {

        if (destinatario == null || destinatario.isBlank()) {
            throw new IllegalArgumentException(
                    "El destinatario es obligatorio");
        }
    }

    /**
     * Qué: Comprueba los datos para enviar un código.
     * Para qué: Evitar envíos sin destinatario o con códigos mal formados.
     * Cómo: Valida el destinatario y exige un código de seis dígitos.
     */
    private static void validarDatosCodigo(
            String destinatario,
            String codigo) {

        validarDestinatario(destinatario);

        if (codigo == null || !codigo.matches("\\d{6}")) {
            throw new IllegalArgumentException(
                    "El código debe contener seis dígitos");
        }
    }
}
