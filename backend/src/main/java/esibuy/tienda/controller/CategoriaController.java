package esibuy.tienda.controller;

import esibuy.tienda.dto.CategoriaOpcion;
import esibuy.tienda.dto.CategoriaPeticion;
import esibuy.tienda.dto.CategoriaRespuesta;
import esibuy.tienda.service.CategoriaService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * HU-26: gestión de categorías (ver, crear, editar y borrar).
 * Solo los administradores pueden usar estos endpoints: lo comprueba Spring Security
 * (ConfiguracionSeguridad → /api/categorias/** exige ROLE_ADMIN), con el rol real de la sesión iniciada.
 * La única excepción es GET /api/categorias/publicas, que el formulario de registro de vendedores necesita.
 */
@RestController
@RequestMapping("/api/categorias")
public class CategoriaController {

    private final CategoriaService categoriaService;

    public CategoriaController(CategoriaService categoriaService) {
        this.categoriaService = categoriaService;
    }

    /**
     * Qué: Lista las categorías disponibles para la administración.
     * Para qué: Mostrar las categorías existentes en el panel.
     * Cómo: Delega la consulta y la conversión de resultados en el servicio.
     */
    @GetMapping
    public List<CategoriaRespuesta> listarCategorias() {
        return categoriaService.listarCategorias();
    }

    /** Lista pública (solo id y nombre) para el desplegable "Categoría" del registro de vendedores. */
    @GetMapping("/publicas")
    public List<CategoriaOpcion> listarOpcionesCategorias() {
        return categoriaService.listarOpciones();
    }

    /**
     * Qué: Recibe los datos de una categoría nueva.
     * Para qué: Permitir su creación desde la administración.
     * Cómo: Valida la petición, delega el alta y devuelve el resultado con estado 201.
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CategoriaRespuesta crearCategoria(@Valid @RequestBody CategoriaPeticion peticion) {
        return categoriaService.crearCategoria(peticion);
    }

    /**
     * Qué: Recibe la modificación de una categoría existente.
     * Para qué: Mantener actualizados sus datos desde la administración.
     * Cómo: Valida la petición y delega la actualización por identificador.
     */
    @PutMapping("/{id}")
    public CategoriaRespuesta actualizarCategoria(@PathVariable String id,
                                                  @Valid @RequestBody CategoriaPeticion peticion) {
        return categoriaService.actualizarCategoria(id, peticion);
    }

    /**
     * Qué: Solicita la eliminación de una categoría.
     * Para qué: Retirarla desde el panel de administración.
     * Cómo: Delega la eliminación por identificador y responde sin contenido.
     */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminarCategoria(@PathVariable String id) {
        categoriaService.eliminarCategoria(id);
    }
}
