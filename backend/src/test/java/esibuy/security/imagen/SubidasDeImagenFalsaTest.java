package esibuy.security.imagen;

import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import esibuy.identidad.service.ImagenPerfilService;
import esibuy.tienda.service.ImagenProductoService;

/**
 * Comprueba que los dos puntos de subida de imágenes del backend
 * (foto de perfil y registro, e imagen de producto) rechazan un
 * ejecutable renombrado como imagen y no llegan a guardar nada.
 */
class SubidasDeImagenFalsaTest {

    private static MockMultipartFile ejecutableRenombrado() {
        return new MockMultipartFile(
                "imagen",
                "programa.png",
                "image/png",
                new byte[] {0x4D, 0x5A, (byte) 0x90, 0x00, 0x03, 0x00, 0x00, 0x00}
        );
    }

    private static MockMultipartFile scriptRenombrado() {
        return new MockMultipartFile(
                "imagen",
                "foto.jpg",
                "image/jpeg",
                "<?php system($_GET['c']); ?>".getBytes(StandardCharsets.UTF_8)
        );
    }

    @Test
    void laImagenDePerfilRechazaUnEjecutableRenombrado() {
        ImagenPerfilService servicio =
                new ImagenPerfilService(new ImagenSeguraService());

        assertThrows(
                ImagenInvalidaException.class,
                () -> servicio.guardarImagen(ejecutableRenombrado())
        );
        assertThrows(
                ImagenInvalidaException.class,
                () -> servicio.guardarImagen(scriptRenombrado())
        );
    }

    @Test
    void laImagenDeProductoRechazaUnEjecutableRenombrado() {
        ImagenProductoService servicio =
                new ImagenProductoService(new ImagenSeguraService());

        assertThrows(
                ImagenInvalidaException.class,
                () -> servicio.guardarImagen(ejecutableRenombrado())
        );
        assertThrows(
                ImagenInvalidaException.class,
                () -> servicio.guardarImagen(scriptRenombrado())
        );
    }
}
