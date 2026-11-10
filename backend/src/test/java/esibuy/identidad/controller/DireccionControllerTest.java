package esibuy.identidad.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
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
import esibuy.identidad.dto.DireccionPeticion;
import esibuy.identidad.dto.DireccionRespuesta;
import esibuy.identidad.service.DireccionService;

/**
 * HU-04, HU-05, HU-08 y HU-09: pruebas del controlador GET, POST, PUT y DELETE /api/direcciones.
 *
 * MockMvc simula peticiones HTTP sin arrancar un servidor de verdad, y el servicio es falso (@MockitoBean).
 * Aquí solo se comprueba qué responde el controlador (código HTTP y JSON). Quién puede llamarlo
 * (solo CLIENTE) se prueba con la seguridad real en DireccionSeguridadTest.
 */
@WebMvcTest(controllers = DireccionController.class)
// Spring Security se prueba aparte: aquí solo interesa el controlador, así que se desactivan los filtros de seguridad
@AutoConfigureMockMvc(addFilters = false)
class DireccionControllerTest {

    private static final String URL_DIRECCIONES = "/api/direcciones";
    private static final String ID_CLIENTE = "6650f1a2b3c4d5e6f7a8b9c0";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DireccionService direccionService;

    @Test
    @DisplayName("Devuelve 200 con las direcciones del cliente de la sesión")
    void listarMisDirecciones_devuelveLasDireccionesDelCliente() throws Exception {
        // Preparación: el servicio falso devuelve dos direcciones para este cliente
        when(direccionService.listarDireccionesDelCliente(ID_CLIENTE)).thenReturn(List.of(
                new DireccionRespuesta("d1", "Calle Toledo", "12", "3º B", "13001", "Ciudad Real", "Ciudad Real"),
                new DireccionRespuesta("d2", "Calle Mayor", "25", null, "13500", "Puertollano", "Ciudad Real")));

        // Acción: petición GET como si la hiciera el cliente con ese id (principal = usuario de la sesión).
        // Comprobación: 200 y un JSON con las dos direcciones; "$[0]" es la primera dirección de la lista.
        mockMvc.perform(get(URL_DIRECCIONES).principal(() -> ID_CLIENTE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value("d1"))
                .andExpect(jsonPath("$[0].calle").value("Calle Toledo"))
                .andExpect(jsonPath("$[0].pisoPuerta").value("3º B"))
                .andExpect(jsonPath("$[0].codigoPostal").value("13001"))
                .andExpect(jsonPath("$[1].ciudad").value("Puertollano"))
                // El id del usuario nunca sale de la API
                .andExpect(jsonPath("$[0].usuarioId").doesNotExist());

        // Y el controlador ha pedido las direcciones del cliente de la sesión
        verify(direccionService).listarDireccionesDelCliente(ID_CLIENTE);
    }

    @Test
    @DisplayName("Un cliente sin direcciones recibe 200 con una lista vacía")
    void listarMisDirecciones_sinDirecciones_devuelveListaVacia() throws Exception {
        // Preparación
        when(direccionService.listarDireccionesDelCliente(ID_CLIENTE)).thenReturn(List.of());

        // Acción y comprobación: no es un error, es una lista vacía ("[]")
        mockMvc.perform(get(URL_DIRECCIONES).principal(() -> ID_CLIENTE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    // ---- HU-05: añadir dirección (POST) ----

    /**
     * Cuerpo JSON de una dirección para las pruebas del POST.
     *
     * @param calle        calle que se envía
     * @param codigoPostal código postal que se envía
     * @return el JSON con el resto de campos válidos
     */
    private static String cuerpoDireccion(String calle, String codigoPostal) {
        return """
                {
                  "calle": "%s",
                  "numero": "12",
                  "pisoPuerta": "3º B",
                  "codigoPostal": "%s",
                  "ciudad": "Ciudad Real",
                  "provincia": "Ciudad Real"
                }
                """.formatted(calle, codigoPostal);
    }

    @Test
    @DisplayName("HU-05: una dirección válida se guarda para el cliente de la sesión y responde 201")
    void crearDireccion_datosValidos_devuelve201() throws Exception {
        // Preparación: el servicio falso devuelve la dirección ya guardada (con id)
        when(direccionService.crearDireccion(eq(ID_CLIENTE), any(DireccionPeticion.class))).thenReturn(
                new DireccionRespuesta("d9", "Calle Toledo", "12", "3º B", "13001", "Ciudad Real", "Ciudad Real"));

        // Acción y comprobación: 201 Created con la dirección guardada
        mockMvc.perform(post(URL_DIRECCIONES).principal(() -> ID_CLIENTE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoDireccion("Calle Toledo", "13001")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("d9"))
                .andExpect(jsonPath("$.calle").value("Calle Toledo"));

        // Se ha guardado a nombre del cliente de la sesión
        verify(direccionService).crearDireccion(eq(ID_CLIENTE), any(DireccionPeticion.class));
    }

    @Test
    @DisplayName("HU-05: un código postal que no es español de 5 cifras responde 400 y no se guarda")
    void crearDireccion_codigoPostalNoValido_devuelve400() throws Exception {
        mockMvc.perform(post(URL_DIRECCIONES).principal(() -> ID_CLIENTE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoDireccion("Calle Toledo", "99999")))
                .andExpect(status().isBadRequest())
                // ManejadorGlobalExcepciones devuelve el mensaje de la regla que ha fallado
                .andExpect(jsonPath("$.mensaje").value(DireccionPeticion.MENSAJE_CODIGO_POSTAL));

        // La petición no llega al servicio
        verifyNoInteractions(direccionService);
    }

    @Test
    @DisplayName("HU-05: sin calle responde 400 con un mensaje claro y no se guarda")
    void crearDireccion_sinCalle_devuelve400() throws Exception {
        mockMvc.perform(post(URL_DIRECCIONES).principal(() -> ID_CLIENTE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoDireccion("", "13001")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("La calle es obligatoria"));

        verifyNoInteractions(direccionService);
    }

    @Test
    @DisplayName("HU-05: un código postal de otra provincia (02001 es de Albacete) responde 400 y no se guarda")
    void crearDireccion_codigoPostalDeOtraProvincia_devuelve400() throws Exception {
        // cuerpoDireccion pone la provincia "Ciudad Real"
        mockMvc.perform(post(URL_DIRECCIONES).principal(() -> ID_CLIENTE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoDireccion("Calle Toledo", "02001")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("El código postal no corresponde a la provincia elegida"));

        verifyNoInteractions(direccionService);
    }

    // ---- HU-08 y HU-09: modificar (PUT) y eliminar (DELETE) ----

    private static final String URL_DIRECCION = URL_DIRECCIONES + "/d1";
    private static final String MENSAJE_EN_PEDIDO = "No puedes modificar esta dirección: la usa un pedido pagado "
            + "que todavía no ha finalizado. Podrás hacerlo cuando lo recibas.";

    @Test
    @DisplayName("HU-04/08: la lista dice qué direcciones están en un pedido pagado sin finalizar")
    void listarMisDirecciones_incluyeSiEstaEnUnPedidoSinFinalizar() throws Exception {
        when(direccionService.listarDireccionesDelCliente(ID_CLIENTE)).thenReturn(List.of(
                new DireccionRespuesta("d1", "Calle Toledo", "12", null, "13001", "Ciudad Real", "Ciudad Real", true),
                new DireccionRespuesta("d2", "Calle Mayor", "25", null, "13500", "Puertollano", "Ciudad Real")));

        mockMvc.perform(get(URL_DIRECCIONES).principal(() -> ID_CLIENTE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].enPedidoSinFinalizar").value(true))
                .andExpect(jsonPath("$[1].enPedidoSinFinalizar").value(false));
    }

    @Test
    @DisplayName("HU-08: una modificación válida se guarda para el cliente de la sesión y responde 200")
    void modificarDireccion_datosValidos_devuelve200() throws Exception {
        // Preparación: el servicio falso devuelve la dirección ya modificada
        when(direccionService.modificarDireccion(eq(ID_CLIENTE), eq("d1"), any(DireccionPeticion.class)))
                .thenReturn(new DireccionRespuesta("d1", "Calle Mayor", "12", "3º B", "13001", "Ciudad Real",
                        "Ciudad Real"));

        // Acción y comprobación
        mockMvc.perform(put(URL_DIRECCION).principal(() -> ID_CLIENTE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoDireccion("Calle Mayor", "13001")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("d1"))
                .andExpect(jsonPath("$.calle").value("Calle Mayor"));

        // Se modifica la dirección de la URL, buscándola entre las del cliente de la sesión
        verify(direccionService).modificarDireccion(eq(ID_CLIENTE), eq("d1"), any(DireccionPeticion.class));
    }

    @Test
    @DisplayName("HU-08: al modificar se comprueban las mismas reglas que al añadir: 400 y no se guarda")
    void modificarDireccion_codigoPostalNoValido_devuelve400() throws Exception {
        mockMvc.perform(put(URL_DIRECCION).principal(() -> ID_CLIENTE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoDireccion("Calle Toledo", "99999")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value(DireccionPeticion.MENSAJE_CODIGO_POSTAL));

        verifyNoInteractions(direccionService);
    }

    @Test
    @DisplayName("HU-08: una dirección que no es del cliente responde 404 con su mensaje")
    void modificarDireccion_deOtroCliente_devuelve404() throws Exception {
        when(direccionService.modificarDireccion(eq(ID_CLIENTE), eq("d1"), any(DireccionPeticion.class)))
                .thenThrow(new RecursoNoEncontradoException("La dirección no existe"));

        mockMvc.perform(put(URL_DIRECCION).principal(() -> ID_CLIENTE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoDireccion("Calle Toledo", "13001")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensaje").value("La dirección no existe"));
    }

    @Test
    @DisplayName("HU-08: una dirección de un pedido pagado sin finalizar responde 409 con el motivo")
    void modificarDireccion_enPedidoSinFinalizar_devuelve409() throws Exception {
        when(direccionService.modificarDireccion(eq(ID_CLIENTE), eq("d1"), any(DireccionPeticion.class)))
                .thenThrow(new ResponseStatusException(HttpStatus.CONFLICT, MENSAJE_EN_PEDIDO));

        mockMvc.perform(put(URL_DIRECCION).principal(() -> ID_CLIENTE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoDireccion("Calle Toledo", "13001")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje").value(MENSAJE_EN_PEDIDO));
    }

    @Test
    @DisplayName("HU-09: eliminar una dirección del cliente responde 204 (sin contenido)")
    void eliminarDireccion_delCliente_devuelve204() throws Exception {
        doNothing().when(direccionService).eliminarDireccion(ID_CLIENTE, "d1");

        mockMvc.perform(delete(URL_DIRECCION).principal(() -> ID_CLIENTE))
                .andExpect(status().isNoContent());

        verify(direccionService).eliminarDireccion(ID_CLIENTE, "d1");
    }

    @Test
    @DisplayName("HU-09: una dirección de un pedido pagado sin finalizar no se elimina: 409 con el motivo")
    void eliminarDireccion_enPedidoSinFinalizar_devuelve409() throws Exception {
        String mensaje = "No puedes eliminar esta dirección: la usa un pedido pagado que todavía no ha finalizado. "
                + "Podrás hacerlo cuando lo recibas.";
        doThrow(new ResponseStatusException(HttpStatus.CONFLICT, mensaje))
                .when(direccionService).eliminarDireccion(ID_CLIENTE, "d1");

        mockMvc.perform(delete(URL_DIRECCION).principal(() -> ID_CLIENTE))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje").value(mensaje));
    }
}
