package esibuy.tienda.service;

import esibuy.exception.CategoriaDuplicadaException;
import esibuy.exception.CategoriaEnUsoException;
import esibuy.exception.RecursoNoEncontradoException;
import esibuy.tienda.dto.CategoriaOpcion;
import esibuy.tienda.dto.CategoriaPeticion;
import esibuy.tienda.dto.CategoriaRespuesta;
import esibuy.tienda.mapper.CategoriaMapper;
import esibuy.tienda.model.Categoria;
import esibuy.tienda.repository.CategoriaRepository;
import org.bson.types.ObjectId;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class CategoriaService {

    static final String MENSAJE_NO_ENCONTRADA = "La categoría no existe o ya ha sido borrada";
    static final String COLECCION_PRODUCTOS = "productos";
    static final String COLECCION_VENDEDORES = "vendedores";

    private final CategoriaRepository categoriaRepository;
    private final MongoTemplate mongoTemplate;

    public CategoriaService(CategoriaRepository categoriaRepository, MongoTemplate mongoTemplate) {
        this.categoriaRepository = categoriaRepository;
        this.mongoTemplate = mongoTemplate;
    }

    /**
     * Qué: Obtiene las categorías completas.
     * Para qué: Mostrar su información en administración.
     * Cómo: Las consulta ordenadas por nombre y las convierte a respuestas.
     */
    public List<CategoriaRespuesta> listarCategorias() {
        return categoriaRepository.findAllByOrderByNombreAsc().stream()
                .map(CategoriaMapper::aRespuesta)
                .toList();
    }

    /**
     * Qué: Obtiene opciones de categorías.
     * Para qué: Alimentar el selector público del registro.
     * Cómo: Consulta las categorías ordenadas y conserva su identificador y nombre.
     */
    public List<CategoriaOpcion> listarOpciones() {
        return categoriaRepository.findAllByOrderByNombreAsc().stream()
                .map(categoria -> new CategoriaOpcion(categoria.getId(), categoria.getNombre()))
                .toList();
    }

    /**
     * Qué: Crea una categoría.
     * Para qué: Incorporarla al catálogo.
     * Cómo: Elimina espacios exteriores, comprueba el nombre y guarda la categoría.
     */
    public CategoriaRespuesta crearCategoria(CategoriaPeticion peticion) {
        String nombre = peticion.nombre().trim();
        if (categoriaRepository.existsByNombreIgnoreCase(nombre)) {
            throw new CategoriaDuplicadaException(nombre);
        }
        return guardar(new Categoria(nombre, peticion.descripcion().trim()));
    }

    /**
     * Qué: Actualiza una categoría existente.
     * Para qué: Modificar sus datos sin duplicar el nombre de otra categoría.
     * Cómo: Busca la categoría, comprueba el nombre y guarda los datos normalizados.
     */
    public CategoriaRespuesta actualizarCategoria(String id, CategoriaPeticion peticion) {
        Categoria categoria = buscarPorId(id);
        String nombre = peticion.nombre().trim();
        if (categoriaRepository.existsByNombreIgnoreCaseAndIdNot(nombre, id)) {
            throw new CategoriaDuplicadaException(nombre);
        }
        categoria.actualizar(nombre, peticion.descripcion().trim());
        return guardar(categoria);
    }

    /**
     * Qué: Elimina una categoría existente.
     * Para qué: Retirarla sin dejar referencias a una categoría inexistente.
     * Cómo: La busca, comprueba si está en uso y solo entonces la borra.
     */
    public void eliminarCategoria(String id) {
        Categoria categoria = buscarPorId(id);
        if (estaEnUso(id)) {
            throw new CategoriaEnUsoException(categoria.getNombre());
        }
        categoriaRepository.deleteById(id);
    }

    /**
     * Qué: Busca una categoría por identificador.
     * Para qué: Exigir que exista antes de modificarla o eliminarla.
     * Cómo: Consulta el repositorio y lanza una excepción si no la encuentra.
     */
    private Categoria buscarPorId(String id) {
        return categoriaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException(MENSAJE_NO_ENCONTRADA));
    }

    /**
     * Qué: Guarda una categoría y prepara su respuesta.
     * Para qué: Centralizar la persistencia y el tratamiento de nombres duplicados.
     * Cómo: Guarda y convierte el resultado; traduce el error de clave duplicada.
     */
    private CategoriaRespuesta guardar(Categoria categoria) {
        try {
            return CategoriaMapper.aRespuesta(categoriaRepository.save(categoria));
        } catch (DuplicateKeyException excepcion) {
            // El índice único de MongoDB detecta dos altas simultáneas con el mismo nombre
            throw new CategoriaDuplicadaException(categoria.getNombre());
        }
    }

    /**
     * Borrado físico solo si nadie la referencia, para no dejar productos o vendedores con una
     * categoría inexistente. Se consulta por nombre de colección para no depender de las clases
     * de productos y vendedores (las desarrollan otras HU).
     */
    private boolean estaEnUso(String id) {
        // Según cómo se guarde la referencia, puede ser un ObjectId o el id como texto
        List<Object> referencias = ObjectId.isValid(id) ? List.of(new ObjectId(id), id) : List.of(id);
        Query productosQueLaUsan = Query.query(Criteria.where("categorias").in(referencias));
        // En la BBDD actual el vendedor guarda su categoría principal en "categoria" (el id como texto)
        Query vendedoresQueLaUsan = Query.query(Criteria.where("categoria").in(referencias));
        return mongoTemplate.exists(productosQueLaUsan, COLECCION_PRODUCTOS)
                || mongoTemplate.exists(vendedoresQueLaUsan, COLECCION_VENDEDORES);
    }
}
