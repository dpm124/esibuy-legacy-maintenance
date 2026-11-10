
package esibuy.identidad.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import esibuy.security.imagen.ImagenProcesada;
import esibuy.security.imagen.ImagenSeguraService;
import esibuy.security.imagen.PoliticaImagen;

/**
 * Servicio encargado de gestionar las imágenes de perfil
 * de los usuarios de ESIBuy.
 *
 * <p>Delega la validación y el procesamiento seguro de las
 * imágenes en ImagenSeguraService, permitiendo reutilizar
 * dicha funcionalidad en otros módulos del sistema.</p>
 */
@Service
public class ImagenPerfilService {

    private static final String IMAGEN_DEFECTO =
            "/imagenes/usuarios/default-avatar-user.jpg";

    private static final String RUTA_PUBLICA =
            "/api/imagenes/perfiles/";

    private final Path directorio =
            Paths.get("uploads", "perfiles").toAbsolutePath();

    private final ImagenSeguraService imagenSeguraService;

    /**
     * Inicializa el servicio de imágenes de perfil.
     *
     * @param imagenSeguraService servicio común de seguridad de imágenes
     */
    public ImagenPerfilService(ImagenSeguraService imagenSeguraService) {
        this.imagenSeguraService = imagenSeguraService;
    }

    /**
     * Valida, procesa y almacena una imagen de perfil.
     *
     * <p>Si no se proporciona ninguna imagen, devuelve
     * la ruta del avatar predeterminado.</p>
     *
     * @param imagen archivo proporcionado por el usuario
     * @return ruta pública de la imagen almacenada
     */
    public String guardarImagen(MultipartFile imagen) {

        if (imagen == null || imagen.isEmpty()) {
            return IMAGEN_DEFECTO;
        }

        // Aplicar la política de seguridad de imágenes de perfil.
        ImagenProcesada procesada = imagenSeguraService.procesar(
                imagen,
                PoliticaImagen.perfil()
        );

        // Determinar la extensión según el formato real procesado.
        String extension = "png".equals(procesada.formato())
                ? ".png"
                : ".jpg";

        String nombre = UUID.randomUUID() + extension;

        Path destino = directorio.resolve(nombre);

        try {
            Files.createDirectories(directorio);

            // Almacenar únicamente los bytes procesados.
            Files.write(destino, procesada.contenido());

        } catch (IOException excepcion) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Error al guardar la imagen de perfil",
                    excepcion
            );
        }

        return RUTA_PUBLICA + nombre;
    }

    
    /**
     * Elimina una imagen de perfil almacenada por el sistema.
     *
     * <p>Solo permite eliminar archivos cuyo nombre y ruta
     * coincidan con el formato utilizado por el servicio.
     * No elimina la imagen predeterminada.</p>
     *
     * @param rutaPublica ruta pública de la imagen
     * @throws IOException si se produce un error al eliminar el archivo
     * @throws IllegalArgumentException si la ruta no es válida
     */
    public void eliminarImagen(String rutaPublica) throws IOException {

        if (rutaPublica == null
                || IMAGEN_DEFECTO.equals(rutaPublica)) {
            return;
        }

        if (!rutaPublica.startsWith(RUTA_PUBLICA)) {
            throw new IllegalArgumentException(
                    "La ruta de imagen no es válida"
            );
        }

        String nombreArchivo =
                rutaPublica.substring(RUTA_PUBLICA.length());

        if (!nombreArchivo.matches(
                "[a-fA-F0-9]{8}-[a-fA-F0-9]{4}-[a-fA-F0-9]{4}-"
                + "[a-fA-F0-9]{4}-[a-fA-F0-9]{12}\\.(jpg|png)")) {

            throw new IllegalArgumentException(
                    "El nombre de imagen no es válido"
            );
        }

        Path rutaBase = directorio.toAbsolutePath().normalize();
        Path destino = rutaBase.resolve(nombreArchivo).normalize();

        if (!destino.getParent().equals(rutaBase)) {
            throw new IllegalArgumentException(
                    "La imagen no pertenece al directorio permitido"
            );
        }

        Files.deleteIfExists(destino);
    }

}
