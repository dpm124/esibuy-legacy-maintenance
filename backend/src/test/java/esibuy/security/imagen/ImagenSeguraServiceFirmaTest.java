package esibuy.security.imagen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.stream.Stream;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.mock.web.MockMultipartFile;

/**
 * Pruebas de la validación por firma binaria: ficheros que no son
 * imágenes pero se presentan como tales (nombre, extensión y MIME falsos).
 */
class ImagenSeguraServiceFirmaTest {

    private static final String MENSAJE_NO_IMAGEN =
            "El archivo no es una imagen JPG o PNG válida";

    private ImagenSeguraService servicio;
    private PoliticaImagen politica;

    @BeforeEach
    void preparar() {
        servicio = new ImagenSeguraService();
        politica = PoliticaImagen.perfil();
    }

    static Stream<Arguments> archivosQueNoSonImagenes() {
        return Stream.of(
                Arguments.of("programa.png", "image/png",
                        new byte[] {0x4D, 0x5A, (byte) 0x90, 0x00, 0x03, 0x00, 0x00, 0x00, 0x04}),
                Arguments.of("virus.jpg", "image/jpeg",
                        new byte[] {0x7F, 0x45, 0x4C, 0x46, 0x02, 0x01, 0x01, 0x00}),
                Arguments.of("script.png", "image/png",
                        "#!/bin/sh\nrm -rf /\n".getBytes(StandardCharsets.UTF_8)),
                Arguments.of("shell.jpg", "image/jpeg",
                        "<?php system($_GET['c']); ?>".getBytes(StandardCharsets.UTF_8)),
                Arguments.of("documento.png", "image/png",
                        "%PDF-1.4\n%fake".getBytes(StandardCharsets.UTF_8)),
                Arguments.of("aplicacion.jpg", "image/jpeg",
                        new byte[] {0x50, 0x4B, 0x03, 0x04, 0x14, 0x00, 0x00, 0x00}),
                Arguments.of("foto.png.exe", "image/png",
                        new byte[] {0x4D, 0x5A, (byte) 0x90, 0x00}),
                Arguments.of("diminuto.png", "image/png",
                        new byte[] {(byte) 0x89, 0x50})
        );
    }

    @ParameterizedTest(name = "debe rechazar {0} aunque declare {1}")
    @MethodSource("archivosQueNoSonImagenes")
    void debeRechazarArchivosQueNoSonImagenes(
            String nombre, String mime, byte[] contenido) {

        MockMultipartFile archivo =
                new MockMultipartFile("imagen", nombre, mime, contenido);

        ImagenInvalidaException error = assertThrows(
                ImagenInvalidaException.class,
                () -> servicio.procesar(archivo, politica)
        );

        assertEquals(MENSAJE_NO_IMAGEN, error.getMessage());
    }

    @Test
    void debeRechazarGifAunqueSeaUnaImagenReal() throws IOException {
        MockMultipartFile archivo = new MockMultipartFile(
                "imagen", "animacion.png", "image/png",
                generar("gif").toByteArray());

        assertThrows(
                ImagenInvalidaException.class,
                () -> servicio.procesar(archivo, politica)
        );
    }

    @Test
    void debeRechazarFirmaPngConCuerpoCorrupto() {
        byte[] contenido = new byte[64];
        System.arraycopy(
                new byte[] {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A},
                0, contenido, 0, 8);

        assertRechazadaSinDetalles(
                new MockMultipartFile("imagen", "rota.png", "image/png", contenido));
    }

    @Test
    void debeRechazarFirmaJpegConCuerpoCorrupto() {
        byte[] contenido = new byte[64];
        System.arraycopy(
                new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0},
                0, contenido, 0, 4);

        assertRechazadaSinDetalles(
                new MockMultipartFile("imagen", "rota.jpg", "image/jpeg", contenido));
    }

    @Test
    void debeRechazarPngTruncado() throws IOException {
        byte[] completo = generar("png").toByteArray();
        byte[] truncado = java.util.Arrays.copyOf(completo, completo.length / 2);

        assertRechazadaSinDetalles(
                new MockMultipartFile("imagen", "cortada.png", "image/png", truncado));
    }

    @Test
    void debeEliminarContenidoEjecutableAnadidoAlFinalDeUnaImagenReal()
            throws IOException {

        byte[] imagen = generar("png").toByteArray();
        byte[] carga = "MZ-CARGA-EJECUTABLE-OCULTA".getBytes(StandardCharsets.ISO_8859_1);

        byte[] poliglota = new byte[imagen.length + carga.length];
        System.arraycopy(imagen, 0, poliglota, 0, imagen.length);
        System.arraycopy(carga, 0, poliglota, imagen.length, carga.length);

        ImagenProcesada resultado = servicio.procesar(
                new MockMultipartFile("imagen", "poliglota.png", "image/png", poliglota),
                politica);

        String guardado = new String(resultado.contenido(), StandardCharsets.ISO_8859_1);

        assertEquals("png", resultado.formato());
        assertFalse(
                guardado.contains("CARGA-EJECUTABLE-OCULTA"),
                "El archivo almacenado se recodifica y no conserva datos añadidos"
        );
    }

    @Test
    void elNombreDelArchivoNoInfluyeEnLaValidacion() throws IOException {
        MockMultipartFile archivo = new MockMultipartFile(
                "imagen", "foto.png.exe", "application/octet-stream",
                generar("png").toByteArray());

        ImagenProcesada resultado = servicio.procesar(archivo, politica);

        assertEquals("png", resultado.formato());
    }

    @Test
    void elMimeFalsoDeUnaImagenRealNoImpideAceptarla() throws IOException {
        MockMultipartFile archivo = new MockMultipartFile(
                "imagen", "foto.jpg", "text/plain",
                generar("jpeg").toByteArray());

        ImagenProcesada resultado = servicio.procesar(archivo, politica);

        assertEquals("jpeg", resultado.formato());
    }

    /**
     * Comprueba que el rechazo es de tipo ImagenInvalidaException y que el
     * mensaje es genérico: no expone clases internas ni trazas del decodificador.
     */
    private void assertRechazadaSinDetalles(MockMultipartFile archivo) {
        ImagenInvalidaException error = assertThrows(
                ImagenInvalidaException.class,
                () -> servicio.procesar(archivo, politica)
        );

        String mensaje = error.getMessage().toLowerCase();

        assertFalse(mensaje.contains("exception"));
        assertFalse(mensaje.contains("javax"));
        assertFalse(mensaje.contains("imageio"));
    }

    private ByteArrayOutputStream generar(String formato) throws IOException {
        BufferedImage imagen = new BufferedImage(
                50, 50, BufferedImage.TYPE_INT_RGB);

        ByteArrayOutputStream salida = new ByteArrayOutputStream();

        if (!ImageIO.write(imagen, formato, salida)) {
            throw new IOException("Formato no disponible: " + formato);
        }

        return salida;
    }
}
