
package esibuy.security.imagen;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.Locale;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * Servicio reutilizable de validación y procesamiento seguro
 * de imágenes para los diferentes módulos de ESIBuy.
 *
 * <p>Comprueba el tamaño, formato real y dimensiones de una
 * imagen antes de decodificarla y volver a codificarla.</p>
 *
 * <p>El servicio no almacena archivos ni conoce las entidades
 * que utilizan las imágenes.</p>
 */
@Service
public class ImagenSeguraService {

    /**
     * Verifica y procesa una imagen según la política indicada.
     *
     * @param archivo archivo recibido del usuario
     * @param politica restricciones aplicables
     * @return imagen validada y recodificada
     * @throws ImagenInvalidaException si el archivo incumple
     *         alguna restricción de seguridad
     */
    public ImagenProcesada procesar(
            MultipartFile archivo,
            PoliticaImagen politica) {

        validarEntrada(archivo, politica);

        try {
            byte[] bytes = archivo.getBytes();
            validarTamanoBytes(bytes, politica);

            String formatoFirma = validarFirma(bytes, politica);

            return procesarBytes(bytes, politica, formatoFirma);

        } catch (ImagenInvalidaException excepcion) {
            throw excepcion;
        } catch (IOException | RuntimeException excepcion) {
            // Mensaje genérico: no se filtran detalles internos del decodificador.
            throw new ImagenInvalidaException(
                    "No se ha podido procesar la imagen"
            );
        }
    }

    /**
     * Qué: Valida el archivo y la política recibidos.
     * Para qué: Rechazar imágenes vacías o demasiado grandes antes de leerlas.
     * Cómo: Comprueba la presencia del archivo y la política y el tamaño declarado.
     */
    private void validarEntrada(
            MultipartFile archivo,
            PoliticaImagen politica) {

        if (archivo == null || archivo.isEmpty()) {
            throw new ImagenInvalidaException(
                    "La imagen no puede estar vacía"
            );
        }

        if (politica == null) {
            throw new IllegalArgumentException(
                    "La política de imagen es obligatoria"
            );
        }

        if (archivo.getSize() > politica.tamanoMaximoBytes()) {
            throw new ImagenInvalidaException(
                    "La imagen supera el tamaño máximo permitido"
            );
        }
    }

    /**
     * Qué: Comprueba el tamaño real de los bytes leídos.
     * Para qué: Evitar procesar datos vacíos o que excedan la política.
     * Cómo: Compara la longitud con cero y con el límite configurado.
     */
    private void validarTamanoBytes(
            byte[] bytes,
            PoliticaImagen politica) {

        if (bytes.length == 0 ||
                bytes.length > politica.tamanoMaximoBytes()) {
            throw new ImagenInvalidaException(
                    "El tamaño de la imagen no es válido"
            );
        }
    }

    /**
     * Qué: Comprueba la firma binaria (magic numbers) del archivo.
     * Para qué: Rechazar ejecutables, scripts u otros ficheros renombrados como imagen antes de decodificarlos.
     * Cómo: Compara los primeros bytes con las firmas de PNG y JPEG y exige que el formato esté permitido.
     *
     * @return formato detectado por la firma ("png" o "jpeg")
     */
    private String validarFirma(
            byte[] bytes,
            PoliticaImagen politica) {

        String formato = FirmaImagen.detectarFormato(bytes);

        if (formato == null) {
            throw new ImagenInvalidaException(
                    "El archivo no es una imagen JPG o PNG válida"
            );
        }

        if (!politica.formatosPermitidos().contains(formato)) {
            throw new ImagenInvalidaException(
                    "El formato de imagen no está permitido"
            );
        }

        return formato;
    }

    /**
     * Qué: Valida y recodifica los bytes de una imagen.
     * Para qué: Obtener una imagen procesada que cumpla la política.
     * Cómo: Selecciona un lector, verifica formato y dimensiones, decodifica y comprueba el resultado.
     */
    private ImagenProcesada procesarBytes(
            byte[] bytes,
            PoliticaImagen politica,
            String formatoFirma) throws IOException {

        try (ImageInputStream entrada = ImageIO.createImageInputStream(
                new ByteArrayInputStream(bytes))) {

            if (entrada == null) {
                throw new ImagenInvalidaException(
                        "No se puede interpretar la imagen"
                );
            }

            ImageReader lector = obtenerLector(entrada);

            try {
                lector.setInput(entrada);

                String formato = obtenerFormatoValidado(lector, politica);

                // La firma binaria y el formato que decodifica ImageIO deben coincidir.
                if (!formato.equals(formatoFirma)) {
                    throw new ImagenInvalidaException(
                            "El archivo no es una imagen JPG o PNG válida"
                    );
                }

                validarDimensiones(lector, politica);

                BufferedImage imagen = lector.read(0);

                if (imagen == null) {
                    throw new ImagenInvalidaException(
                            "No se puede decodificar la imagen"
                    );
                }

                ImagenProcesada resultado = recodificar(imagen, formato);

                validarTamanoProcesado(resultado, politica);

                return resultado;

            } finally {
                lector.dispose();
            }
        }
    }

