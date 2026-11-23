package esibuy.security.imagen;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNotNull;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.mock.web.MockPart;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import esibuy.identidad.controller.RegistroController;
import esibuy.identidad.dto.RegistroClientePeticion;
import esibuy.identidad.service.RegistroService;

/**
 * Comprueba, con los manejadores de errores reales de la aplicación, qué
 * recibe el cliente cuando falla la subida de una imagen en el registro.
 */
@WebMvcTest(controllers = RegistroController.class)
@AutoConfigureMockMvc(addFilters = false)
class ImagenExceptionHandlerTest {

    private static final String DATOS = """
            {
              "nombre": "Ana",
              "apellidos": "García López",
              "fechaNacimiento": "2000-01-01",
              "dni": "12345678Z",
              "email": "ana@esibuy.com",
              "password": "ClaveSegura1!",
              "tipoCliente": "NORMAL",
              "telefono": "123456789",
              "imagen": null
            }
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RegistroService servicioRegistro;

    @Test
    void imagenInvalidaDevuelve400ConSuCodigo() throws Exception {
        doThrow(new ImagenInvalidaException("El archivo no es una imagen JPG o PNG válida"))
                .when(servicioRegistro)
                .registrarCliente(any(RegistroClientePeticion.class), isNotNull());

        mockMvc.perform(peticionConImagen())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("IMAGEN_INVALIDA"))
                .andExpect(jsonPath("$.mensaje")
                        .value("El archivo no es una imagen JPG o PNG válida"));
    }

    @Test
    void archivoDemasiadoGrandeDevuelve413ConMensajeGenerico() throws Exception {
        doThrow(new MaxUploadSizeExceededException(2L * 1024 * 1024))
                .when(servicioRegistro)
                .registrarCliente(any(RegistroClientePeticion.class), isNotNull());

        mockMvc.perform(peticionConImagen())
                .andExpect(status().isContentTooLarge())
                .andExpect(jsonPath("$.codigo").value("ARCHIVO_DEMASIADO_GRANDE"))
                .andExpect(jsonPath("$.mensaje").value(containsString("2 MB")));
    }

    @Test
    void unErrorInesperadoSigueDevolviendoUn500SinDetalles() throws Exception {
        doThrow(new IllegalStateException("detalle interno secreto"))
                .when(servicioRegistro)
                .registrarCliente(any(RegistroClientePeticion.class), isNotNull());

        mockMvc.perform(peticionConImagen())
                .andExpect(status().isInternalServerError())
                .andExpect(content().string(not(containsString("secreto"))));
    }

    private MockMultipartHttpServletRequestBuilder peticionConImagen() {
        MockPart datos = new MockPart("datos", DATOS.getBytes(StandardCharsets.UTF_8));
        datos.getHeaders().setContentType(MediaType.APPLICATION_JSON);

        return multipart("/api/registro/cliente")
                .part(datos)
                .file(new MockMultipartFile(
                        "imagen", "foto.png", "image/png", new byte[] {1, 2, 3}));
    }
}
