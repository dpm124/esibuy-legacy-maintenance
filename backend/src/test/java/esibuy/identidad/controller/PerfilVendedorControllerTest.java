package esibuy.identidad.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import esibuy.identidad.dto.ModificarPerfilVendedorPeticion;
import esibuy.identidad.dto.PerfilVendedorDto;
import esibuy.identidad.service.PerfilVendedorService;

@ExtendWith(MockitoExtension.class)
class PerfilVendedorControllerTest {

    private static final String ID = "vendedor-1";
    private static final String RUTA = "/api/vendedores/mi-cuenta";

    private static final String CUERPO_VALIDO = """
            {"nombre":"Marta","apellidos":"Ruiz","nombreComercial":"Tienda Marta",
             "categoriaId":"cat-1","dni":"12345678Z","telefono":"612345678"}
            """;

    @Mock
    private PerfilVendedorService perfilVendedorService;

    @InjectMocks
    private PerfilVendedorController perfilVendedorController;

    private MockMvc mockMvc;

    @BeforeEach
    void prepararMockMvc() {
        mockMvc = MockMvcBuilders.standaloneSetup(perfilVendedorController).build();
    }

    private static PerfilVendedorDto perfil() {
        return new PerfilVendedorDto("Marta", "Ruiz", "marta@esibuy.com", "Tienda Marta", "cat-1",
                "12345678Z", "612345678", null, null);
    }

    @Test
    void obtenerPerfilDevuelveLosDatosDelVendedor() throws Exception {
        when(perfilVendedorService.obtenerPerfil(ID)).thenReturn(perfil());

        mockMvc.perform(get(RUTA).principal(() -> ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Marta"))
                .andExpect(jsonPath("$.email").value("marta@esibuy.com"))
                .andExpect(jsonPath("$.nombreComercial").value("Tienda Marta"))
                .andExpect(jsonPath("$.categoriaId").value("cat-1"));
    }

    @Test
    void modificarPerfilEnviaLosDatosAlServicioYDevuelveElPerfil() throws Exception {
        when(perfilVendedorService.modificarPerfil(eq(ID), any(ModificarPerfilVendedorPeticion.class)))
                .thenReturn(perfil());

        mockMvc.perform(put(RUTA).principal(() -> ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CUERPO_VALIDO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombreComercial").value("Tienda Marta"));

        ArgumentCaptor<ModificarPerfilVendedorPeticion> captor =
                ArgumentCaptor.forClass(ModificarPerfilVendedorPeticion.class);
        verify(perfilVendedorService).modificarPerfil(eq(ID), captor.capture());
        assertThat(captor.getValue().nombreComercial()).isEqualTo("Tienda Marta");
        assertThat(captor.getValue().telefono()).isEqualTo("612345678");
    }

    @Test
    void modificarPerfilConNombreVacioDevuelve400() throws Exception {
        String cuerpo = CUERPO_VALIDO.replace("\"nombre\":\"Marta\"", "\"nombre\":\"  \"");

        mockMvc.perform(put(RUTA).principal(() -> ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(perfilVendedorService);
    }

    @Test
    void modificarPerfilConTelefonoInvalidoDevuelve400() throws Exception {
        String cuerpo = CUERPO_VALIDO.replace("612345678", "12345");

        mockMvc.perform(put(RUTA).principal(() -> ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(perfilVendedorService);
    }
}