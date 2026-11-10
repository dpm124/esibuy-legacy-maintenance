package esibuy.security.imagen;

import java.util.Set;

/**
 * Define las restricciones de seguridad que debe cumplir una imagen
 * para ser aceptada por el sistema ESIBuy.
 *
 * <p>Esta clase permite configurar diferentes políticas de validación
 * según el contexto en el que se utilice una imagen, como perfiles
 * de usuario, productos u otros módulos de la aplicación.</p>
 *
 * <p>La política establece límites de tamaño, dimensiones, número
 * total de píxeles y formatos admitidos.</p>
 *
 * <p>Esta clase únicamente define las restricciones. La comprobación
 * y el procesamiento de las imágenes corresponden al servicio de
 * seguridad de imágenes.</p>
 *
 * @param tamanoMaximoBytes tamaño máximo permitido del archivo, en bytes
 * @param anchoMaximo anchura máxima permitida, en píxeles
 * @param altoMaximo altura máxima permitida, en píxeles
 * @param pixelesMaximos número máximo permitido de píxeles
 * @param formatosPermitidos conjunto de formatos de imagen admitidos
 */
public record PoliticaImagen(
        long tamanoMaximoBytes,
        int anchoMaximo,
        int altoMaximo,
        long pixelesMaximos,
        Set<String> formatosPermitidos
) {

    /**
     * Valida los parámetros de configuración de la política.
     *
     * <p>Todos los límites numéricos deben ser positivos y debe
     * existir al menos un formato permitido.</p>
     *
     * <p>El conjunto de formatos se copia para garantizar que
     * la configuración no pueda modificarse posteriormente.</p>
     *
     * @throws IllegalArgumentException si algún límite no es positivo
     *         o si no se especifican formatos permitidos
     */
    public PoliticaImagen {
        if (tamanoMaximoBytes <= 0 ||
                anchoMaximo <= 0 ||
                altoMaximo <= 0 ||
                pixelesMaximos <= 0) {
            throw new IllegalArgumentException(
                    "Los limites de imagen deben ser positivos"
            );
        }

        if (formatosPermitidos == null || formatosPermitidos.isEmpty()) {
            throw new IllegalArgumentException(
                    "Debe permitirse al menos un formato de imagen"
            );
        }

        formatosPermitidos = Set.copyOf(formatosPermitidos);
    }

    /**
     * Crea la política de seguridad para imágenes de perfil de usuario.
     *
     * <p>Establece las siguientes restricciones:</p>
     * <ul>
     *   <li>Tamaño máximo del archivo: 2 MB.</li>
     *   <li>Anchura máxima: 2048 píxeles.</li>
     *   <li>Altura máxima: 2048 píxeles.</li>
     *   <li>Número máximo de píxeles: 4.000.000.</li>
     *   <li>Formatos permitidos: JPEG y PNG.</li>
     * </ul>
     *
     * @return política de validación para imágenes de perfil
     */
    public static PoliticaImagen perfil() {
        return new PoliticaImagen(
                2L * 1024 * 1024,
                2048,
                2048,
                4_000_000L,
                Set.of("jpeg", "png")
        );
    }
}
