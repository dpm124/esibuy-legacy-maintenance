
package esibuy.identidad.config;

import java.nio.file.Path;
import java.nio.file.Paths;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class ImagenConfig implements WebMvcConfigurer {

    /**
     * Qué: Registra la ruta de recursos de imágenes de perfil.
     * Para qué: Servir los archivos guardados desde la API.
     * Cómo: Resuelve el directorio local de perfiles y lo asocia al patrón de URL correspondiente.
     */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {

        Path directorioPerfiles = Paths.get("uploads", "perfiles")
                .toAbsolutePath()
                .normalize();

        registry.addResourceHandler("/api/imagenes/perfiles/**")
                .addResourceLocations(directorioPerfiles.toUri().toString());

        Path directorioProductos = Paths.get("uploads", "productos")
                .toAbsolutePath()
                .normalize();

        registry.addResourceHandler("/api/imagenes/productos/**")
                .addResourceLocations(directorioProductos.toUri().toString());
    }
}
