
package esibuy.tienda.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import esibuy.security.imagen.ImagenProcesada;
import esibuy.security.imagen.ImagenSeguraService;
import esibuy.security.imagen.PoliticaImagen;

/**
 * Gestiona el almacenamiento seguro de las imágenes de productos.
 * Delega la validación y el procesamiento en ImagenSeguraService.
 */
@Service
public class ImagenProductoService {

    private static final String RUTA_PUBLICA =
            "/api/imagenes/productos/";

    private static final Path DIRECTORIO =
            Paths.get("uploads", "productos")
                    .toAbsolutePath()
                    .normalize();

    private final ImagenSeguraService imagenSeguraService;

    public ImagenProductoService(ImagenSeguraService imagenSeguraService) {
        this.imagenSeguraService = imagenSeguraService;
    }

    /**
     * Valida, procesa y almacena una imagen de producto.
     *
     * @return ruta pública de la imagen almacenada
     */
    public String guardarImagen(MultipartFile imagen) {

        if (imagen == null || imagen.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Debes seleccionar una imagen del producto"
            );
        }

        ImagenProcesada procesada = imagenSeguraService.procesar(
                imagen,
                PoliticaImagen.perfil()
        );

        String extension = "png".equals(procesada.formato())
                ? ".png"
                : ".jpg";

        String nombre = UUID.randomUUID() + extension;
        Path destino = DIRECTORIO.resolve(nombre);

        try {
            Files.createDirectories(DIRECTORIO);

            Files.write(
                    destino,
                    procesada.contenido(),
                    StandardOpenOption.CREATE_NEW
            );

        } catch (IOException excepcion) {
            try {
                Files.deleteIfExists(destino);
            } catch (IOException errorLimpieza) {
                excepcion.addSuppressed(errorLimpieza);
            }

            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Error al guardar la imagen del producto",
                    excepcion
            );
        }

        return RUTA_PUBLICA + nombre;
    }

    /**
     * Elimina una imagen previamente almacenada.
     * Solo permite borrar archivos del directorio de productos
     * cuyo nombre coincida con el formato generado.
     */
    public void eliminarImagen(String rutaPublica) throws IOException {

        if (rutaPublica == null
                || !rutaPublica.startsWith(RUTA_PUBLICA)) {
            throw new IllegalArgumentException(
                    "La ruta de imagen no es válida"
            );
        }

        String nombre = rutaPublica.substring(RUTA_PUBLICA.length());

        if (!nombre.matches(
                "[a-fA-F0-9]{8}-[a-fA-F0-9]{4}-[a-fA-F0-9]{4}-"
                + "[a-fA-F0-9]{4}-[a-fA-F0-9]{12}\\.(jpg|png)")) {
            throw new IllegalArgumentException(
                    "El nombre de imagen no es válido"
            );
        }

        Path destino = DIRECTORIO.resolve(nombre).normalize();

        if (!destino.getParent().equals(DIRECTORIO)) {
            throw new IllegalArgumentException(
                    "La imagen no pertenece al directorio permitido"
            );
        }

        Files.deleteIfExists(destino);
    }
}
