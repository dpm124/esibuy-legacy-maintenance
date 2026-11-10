package esibuy.identidad.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Optional;

import org.bson.Document;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import esibuy.exception.RecursoNoEncontradoException;
import esibuy.identidad.dto.DireccionPeticion;
import esibuy.identidad.dto.DireccionRespuesta;
import esibuy.identidad.model.Direccion;
import esibuy.identidad.repository.DireccionEnPedidoRepository;
import esibuy.identidad.repository.DireccionRepository;

/**
 * HU-04, HU-05, HU-08 y HU-09: pruebas unitarias del servicio de direcciones (listar, añadir, modificar y eliminar).
 *
 * No usan MongoDB: el repositorio es un "mock" (un objeto falso de Mockito) al que se le dice
 * qué debe devolver. Así se prueba solo la lógica del servicio, rápido y sin base de datos.
 * Cada prueba sigue tres pasos: preparación, acción y comprobación.
 */
@ExtendWith(MockitoExtension.class)
class DireccionServiceTest {

    private static final String ID_CLIENTE = "6650f1a2b3c4d5e6f7a8b9c0";

    // @Mock: repositorio falso. @InjectMocks: crea el servicio real pasándole ese repositorio falso.
    @Mock
    private DireccionRepository direccionRepository;

    // HU-08 y HU-09: las direcciones de los pedidos pagados sin finalizar (sin stub devuelve una lista vacía)
    @Mock
    private DireccionEnPedidoRepository direccionEnPedidoRepository;

    @InjectMocks
    private DireccionService direccionService;

    @Test
    @DisplayName("Devuelve las direcciones del cliente en el orden del repositorio y con todos sus datos")
    void listarDireccionesDelCliente_conDirecciones_lasDevuelveConvertidas() {
        // Preparación: el repositorio "tiene" dos direcciones de este cliente
        Direccion casa = new Direccion(ID_CLIENTE, "Calle Toledo", "12", "3º B", "13001", "Ciudad Real", "Ciudad Real");
        Direccion trabajo = new Direccion(ID_CLIENTE, "Paseo de la Universidad", "4", null, "13071",
                "Ciudad Real", "Ciudad Real");
        when(direccionRepository.findByUsuarioIdOrderByFechaCreacionDesc(ID_CLIENTE))
                .thenReturn(List.of(casa, trabajo));

        // Acción
        List<DireccionRespuesta> direcciones = direccionService.listarDireccionesDelCliente(ID_CLIENTE);

        // Comprobación: llegan las dos, en el mismo orden y convertidas al formato del frontend
        // (el id es null porque estas direcciones no se han guardado de verdad en MongoDB)
        assertThat(direcciones).containsExactly(
                new DireccionRespuesta(null, "Calle Toledo", "12", "3º B", "13001", "Ciudad Real", "Ciudad Real"),
                new DireccionRespuesta(null, "Paseo de la Universidad", "4", null, "13071", "Ciudad Real",
                        "Ciudad Real"));
    }

    @Test
    @DisplayName("Un cliente sin direcciones recibe una lista vacía")
    void listarDireccionesDelCliente_sinDirecciones_devuelveListaVacia() {
        // Preparación: el repositorio no tiene direcciones de este cliente
        when(direccionRepository.findByUsuarioIdOrderByFechaCreacionDesc(ID_CLIENTE)).thenReturn(List.of());

        // Acción y comprobación: lista vacía (no null), para que la página muestre "no tienes direcciones"
        assertThat(direccionService.listarDireccionesDelCliente(ID_CLIENTE)).isEmpty();
    }

    @Test
    @DisplayName("Solo se consultan las direcciones del cliente indicado")
    void listarDireccionesDelCliente_buscaPorElIdDelCliente() {
        // Preparación
        when(direccionRepository.findByUsuarioIdOrderByFechaCreacionDesc(ID_CLIENTE)).thenReturn(List.of());

        // Acción
        direccionService.listarDireccionesDelCliente(ID_CLIENTE);

        // Comprobación: el servicio busca con el id del cliente que se le pasa, y no con otro
        verify(direccionRepository).findByUsuarioIdOrderByFechaCreacionDesc(ID_CLIENTE);
    }

    // ---- HU-05: añadir dirección ----

