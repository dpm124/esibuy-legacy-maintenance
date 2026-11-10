package esibuy.identidad.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import esibuy.exception.RecursoNoEncontradoException;
import esibuy.identidad.dto.MetodoPagoPeticion;
import esibuy.identidad.dto.MetodoPagoRespuesta;
import esibuy.identidad.dto.TipoMetodoPagoRespuesta;
import esibuy.identidad.service.MetodoPagoService;

/**
 * HU-10, HU-11, HU-13 y HU-14: pruebas del controlador /api/metodos-pago (GET de la lista, GET de los tipos,
 * POST, PUT y DELETE).
 *
 * Como DireccionControllerTest: MockMvc simula la petición y el servicio es falso. Quién puede llamarlo
 * (solo CLIENTE) se prueba con la seguridad real en MetodoPagoSeguridadTest.
 */
@WebMvcTest(controllers = MetodoPagoController.class)
// La seguridad se prueba aparte: aquí se desactivan sus filtros para probar solo el controlador
@AutoConfigureMockMvc(addFilters = false)
class MetodoPagoControllerTest {

    private static final String URL_METODOS_PAGO = "/api/metodos-pago";
    private static final String ID_CLIENTE = "6650f1a2b3c4d5e6f7a8b9c0";
    /** HU-11: cuerpo JSON de una Visa, como lo envía el formulario (solo los datos de una tarjeta). */
    private static final String VISA_VALIDA = """
            {
              "codigoTipo": "VISA",
              "titular": "Laura García López",
              "numeroTarjeta": "4242 4242 4242 4242",
              "caducidad": "12/28",
              "cvc": "123"
            }
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MetodoPagoService metodoPagoService;

    @Test
    @DisplayName("Devuelve 200 con los métodos del cliente y sin ningún dato sensible")
    void listarMisMetodosPago_devuelveLosMetodosDelCliente() throws Exception {
        // Preparación: el servicio falso devuelve una tarjeta y un Bizum de este cliente
        when(metodoPagoService.listarMetodosPagoDelCliente(ID_CLIENTE)).thenReturn(List.of(
                new MetodoPagoRespuesta("m1", "VISA", "Visa", "TARJETA", "/imagenes/metodos-pago/visa.svg",
                        "Laura García López", "•••• 4242", "12/28"),
                new MetodoPagoRespuesta("m2", "BIZUM", "Bizum", "BIZUM", "/imagenes/metodos-pago/bizum.svg",
                        null, "••• ••• 678", null)));

        // Acción y comprobación: 200 y el JSON con los dos métodos
        mockMvc.perform(get(URL_METODOS_PAGO).principal(() -> ID_CLIENTE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value("m1"))
                .andExpect(jsonPath("$[0].tipo").value("Visa"))
                .andExpect(jsonPath("$[0].logo").value("/imagenes/metodos-pago/visa.svg"))
                .andExpect(jsonPath("$[0].detalle").value("•••• 4242"))
                .andExpect(jsonPath("$[1].detalle").value("••• ••• 678"))
                // Nunca salen de la API el id del usuario ni los datos completos
                .andExpect(jsonPath("$[0].usuarioId").doesNotExist())
                .andExpect(jsonPath("$[1].telefono").doesNotExist())
                .andExpect(jsonPath("$[0].iban").doesNotExist())
                .andExpect(jsonPath("$[0].correo").doesNotExist());

        verify(metodoPagoService).listarMetodosPagoDelCliente(ID_CLIENTE);
    }

    @Test
    @DisplayName("Un cliente sin métodos de pago recibe 200 con una lista vacía")
    void listarMisMetodosPago_sinMetodos_devuelveListaVacia() throws Exception {
        when(metodoPagoService.listarMetodosPagoDelCliente(ID_CLIENTE)).thenReturn(List.of());

        mockMvc.perform(get(URL_METODOS_PAGO).principal(() -> ID_CLIENTE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    // ---- HU-11: tipos disponibles y añadir método de pago ----

    @Test
    @DisplayName("HU-11: devuelve 200 con los tipos que ofrece la plataforma, en su orden")
    void listarTiposDisponibles_devuelveLosTipos() throws Exception {
        when(metodoPagoService.listarTiposDisponibles()).thenReturn(List.of(
                new TipoMetodoPagoRespuesta("VISA", "Visa", "TARJETA", "/imagenes/metodos-pago/visa.svg"),
                new TipoMetodoPagoRespuesta("BIZUM", "Bizum", "BIZUM", "/imagenes/metodos-pago/bizum.png")));

        mockMvc.perform(get(URL_METODOS_PAGO + "/tipos").principal(() -> ID_CLIENTE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].codigo").value("VISA"))
                .andExpect(jsonPath("$[0].categoria").value("TARJETA"))
                .andExpect(jsonPath("$[1].logo").value("/imagenes/metodos-pago/bizum.png"));
    }

    @Test
    @DisplayName("HU-11: un método válido se guarda para el cliente de la sesión y responde 201, ya oculto")
    void crearMetodoPago_datosValidos_devuelve201() throws Exception {
        when(metodoPagoService.crearMetodoPago(eq(ID_CLIENTE), any(MetodoPagoPeticion.class))).thenReturn(
                new MetodoPagoRespuesta("m9", "VISA", "Visa", "TARJETA", "/imagenes/metodos-pago/visa.svg",
                        "Laura García López", "•••• 4242", "12/28"));

        mockMvc.perform(post(URL_METODOS_PAGO).principal(() -> ID_CLIENTE)
                        .contentType(MediaType.APPLICATION_JSON).content(VISA_VALIDA))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("m9"))
                .andExpect(jsonPath("$.detalle").value("•••• 4242"))
                // El número entero no vuelve nunca al navegador
                .andExpect(jsonPath("$.numeroTarjeta").doesNotExist());

        verify(metodoPagoService).crearMetodoPago(eq(ID_CLIENTE), any(MetodoPagoPeticion.class));
    }

    @Test
    @DisplayName("HU-11: sin elegir tipo responde 400 con un mensaje claro y no se guarda")
    void crearMetodoPago_sinTipo_devuelve400() throws Exception {
        mockMvc.perform(post(URL_METODOS_PAGO).principal(() -> ID_CLIENTE)
                        .contentType(MediaType.APPLICATION_JSON).content(VISA_VALIDA.replace("VISA", "")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("Elige un método de pago"));

        verifyNoInteractions(metodoPagoService);
    }

    @Test
    @DisplayName("HU-11: un dato más largo de lo que admite la base de datos responde 400 y no se guarda")
    void crearMetodoPago_titularDemasiadoLargo_devuelve400() throws Exception {
        mockMvc.perform(post(URL_METODOS_PAGO).principal(() -> ID_CLIENTE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VISA_VALIDA.replace("Laura García López", "L".repeat(101))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("El titular no puede superar los 100 caracteres"));

        verifyNoInteractions(metodoPagoService);
    }

    @Test
    @DisplayName("HU-11: si el servicio rechaza los datos (tipo no ofrecido, dato que falta) responde 400 con su motivo")
    void crearMetodoPago_servicioRechaza_devuelve400ConElMotivo() throws Exception {
        when(metodoPagoService.crearMetodoPago(eq(ID_CLIENTE), any(MetodoPagoPeticion.class)))
                .thenThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST, "Escribe la caducidad"));

        mockMvc.perform(post(URL_METODOS_PAGO).principal(() -> ID_CLIENTE)
                        .contentType(MediaType.APPLICATION_JSON).content(VISA_VALIDA))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("Escribe la caducidad"));
    }

    @Test
    @DisplayName("HU-11: un dato con el formato mal (caducidad 13/30) responde 400 con su mensaje y no se guarda")
    void crearMetodoPago_formatoNoValido_devuelve400() throws Exception {
        mockMvc.perform(post(URL_METODOS_PAGO).principal(() -> ID_CLIENTE)
                        .contentType(MediaType.APPLICATION_JSON).content(VISA_VALIDA.replace("12/28", "13/30")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value(MetodoPagoPeticion.MENSAJE_CADUCIDAD));

        verifyNoInteractions(metodoPagoService);
    }

    // ---- HU-13: modificar (PUT) y HU-14: eliminar (DELETE) ----

    private static final String URL_METODO = URL_METODOS_PAGO + "/m1";
    /** HU-13: cuerpo JSON al modificar una Visa sin cambiar el número (los datos ocultos van vacíos). */
    private static final String VISA_MODIFICADA = """
            {
              "codigoTipo": "VISA",
              "titular": "Laura García",
              "numeroTarjeta": "",
              "caducidad": "12/39",
              "cvc": ""
            }
            """;

    @Test
    @DisplayName("HU-13: una modificación válida responde 200 con el método y sus datos ya ocultos")
    void modificarMetodoPago_datosValidos_devuelve200() throws Exception {
        when(metodoPagoService.modificarMetodoPago(eq(ID_CLIENTE), eq("m1"), any(MetodoPagoPeticion.class)))
                .thenReturn(new MetodoPagoRespuesta("m1", "VISA", "Visa", "TARJETA", "/imagenes/metodos-pago/visa.svg",
                        "Laura García", "•••• 4242", "12/39"));

        mockMvc.perform(put(URL_METODO).principal(() -> ID_CLIENTE)
                        .contentType(MediaType.APPLICATION_JSON).content(VISA_MODIFICADA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.titular").value("Laura García"))
                .andExpect(jsonPath("$.detalle").value("•••• 4242"))
                .andExpect(jsonPath("$.numeroTarjeta").doesNotExist());

        verify(metodoPagoService).modificarMetodoPago(eq(ID_CLIENTE), eq("m1"), any(MetodoPagoPeticion.class));
    }

    @Test
    @DisplayName("HU-13: al modificar se comprueba el formato como al añadir: 400 y no llega al servicio")
    void modificarMetodoPago_formatoNoValido_devuelve400() throws Exception {
        mockMvc.perform(put(URL_METODO).principal(() -> ID_CLIENTE)
                        .contentType(MediaType.APPLICATION_JSON).content(VISA_MODIFICADA.replace("12/39", "13/30")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value(MetodoPagoPeticion.MENSAJE_CADUCIDAD));

        verifyNoInteractions(metodoPagoService);
    }

    @Test
    @DisplayName("HU-13: un método que no es del cliente responde 404 con su mensaje")
    void modificarMetodoPago_deOtroCliente_devuelve404() throws Exception {
        when(metodoPagoService.modificarMetodoPago(eq(ID_CLIENTE), eq("m1"), any(MetodoPagoPeticion.class)))
                .thenThrow(new RecursoNoEncontradoException("El método de pago no existe"));

        mockMvc.perform(put(URL_METODO).principal(() -> ID_CLIENTE)
                        .contentType(MediaType.APPLICATION_JSON).content(VISA_MODIFICADA))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensaje").value("El método de pago no existe"));
    }

    @Test
    @DisplayName("HU-14: eliminar un método del cliente responde 204 (sin contenido)")
    void eliminarMetodoPago_delCliente_devuelve204() throws Exception {
        mockMvc.perform(delete(URL_METODO).principal(() -> ID_CLIENTE))
                .andExpect(status().isNoContent());

        verify(metodoPagoService).eliminarMetodoPago(ID_CLIENTE, "m1");
    }

    @Test
    @DisplayName("HU-14: eliminar un método que no es del cliente responde 404")
    void eliminarMetodoPago_deOtroCliente_devuelve404() throws Exception {
        doThrow(new RecursoNoEncontradoException("El método de pago no existe"))
                .when(metodoPagoService).eliminarMetodoPago(ID_CLIENTE, "m1");

        mockMvc.perform(delete(URL_METODO).principal(() -> ID_CLIENTE))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensaje").value("El método de pago no existe"));
    }
}
