
package esibuy.identidad.controller;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import esibuy.identidad.dto.ProcesoAutenticacionCreado;
import esibuy.identidad.model.EstadoAutenticacion;
import esibuy.identidad.service.InicioAutenticacionMfaService;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;

/**
 * Comprueba que la autenticación antigua no puede
 * utilizarse para eludir MFA.
 *
 * Ejecuta las reglas HTTP reales de Spring Security.
 */
@SpringBootTest(properties = {
        "spring.mongodb.database=esibuy_mfa_integracion"
})
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(
        named = "ESIBUY_RUN_MONGO_IT",
        matches = "true"
)
class BloqueoLoginAntiguoIntegracionTest {

    private static final String CORREO =
            "usuario@ejemplo.test";

    private static final String CONTRASENA =
            "Contrasena123!";

    private static final String CUERPO = """
            {
                "correo": "usuario@ejemplo.test",
                "contrasena": "Contrasena123!"
            }
            """;

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private InicioAutenticacionMfaService inicioMfa;

    @Test
    void debeBloquearInicioDeSesionAntiguo()
            throws Exception {

        mvc.perform(post("/api/usuarios/iniciar-sesion")
                .contentType(MediaType.APPLICATION_JSON)
                .content(CUERPO))
                .andExpect(resultado -> {
                    int estado = resultado.getResponse()
                            .getStatus();

                    assertTrue(
                            estado == 401 || estado == 403,
                            "El login antiguo debe estar prohibido");
                });
    }

    @Test
    void debePermitirIniciarMfaSinSesion()
            throws Exception {

        ProcesoAutenticacionCreado proceso =
                new ProcesoAutenticacionCreado(
                        "token-temporal-prueba",
                        EstadoAutenticacion
                                .SEGUNDO_FACTOR_PENDIENTE,
                        Instant.now().plusSeconds(600));

        when(inicioMfa.iniciarAutenticacion(
                CORREO, CONTRASENA, "127.0.0.1"))
                .thenReturn(proceso);

        mvc.perform(post("/api/autenticacion-mfa/iniciar")
                .contentType(MediaType.APPLICATION_JSON)
                .content(CUERPO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenProceso")
                        .value("token-temporal-prueba"))
                .andExpect(jsonPath("$.estado")
                        .value("SEGUNDO_FACTOR_PENDIENTE"))
                .andExpect(jsonPath("$.tokenAcceso")
                        .doesNotExist());
    }

        @Test
        void debeDevolverRetryAfterCuandoSeSuperanLosIntentos()
                throws Exception {


                ResponseStatusException error = new ResponseStatusException(
                        HttpStatus.TOO_MANY_REQUESTS,
                        "Demasiados intentos. Inténtalo más tarde") {

                @Override
                public HttpHeaders getHeaders() {
                        HttpHeaders headers = new HttpHeaders();
                        headers.set(HttpHeaders.RETRY_AFTER, "120");
                        return headers;
                }
                };


        when(inicioMfa.iniciarAutenticacion(
                CORREO, CONTRASENA, "127.0.0.1"))
                .thenThrow(error);

        mvc.perform(post("/api/autenticacion-mfa/iniciar")
                .contentType(MediaType.APPLICATION_JSON)
                .content(CUERPO))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string(
                        HttpHeaders.RETRY_AFTER, "120"));
        }

}