    @Test
    @DisplayName("HU-05: guarda la dirección a nombre del cliente, sin espacios sobrantes y con fecha de creación")
    void crearDireccion_datosValidos_laGuardaParaElCliente() {
        // Preparación: el repositorio falso devuelve lo mismo que recibe al guardar
        when(direccionRepository.save(any(Direccion.class))).thenAnswer(invocacion -> invocacion.getArgument(0));
        DireccionPeticion peticion = new DireccionPeticion(" Calle Toledo ", " 12 ", " 3º B ", "13001",
                " Ciudad Real ", "Ciudad Real");

        // Acción
        DireccionRespuesta respuesta = direccionService.crearDireccion(ID_CLIENTE, peticion);

        // Comprobación: se guarda una dirección del cliente con los textos limpios
        ArgumentCaptor<Direccion> captor = ArgumentCaptor.forClass(Direccion.class);
        verify(direccionRepository).save(captor.capture());
        Direccion guardada = captor.getValue();
        assertThat(guardada.getUsuarioId()).isEqualTo(ID_CLIENTE);
        assertThat(guardada.getCalle()).isEqualTo("Calle Toledo");
        assertThat(guardada.getNumero()).isEqualTo("12");
        assertThat(guardada.getPisoPuerta()).isEqualTo("3º B");
        assertThat(guardada.getCiudad()).isEqualTo("Ciudad Real");
        assertThat(guardada.getFechaCreacion()).isNotNull();
        // Y se devuelve en el formato del frontend
        assertThat(respuesta.calle()).isEqualTo("Calle Toledo");
        assertThat(respuesta.codigoPostal()).isEqualTo("13001");
    }

    @Test
    @DisplayName("HU-05: un piso/puerta vacío o con solo espacios se guarda como sin piso (null)")
    void crearDireccion_pisoEnBlanco_seGuardaComoNull() {
        // Preparación
        when(direccionRepository.save(any(Direccion.class))).thenAnswer(invocacion -> invocacion.getArgument(0));
        DireccionPeticion peticion = new DireccionPeticion("Calle Mayor", "25", "   ", "13500", "Puertollano",
                "Ciudad Real");

        // Acción
        direccionService.crearDireccion(ID_CLIENTE, peticion);

        // Comprobación
        ArgumentCaptor<Direccion> captor = ArgumentCaptor.forClass(Direccion.class);
        verify(direccionRepository).save(captor.capture());
        assertThat(captor.getValue().getPisoPuerta()).isNull();
    }

    @Test
    @DisplayName("HU-05: se guarda ordenada: sin espacios repetidos, letra del número en mayúscula y provincia oficial")
    void crearDireccion_ordenaLosDatosAntesDeGuardar() {
        // Preparación: datos válidos pero escritos "a su manera"
        when(direccionRepository.save(any(Direccion.class))).thenAnswer(invocacion -> invocacion.getArgument(0));
        DireccionPeticion peticion = new DireccionPeticion("Calle   de  Toledo", "12b", "3º   B", "13001",
                "Ciudad  Real", "ciudad real");

        // Acción
        direccionService.crearDireccion(ID_CLIENTE, peticion);

        // Comprobación
        ArgumentCaptor<Direccion> captor = ArgumentCaptor.forClass(Direccion.class);
        verify(direccionRepository).save(captor.capture());
        Direccion guardada = captor.getValue();
        assertThat(guardada.getCalle()).isEqualTo("Calle de Toledo");
        assertThat(guardada.getNumero()).isEqualTo("12B");
        assertThat(guardada.getPisoPuerta()).isEqualTo("3º B");
        assertThat(guardada.getCiudad()).isEqualTo("Ciudad Real");
        assertThat(guardada.getProvincia()).isEqualTo("Ciudad Real");
    }

    @Test
    @DisplayName("HU-05: una dirección sin número se guarda siempre como «s/n»")
    void crearDireccion_sinNumero_seGuardaComoSn() {
        when(direccionRepository.save(any(Direccion.class))).thenAnswer(invocacion -> invocacion.getArgument(0));
        DireccionPeticion peticion = new DireccionPeticion("Calle Mayor", "S/N", null, "13500", "Puertollano",
                "Ciudad Real");

        direccionService.crearDireccion(ID_CLIENTE, peticion);

        ArgumentCaptor<Direccion> captor = ArgumentCaptor.forClass(Direccion.class);
        verify(direccionRepository).save(captor.capture());
        assertThat(captor.getValue().getNumero()).isEqualTo("s/n");
    }

    // ---- HU-08 y HU-09: modificar y eliminar dirección ----

    private static final String ID_DIRECCION = "d1";

