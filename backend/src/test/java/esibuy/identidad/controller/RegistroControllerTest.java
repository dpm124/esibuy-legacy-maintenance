package esibuy.identidad.controller;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockPart;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import esibuy.identidad.dto.RegistroClientePeticion;
import esibuy.identidad.dto.RegistroVendedorPeticion;
import esibuy.identidad.service.RegistroService;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = RegistroController.class)
@AutoConfigureMockMvc(addFilters = false)
class RegistroControllerTest {

    private static final String DATOS_CLIENTE = """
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
    private static final String DATOS_VENDEDOR = """
            {
              "nombre": "Luis",
              "apellidos": "Pérez Ruiz",
              "categoriaId": "categoria-1",
              "nombreComercial": "Tienda de Luis",
              "dni": "12345678Z",
              "email": "luis@esibuy.com",
              "password": "ClaveSegura1!",
              "telefono": "123456789",
              "imagen": null
            }
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RegistroService servicioRegistro;

    @Test
    void registraClienteConSolicitudMultipart() throws Exception {
        MockPart datos = parteJson("datos", DATOS_CLIENTE);

        mockMvc.perform(multipart("/api/registro/cliente").part(datos))
                .andExpect(status().isOk());

        verify(servicioRegistro).registrarCliente(any(RegistroClientePeticion.class), isNull());
    }

    @Test
    void registraVendedorConSolicitudMultipart() throws Exception {
        MockPart datos = parteJson("datos", DATOS_VENDEDOR);

        mockMvc.perform(multipart("/api/registro/vendedor").part(datos))
                .andExpect(status().isOk());

        verify(servicioRegistro).registrarVendedor(any(RegistroVendedorPeticion.class), isNull());
    }

    @Test
    void registraClienteConSolicitudJson() throws Exception {
        mockMvc.perform(post("/api/registro/cliente")
                .contentType(MediaType.APPLICATION_JSON)
                .content(DATOS_CLIENTE))
                .andExpect(status().isOk());

        verify(servicioRegistro).registrarCliente(any(RegistroClientePeticion.class), isNull());
    }

    @Test
    void registraVendedorConSolicitudJson() throws Exception {
        mockMvc.perform(post("/api/registro/vendedor")
                .contentType(MediaType.APPLICATION_JSON)
                .content(DATOS_VENDEDOR))
                .andExpect(status().isOk());

        verify(servicioRegistro).registrarVendedor(any(RegistroVendedorPeticion.class), isNull());
    }

    private static MockPart parteJson(String nombre, String contenido) {
        MockPart parte = new MockPart(nombre, contenido.getBytes(StandardCharsets.UTF_8));
        parte.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        return parte;
    }
}
