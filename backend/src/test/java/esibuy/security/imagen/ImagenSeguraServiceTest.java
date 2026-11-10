
package esibuy.security.imagen;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

class ImagenSeguraServiceTest {

    private ImagenSeguraService servicio;
    private PoliticaImagen politica;

    @BeforeEach
    void preparar() {
        servicio = new ImagenSeguraService();
        politica = PoliticaImagen.perfil();
    }

    @Test
    void debeAceptarImagenPngValida() throws IOException {
        MockMultipartFile archivo = crearImagen("png", 100, 100);

        ImagenProcesada resultado = servicio.procesar(archivo, politica);

        assertNotNull(resultado);
        assertEquals("png", resultado.formato());
        assertEquals(100, resultado.ancho());
        assertEquals(100, resultado.alto());
        assertTrue(resultado.tamanoBytes() > 0);
    }

    @Test
    void debeAceptarImagenJpegValida() throws IOException {
        MockMultipartFile archivo = crearImagen("jpeg", 100, 100);

        ImagenProcesada resultado = servicio.procesar(archivo, politica);

        assertNotNull(resultado);
        assertEquals("jpeg", resultado.formato());
        assertEquals(100, resultado.ancho());
        assertEquals(100, resultado.alto());
    }

    @Test
    void debeRechazarArchivoVacio() {
        MockMultipartFile archivo = new MockMultipartFile(
                "imagen", "vacia.png", "image/png", new byte[0]
        );

        assertThrows(
                ImagenInvalidaException.class,
                () -> servicio.procesar(archivo, politica)
        );
    }

    @Test
    void debeRechazarArchivoQueNoEsImagen() {
        MockMultipartFile archivo = new MockMultipartFile(
                "imagen",
                "falsa.png",
                "image/png",
                "Esto no es una imagen".getBytes(
                        java.nio.charset.StandardCharsets.UTF_8)
        );

        assertThrows(
                ImagenInvalidaException.class,
                () -> servicio.procesar(archivo, politica)
        );
    }

    @Test
    void debeRechazarImagenConDimensionesExcesivas() throws IOException {
        MockMultipartFile archivo = crearImagen("png", 2100, 100);

        assertThrows(
                ImagenInvalidaException.class,
                () -> servicio.procesar(archivo, politica)
        );
    }

    @Test
    void debeRechazarArchivoDemasiadoGrande() {
        byte[] contenido = new byte[2 * 1024 * 1024 + 1];

        MockMultipartFile archivo = new MockMultipartFile(
                "imagen", "grande.png", "image/png", contenido
        );

        assertThrows(
                ImagenInvalidaException.class,
                () -> servicio.procesar(archivo, politica)
        );
    }

    @Test
    void debeRechazarFormatoNoPermitido() throws IOException {
        MockMultipartFile archivo = crearImagen("gif", 100, 100);

        assertThrows(
                ImagenInvalidaException.class,
                () -> servicio.procesar(archivo, politica)
        );
    }

    @Test
    void debeDetectarFormatoRealAunqueMimeSeaFalso() throws IOException {
        MockMultipartFile original = crearImagen("png", 100, 100);

        MockMultipartFile archivo = new MockMultipartFile(
                "imagen",
                "falsa.jpg",
                "image/jpeg",
                original.getBytes()
        );

        ImagenProcesada resultado = servicio.procesar(archivo, politica);

        assertEquals("png", resultado.formato());
    }

    /**
     * Genera una imagen real para utilizarla en las pruebas.
     */
    private MockMultipartFile crearImagen(
            String formato, int ancho, int alto) throws IOException {

        BufferedImage imagen = new BufferedImage(
                ancho,
                alto,
                BufferedImage.TYPE_INT_RGB
        );

        ByteArrayOutputStream salida = new ByteArrayOutputStream();

        if (!ImageIO.write(imagen, formato, salida)) {
            throw new IOException("Formato no disponible: " + formato);
        }

        return new MockMultipartFile(
                "imagen",
                "prueba." + formato,
                "image/" + formato,
                salida.toByteArray()
        );
    }

    
    @Test
    void debeRechazarImagenSiRecodificadaSuperaLimite() throws IOException {
        MockMultipartFile archivo = crearImagen("png", 100, 100);

        // El archivo original cumple el límite,
        // pero el resultado no debe superarlo.
        long limite = archivo.getSize();

        PoliticaImagen politicaRestrictiva = new PoliticaImagen(
                limite,
                2048,
                2048,
                4_000_000L,
                java.util.Set.of("png")
        );

        ImagenProcesada resultado =
                servicio.procesar(archivo, politicaRestrictiva);

        assertTrue(
                resultado.tamanoBytes() <= limite,
                "La imagen almacenada no debe superar el límite"
        );
    }

}