    /**
     * Copia de una dirección como la que guarda un pedido al confirmarlo (DatosClienteRepository de la compra):
     * todos sus datos y su fecha de creación, pero sin su id ni el del cliente.
     *
     * @param direccion dirección guardada
     * @return la copia del pedido
     */
    private static Document copiaEnPedido(Direccion direccion) {
        return new Document("calle", direccion.getCalle())
                .append("numero", direccion.getNumero())
                .append("pisoPuerta", direccion.getPisoPuerta())
                .append("codigoPostal", direccion.getCodigoPostal())
                .append("ciudad", direccion.getCiudad())
                .append("provincia", direccion.getProvincia())
                .append("fechaCreacion", Date.from(direccion.getFechaCreacion()))
                .append("descripcion", direccion.getCalle() + ", " + direccion.getNumero());
    }

    /** @return una dirección guardada del cliente para las pruebas */
    private static Direccion casa() {
        return new Direccion(ID_CLIENTE, "Calle Toledo", "12", "3º B", "13001", "Ciudad Real", "Ciudad Real");
    }

    @Test
    @DisplayName("HU-08/09: la lista marca la dirección que usa un pedido pagado sin finalizar, y solo esa")
    void listarDireccionesDelCliente_marcaLasQueEstanEnUnPedidoSinFinalizar() {
        // Preparación: dos direcciones; la de casa está en un pedido pagado que todavía no ha llegado
        Direccion casa = casa();
        Direccion trabajo = new Direccion(ID_CLIENTE, "Paseo de la Universidad", "4", null, "13071",
                "Ciudad Real", "Ciudad Real");
        when(direccionRepository.findByUsuarioIdOrderByFechaCreacionDesc(ID_CLIENTE))
                .thenReturn(List.of(casa, trabajo));
        when(direccionEnPedidoRepository.direccionesDePedidosSinFinalizar(ID_CLIENTE))
                .thenReturn(List.of(copiaEnPedido(casa)));

        // Acción
        List<DireccionRespuesta> direcciones = direccionService.listarDireccionesDelCliente(ID_CLIENTE);

        // Comprobación
        assertThat(direcciones).extracting(DireccionRespuesta::enPedidoSinFinalizar).containsExactly(true, false);
    }

    @Test
    @DisplayName("HU-08: modifica la dirección del cliente con los datos ordenados y conserva su fecha de creación")
    void modificarDireccion_datosValidos_laGuardaOrdenada() {
        // Preparación
        Direccion casa = casa();
        Instant creada = casa.getFechaCreacion();
        when(direccionRepository.findByIdAndUsuarioId(ID_DIRECCION, ID_CLIENTE)).thenReturn(Optional.of(casa));
        when(direccionRepository.save(any(Direccion.class))).thenAnswer(invocacion -> invocacion.getArgument(0));
        DireccionPeticion peticion = new DireccionPeticion("Calle  Mayor ", "25b", "  ", "13500", "Puertollano",
                "ciudad real");

        // Acción
        DireccionRespuesta respuesta = direccionService.modificarDireccion(ID_CLIENTE, ID_DIRECCION, peticion);

        // Comprobación: se guarda la MISMA dirección (no una nueva), con los datos ordenados como al añadir
        verify(direccionRepository).save(casa);
        assertThat(casa.getCalle()).isEqualTo("Calle Mayor");
        assertThat(casa.getNumero()).isEqualTo("25B");
        assertThat(casa.getPisoPuerta()).isNull();
        assertThat(casa.getProvincia()).isEqualTo("Ciudad Real");
        assertThat(casa.getUsuarioId()).isEqualTo(ID_CLIENTE);
        assertThat(casa.getFechaCreacion()).isEqualTo(creada);
        assertThat(respuesta.calle()).isEqualTo("Calle Mayor");
        assertThat(respuesta.enPedidoSinFinalizar()).isFalse();
    }

    @Test
    @DisplayName("HU-08: una dirección que no existe o es de otro cliente responde 404 y no se guarda nada")
    void modificarDireccion_deOtroCliente_lanza404() {
        // Preparación: el repositorio no la encuentra entre las del cliente
        when(direccionRepository.findByIdAndUsuarioId(ID_DIRECCION, ID_CLIENTE)).thenReturn(Optional.empty());
        DireccionPeticion peticion = new DireccionPeticion("Calle Mayor", "25", null, "13500", "Puertollano",
                "Ciudad Real");

        // Acción y comprobación
        assertThatThrownBy(() -> direccionService.modificarDireccion(ID_CLIENTE, ID_DIRECCION, peticion))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessage(DireccionService.MENSAJE_NO_ENCONTRADA);
        verify(direccionRepository, never()).save(any(Direccion.class));
    }

