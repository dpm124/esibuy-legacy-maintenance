package esibuy.security.contrasenas;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Comprueba filtraciones con el modelo k-anonymity de Pwned Passwords. */
@Component
public class VerificadorContrasenaFiltrada implements ComprobadorContrasenaFiltrada {

    private static final String URL_RANGO = "https://api.pwnedpasswords.com/range/";
    private static final String MENSAJE_NO_DISPONIBLE =
            "No se pudo comprobar la seguridad de la contraseña. Inténtalo de nuevo más tarde.";

    private final HttpClient clienteHttp = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    /**
     * Calcula localmente SHA-1 y solo envía sus cinco primeros caracteres.
     * El servicio devuelve los sufijos del rango para que la comparación final
     * se realice localmente.
     */
    @Override
    public boolean estaFiltrada(String contrasena) {
        String hash = sha1(contrasena);
        String prefijo = hash.substring(0, 5);
        String sufijoBuscado = hash.substring(5);

        HttpRequest solicitud = HttpRequest.newBuilder()
                .uri(URI.create(URL_RANGO + prefijo))
                .timeout(Duration.ofSeconds(5))
                .header("Add-Padding", "true")
                .header("User-Agent", "ESIBuy password screening")
                .GET()
                .build();

        try {
            HttpResponse<String> respuesta = clienteHttp.send(
                    solicitud,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.US_ASCII)
            );

            if (respuesta.statusCode() != 200) {
                throw servicioNoDisponible();
            }

            boolean hayResultados = false;
            for (String linea : respuesta.body().split("\\R")) {
                if (linea.isBlank()) {
                    continue;
                }

                int separador = linea.indexOf(':');
                if (separador <= 0) {
                    throw servicioNoDisponible();
                }

                String sufijo = linea.substring(0, separador).trim();
                String recuento = linea.substring(separador + 1).trim();
                if (!sufijo.matches("(?i)[0-9a-f]{35}")
                        || !recuento.matches("[0-9]+")) {
                    throw servicioNoDisponible();
                }

                hayResultados = true;
                if (sufijo.equalsIgnoreCase(sufijoBuscado)) {
                    return Long.parseLong(recuento) > 0;
                }
            }

            if (!hayResultados) {
                throw servicioNoDisponible();
            }

            return false;
        } catch (InterruptedException excepcion) {
            Thread.currentThread().interrupt();
            throw servicioNoDisponible();
        } catch (java.io.IOException | IllegalArgumentException excepcion) {
            throw servicioNoDisponible();
        }
    }

    private static String sha1(String texto) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-1")
                    .digest(texto.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().withUpperCase().formatHex(digest);
        } catch (NoSuchAlgorithmException excepcion) {
            throw new IllegalStateException("SHA-1 no está disponible", excepcion);
        }
    }

    private static ResponseStatusException servicioNoDisponible() {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, MENSAJE_NO_DISPONIBLE);
    }
}