    /**
     * Qué: Obtiene un lector para el contenido recibido.
     * Para qué: Interpretar el formato real de la imagen.
     * Cómo: Selecciona el primer lector de ImageIO o rechaza el archivo si no hay ninguno.
     */
    private ImageReader obtenerLector(ImageInputStream entrada) {

        Iterator<ImageReader> lectores = ImageIO.getImageReaders(entrada);

        if (!lectores.hasNext()) {
            throw new ImagenInvalidaException(
                    "El archivo no contiene una imagen válida"
            );
        }

        return lectores.next();
    }

    /**
     * Qué: Obtiene y valida el formato detectado.
     * Para qué: Aceptar únicamente formatos permitidos por la política.
     * Cómo: Normaliza el nombre del lector, unifica jpg con jpeg y comprueba la lista permitida.
     */
    private String obtenerFormatoValidado(
            ImageReader lector,
            PoliticaImagen politica) throws IOException {

        String formato = lector.getFormatName()
                .toLowerCase(Locale.ROOT);

        if ("jpg".equals(formato)) {
            formato = "jpeg";
        }

        if (!politica.formatosPermitidos().contains(formato)) {
            throw new ImagenInvalidaException(
                    "El formato de imagen no está permitido"
            );
        }

        return formato;
    }

    /**
     * Qué: Comprueba las dimensiones de la imagen.
     * Para qué: Rechazar imágenes que excedan los límites antes de decodificarlas.
     * Cómo: Lee ancho y alto y verifica ambos y su producto frente a la política.
     */
    private void validarDimensiones(
            ImageReader lector,
            PoliticaImagen politica) throws IOException {

        int ancho = lector.getWidth(0);
        int alto = lector.getHeight(0);

        long pixeles = (long) ancho * alto;

        if (ancho <= 0 || alto <= 0 ||
                ancho > politica.anchoMaximo() ||
                alto > politica.altoMaximo() ||
                pixeles > politica.pixelesMaximos()) {

            throw new ImagenInvalidaException(
                    "Las dimensiones de la imagen no están permitidas"
            );
        }
    }

    /**
     * Qué: Comprueba el tamaño de la imagen recodificada.
     * Para qué: Garantizar que el resultado no supere el límite de la política.
     * Cómo: Compara sus bytes con el máximo permitido.
     */
    private void validarTamanoProcesado(
            ImagenProcesada resultado,
            PoliticaImagen politica) {

        if (resultado.tamanoBytes() > politica.tamanoMaximoBytes()) {
            throw new ImagenInvalidaException(
                    "La imagen procesada supera el tamaño máximo permitido"
            );
        }
    }
    /**
     * Recodifica una imagen, generando un nuevo archivo
     * a partir de sus píxeles.
     *
     * @param imagen imagen decodificada
     * @param formato formato de salida
     * @return imagen procesada
     */
    private ImagenProcesada recodificar(
            BufferedImage imagen,
            String formato) throws IOException {

        BufferedImage salida = imagen;

        // JPEG no admite transparencia.
        if ("jpeg".equals(formato)) {
            salida = new BufferedImage(
                    imagen.getWidth(),
                    imagen.getHeight(),
                    BufferedImage.TYPE_INT_RGB
            );

            java.awt.Graphics2D graficos = salida.createGraphics();

            try {
                graficos.setColor(java.awt.Color.WHITE);
                graficos.fillRect(
                        0, 0,
                        imagen.getWidth(),
                        imagen.getHeight()
                );
                graficos.drawImage(imagen, 0, 0, null);
            } finally {
                graficos.dispose();
            }
        }

        try (ByteArrayOutputStream salidaBytes =
                     new ByteArrayOutputStream()) {

            boolean codificada = ImageIO.write(
                    salida,
                    formato,
                    salidaBytes
            );

            if (!codificada) {
                throw new IOException(
                        "No hay codificador disponible para el formato"
                );
            }

            return new ImagenProcesada(
                    salidaBytes.toByteArray(),
                    formato,
                    imagen.getWidth(),
                    imagen.getHeight()
            );
        }
    }
}