    @Test
    @DisplayName("HU-08: una dirección de un pedido pagado sin finalizar no se puede modificar (409)")
    void modificarDireccion_enPedidoSinFinalizar_lanza409() {
        // Preparación: la dirección está en un pedido PAGADO o TRAMITADO del cliente
        Direccion casa = casa();
        when(direccionRepository.findByIdAndUsuarioId(ID_DIRECCION, ID_CLIENTE)).thenReturn(Optional.of(casa));
        when(direccionEnPedidoRepository.direccionesDePedidosSinFinalizar(ID_CLIENTE))
                .thenReturn(List.of(copiaEnPedido(casa)));
        DireccionPeticion peticion = new DireccionPeticion("Calle Mayor", "25", null, "13500", "Puertollano",
                "Ciudad Real");

        // Acción y comprobación: 409 con el motivo, y la dirección no cambia
        assertThatThrownBy(() -> direccionService.modificarDireccion(ID_CLIENTE, ID_DIRECCION, peticion))
                .isInstanceOfSatisfying(ResponseStatusException.class, excepcion -> {
                    assertThat(excepcion.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(excepcion.getReason()).isEqualTo(DireccionService.MENSAJE_EN_PEDIDO_MODIFICAR);
                });
        verify(direccionRepository, never()).save(any(Direccion.class));
        assertThat(casa.getCalle()).isEqualTo("Calle Toledo");
    }

    @Test
    @DisplayName("HU-08: otra dirección con los mismos datos pero distinta fecha de creación sí se puede modificar")
    void modificarDireccion_mismosDatosOtraFecha_sePuedeModificar() {
        // Preparación: el pedido tiene una copia con los mismos datos, pero es de otra dirección (otra fecha)
        Direccion casa = casa();
        Document copiaDeOtra = copiaEnPedido(casa)
                .append("fechaCreacion", Date.from(casa.getFechaCreacion().minusSeconds(60)));
        when(direccionRepository.findByIdAndUsuarioId(ID_DIRECCION, ID_CLIENTE)).thenReturn(Optional.of(casa));
        when(direccionEnPedidoRepository.direccionesDePedidosSinFinalizar(ID_CLIENTE))
                .thenReturn(List.of(copiaDeOtra));
        when(direccionRepository.save(any(Direccion.class))).thenAnswer(invocacion -> invocacion.getArgument(0));
        DireccionPeticion peticion = new DireccionPeticion("Calle Toledo", "14", "3º B", "13001", "Ciudad Real",
                "Ciudad Real");

        // Acción
        direccionService.modificarDireccion(ID_CLIENTE, ID_DIRECCION, peticion);

        // Comprobación
        verify(direccionRepository).save(casa);
        assertThat(casa.getNumero()).isEqualTo("14");
    }

    @Test
    @DisplayName("HU-09: elimina la dirección del cliente")
    void eliminarDireccion_delCliente_laBorra() {
        // Preparación
        Direccion casa = casa();
        when(direccionRepository.findByIdAndUsuarioId(ID_DIRECCION, ID_CLIENTE)).thenReturn(Optional.of(casa));

        // Acción
        direccionService.eliminarDireccion(ID_CLIENTE, ID_DIRECCION);

        // Comprobación
        verify(direccionRepository).delete(casa);
    }

    @Test
    @DisplayName("HU-09: una dirección que no existe o es de otro cliente responde 404 y no se borra nada")
    void eliminarDireccion_deOtroCliente_lanza404() {
        // Preparación
        when(direccionRepository.findByIdAndUsuarioId(ID_DIRECCION, ID_CLIENTE)).thenReturn(Optional.empty());

        // Acción y comprobación
        assertThatThrownBy(() -> direccionService.eliminarDireccion(ID_CLIENTE, ID_DIRECCION))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessage(DireccionService.MENSAJE_NO_ENCONTRADA);
        verify(direccionRepository, never()).delete(any(Direccion.class));
    }

    @Test
    @DisplayName("HU-09: una dirección de un pedido pagado sin finalizar no se puede eliminar (409)")
    void eliminarDireccion_enPedidoSinFinalizar_lanza409() {
        // Preparación
        Direccion casa = casa();
        when(direccionRepository.findByIdAndUsuarioId(ID_DIRECCION, ID_CLIENTE)).thenReturn(Optional.of(casa));
        when(direccionEnPedidoRepository.direccionesDePedidosSinFinalizar(ID_CLIENTE))
                .thenReturn(List.of(copiaEnPedido(casa)));

        // Acción y comprobación
        assertThatThrownBy(() -> direccionService.eliminarDireccion(ID_CLIENTE, ID_DIRECCION))
                .isInstanceOfSatisfying(ResponseStatusException.class, excepcion -> {
                    assertThat(excepcion.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(excepcion.getReason()).isEqualTo(DireccionService.MENSAJE_EN_PEDIDO_ELIMINAR);
                });
        verify(direccionRepository, never()).delete(any(Direccion.class));
    }
}
