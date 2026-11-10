package esibuy.tienda.service;

import esibuy.exception.CategoriaDuplicadaException;
import esibuy.exception.CategoriaEnUsoException;
import esibuy.exception.RecursoNoEncontradoException;
import esibuy.tienda.dto.CategoriaPeticion;
import esibuy.tienda.dto.CategoriaRespuesta;
import esibuy.tienda.model.Categoria;
import esibuy.tienda.repository.CategoriaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CategoriaServiceTest {

    private static final String ID = "0123456789abcdef01234567";
    
    // Constantes para solucionar los Code Smells de SonarQube
    private static final String CAT_HOGAR = "Hogar";
    private static final String CAT_HOGAR_MAYUS = "HOGAR";
    private static final String CAT_DEPORTES = "Deportes";
    private static final String CAT_ELECTRONICA_SIN_TILDE = "Electronica";
    private static final String DESC_CASA = "Casa";

    private CategoriaRepository categoriaRepository;
    private MongoTemplate mongoTemplate;
    private CategoriaService categoriaService;

    @BeforeEach
    void preparar() {
        categoriaRepository = mock(CategoriaRepository.class);
        mongoTemplate = mock(MongoTemplate.class);
        categoriaService = new CategoriaService(categoriaRepository, mongoTemplate);
    }

    private void guardarDevuelveLoRecibido() {
        when(categoriaRepository.save(any(Categoria.class))).thenAnswer(invocacion -> invocacion.getArgument(0));
    }

    @Test
    void crearCategoriaGuardaNombreYDescripcionSinEspaciosExtremos() {
        when(categoriaRepository.existsByNombreIgnoreCase("Electrónica")).thenReturn(false);
        guardarDevuelveLoRecibido();

        CategoriaRespuesta respuesta = categoriaService.crearCategoria(
                new CategoriaPeticion("  Electrónica  ", "  Móviles y portátiles "));

        ArgumentCaptor<Categoria> captor = ArgumentCaptor.forClass(Categoria.class);
        verify(categoriaRepository).save(captor.capture());
        assertThat(captor.getValue().getNombre()).isEqualTo("Electrónica");
        assertThat(captor.getValue().getDescripcion()).isEqualTo("Móviles y portátiles");
        assertThat(captor.getValue().getFechaCreacion()).isNotNull();
        assertThat(captor.getValue().getFechaModificacion()).isNull();
        assertThat(respuesta.descripcion()).isEqualTo("Móviles y portátiles");
    }

    @Test
    void crearCategoriaConNombreDuplicadoLanzaExcepcionSinGuardar() {
        when(categoriaRepository.existsByNombreIgnoreCase(CAT_HOGAR_MAYUS)).thenReturn(true);

        CategoriaPeticion peticion = new CategoriaPeticion(CAT_HOGAR_MAYUS, DESC_CASA);

        assertThatThrownBy(() -> categoriaService.crearCategoria(peticion))
                .isInstanceOf(CategoriaDuplicadaException.class)
                .hasMessageContaining(CAT_HOGAR_MAYUS);
        verify(categoriaRepository, never()).save(any());
    }

    @Test
    void crearCategoriaTraduceElRechazoDelIndiceUnicoADuplicada() {
        when(categoriaRepository.existsByNombreIgnoreCase(CAT_ELECTRONICA_SIN_TILDE)).thenReturn(false);
        when(categoriaRepository.save(any(Categoria.class))).thenThrow(new DuplicateKeyException("nombre_unico"));

        CategoriaPeticion peticion = new CategoriaPeticion(CAT_ELECTRONICA_SIN_TILDE, "Tecnología");

        assertThatThrownBy(() -> categoriaService.crearCategoria(peticion))
                .isInstanceOf(CategoriaDuplicadaException.class)
                .hasMessageContaining(CAT_ELECTRONICA_SIN_TILDE);
    }

    @Test
    void listarCategoriasDevuelveLasCategoriasOrdenadasDelRepositorio() {
        when(categoriaRepository.findAllByOrderByNombreAsc())
                .thenReturn(List.of(new Categoria(CAT_DEPORTES, "Material"), new Categoria(CAT_HOGAR, DESC_CASA)));

        List<CategoriaRespuesta> categorias = categoriaService.listarCategorias();

        assertThat(categorias).extracting(CategoriaRespuesta::nombre).containsExactly(CAT_DEPORTES, CAT_HOGAR);
    }

    @Test
    void actualizarCategoriaCambiaNombreYDescripcionYGuardaLaFechaDeModificacion() {
        Categoria existente = new Categoria(CAT_HOGAR, DESC_CASA);
        when(categoriaRepository.findById(ID)).thenReturn(Optional.of(existente));
        when(categoriaRepository.existsByNombreIgnoreCaseAndIdNot("Hogar y jardín", ID)).thenReturn(false);
        guardarDevuelveLoRecibido();

        CategoriaRespuesta respuesta = categoriaService.actualizarCategoria(
                ID, new CategoriaPeticion(" Hogar y jardín ", "Casa y exterior"));

        assertThat(respuesta.nombre()).isEqualTo("Hogar y jardín");
        assertThat(respuesta.descripcion()).isEqualTo("Casa y exterior");
        assertThat(respuesta.fechaModificacion()).isNotNull();
    }

    @Test
    void actualizarCategoriaInexistenteLanzaNoEncontrada() {
        when(categoriaRepository.findById(ID)).thenReturn(Optional.empty());

        CategoriaPeticion peticion = new CategoriaPeticion(CAT_HOGAR, DESC_CASA);

        assertThatThrownBy(() -> categoriaService.actualizarCategoria(ID, peticion))
                .isInstanceOf(RecursoNoEncontradoException.class);
        verify(categoriaRepository, never()).save(any());
    }

    @Test
    void actualizarCategoriaConElNombreDeOtraLanzaDuplicada() {
        when(categoriaRepository.findById(ID)).thenReturn(Optional.of(new Categoria(CAT_HOGAR, DESC_CASA)));
        when(categoriaRepository.existsByNombreIgnoreCaseAndIdNot(CAT_DEPORTES, ID)).thenReturn(true);

        CategoriaPeticion peticion = new CategoriaPeticion(CAT_DEPORTES, DESC_CASA);

        assertThatThrownBy(() -> categoriaService.actualizarCategoria(ID, peticion))
                .isInstanceOf(CategoriaDuplicadaException.class);
        verify(categoriaRepository, never()).save(any());
    }

    @Test
    void eliminarCategoriaSinUsoLaBorra() {
        when(categoriaRepository.findById(ID)).thenReturn(Optional.of(new Categoria(CAT_HOGAR, DESC_CASA)));
        when(mongoTemplate.exists(any(Query.class), anyString())).thenReturn(false);

        categoriaService.eliminarCategoria(ID);

        verify(categoriaRepository).deleteById(ID);
    }

    @Test
    void eliminarCategoriaUsadaPorProductosLanzaEnUsoSinBorrar() {
        when(categoriaRepository.findById(ID)).thenReturn(Optional.of(new Categoria(CAT_HOGAR, DESC_CASA)));
        when(mongoTemplate.exists(any(Query.class), eq("productos"))).thenReturn(true);

        assertThatThrownBy(() -> categoriaService.eliminarCategoria(ID))
                .isInstanceOf(CategoriaEnUsoException.class)
                .hasMessageContaining(CAT_HOGAR);
        verify(categoriaRepository, never()).deleteById(anyString());
    }

    @Test
    void eliminarCategoriaInexistenteLanzaNoEncontrada() {
        when(categoriaRepository.findById(ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> categoriaService.eliminarCategoria(ID))
                .isInstanceOf(RecursoNoEncontradoException.class);
        verify(categoriaRepository, never()).deleteById(anyString());
    }
}