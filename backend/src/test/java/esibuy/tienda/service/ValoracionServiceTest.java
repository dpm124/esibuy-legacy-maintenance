package esibuy.tienda.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.bson.types.ObjectId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import esibuy.exception.RecursoNoEncontradoException;
import esibuy.exception.ValoracionDuplicadaException;
import esibuy.tienda.dto.ResumenValoracionDto;
import esibuy.tienda.dto.ValoracionProductoDto;
import esibuy.tienda.dto.ValoracionRespuestaDto;
import esibuy.tienda.model.EstadoPedido;
import esibuy.tienda.model.Valoracion;
import esibuy.tienda.repository.PedidoRepository;
import esibuy.tienda.repository.ProductoRepository;
import esibuy.tienda.repository.ValoracionRepository;
import esibuy.tienda.repository.ValoracionResumenRepository;

@ExtendWith(MockitoExtension.class)
class ValoracionServiceTest {

    private static final ObjectId ID_CLIENTE = new ObjectId();
    private static final ObjectId ID_PRODUCTO = new ObjectId();
    private static final String ID_CLIENTE_TEXTO = ID_CLIENTE.toHexString();
    private static final String ID_PRODUCTO_TEXTO = ID_PRODUCTO.toHexString();

    @Mock
    private ValoracionRepository valoracionRepository;

    @Mock
    private ValoracionResumenRepository valoracionResumenRepository;

    @Mock
    private ProductoRepository productoRepository;

    @Mock
    private PedidoRepository pedidoRepository;

    @InjectMocks
    private ValoracionService valoracionService;

    private void productoExiste() {
        when(productoRepository.existsById(ID_PRODUCTO)).thenReturn(true);
    }

    private void clienteHaRecibidoElProducto(boolean recibido) {
        when(pedidoRepository.existePedidoDelClienteConProducto(ID_CLIENTE, EstadoPedido.FINALIZADO, ID_PRODUCTO))
                .thenReturn(recibido);
    }

    @Test
    @DisplayName("Un cliente que recibió el producto lo valora y se guarda su puntuación")
    void valorarProducto_pedidoFinalizado_guardaLaValoracion() {
        productoExiste();
        clienteHaRecibidoElProducto(true);
        when(valoracionRepository.existsByClienteIdAndProductoId(ID_CLIENTE, ID_PRODUCTO)).thenReturn(false);
        when(valoracionRepository.save(any(Valoracion.class))).thenAnswer(invocacion -> invocacion.getArgument(0));

        ValoracionRespuestaDto respuesta = valoracionService.valorarProducto(ID_CLIENTE_TEXTO, ID_PRODUCTO_TEXTO, 4);

        ArgumentCaptor<Valoracion> captor = ArgumentCaptor.forClass(Valoracion.class);
        verify(valoracionRepository).save(captor.capture());
        assertThat(captor.getValue().getClienteId()).isEqualTo(ID_CLIENTE);
        assertThat(captor.getValue().getProductoId()).isEqualTo(ID_PRODUCTO);
        assertThat(captor.getValue().getPuntuacion()).isEqualTo(4);
        assertThat(captor.getValue().getFecha()).isNotNull();
        assertThat(respuesta.productoId()).isEqualTo(ID_PRODUCTO_TEXTO);
        assertThat(respuesta.puntuacion()).isEqualTo(4);
    }

    @Test
    @DisplayName("Valorar un producto que no existe devuelve no encontrado sin consultar pedidos")
    void valorarProducto_productoInexistente_lanzaNoEncontrado() {
        when(productoRepository.existsById(ID_PRODUCTO)).thenReturn(false);

        assertThatThrownBy(() -> valoracionService.valorarProducto(ID_CLIENTE_TEXTO, ID_PRODUCTO_TEXTO, 5))
                .isInstanceOf(RecursoNoEncontradoException.class);
        verifyNoInteractions(pedidoRepository, valoracionRepository);
    }

    @Test
    @DisplayName("Sin un pedido finalizado con ese producto, el cliente no puede valorar (403)")
    void valorarProducto_sinPedidoFinalizado_devuelve403() {
        productoExiste();
        clienteHaRecibidoElProducto(false);

        assertThatThrownBy(() -> valoracionService.valorarProducto(ID_CLIENTE_TEXTO, ID_PRODUCTO_TEXTO, 5))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        excepcion -> assertThat(excepcion.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN));
        verify(valoracionRepository, never()).save(any());
    }

    @Test
    @DisplayName("Un cliente que ya valoró el producto no puede valorarlo otra vez (409)")
    void valorarProducto_yaValorado_lanzaDuplicada() {
        productoExiste();
        clienteHaRecibidoElProducto(true);
        when(valoracionRepository.existsByClienteIdAndProductoId(ID_CLIENTE, ID_PRODUCTO)).thenReturn(true);

        assertThatThrownBy(() -> valoracionService.valorarProducto(ID_CLIENTE_TEXTO, ID_PRODUCTO_TEXTO, 3))
                .isInstanceOf(ValoracionDuplicadaException.class);
        verify(valoracionRepository, never()).save(any());
    }

    @Test
    @DisplayName("Si el índice único rechaza una valoración simultánea, se responde como duplicada")
    void valorarProducto_indiceUnicoRechazaElGuardado_lanzaDuplicada() {
        productoExiste();
        clienteHaRecibidoElProducto(true);
        when(valoracionRepository.existsByClienteIdAndProductoId(ID_CLIENTE, ID_PRODUCTO)).thenReturn(false);
        when(valoracionRepository.save(any(Valoracion.class))).thenThrow(new DuplicateKeyException("indice_unico"));

        assertThatThrownBy(() -> valoracionService.valorarProducto(ID_CLIENTE_TEXTO, ID_PRODUCTO_TEXTO, 3))
                .isInstanceOf(ValoracionDuplicadaException.class);
    }

    @Test
    @DisplayName("Un identificador no válido se rechaza con 400 antes de consultar MongoDB")
    void valorarProducto_idNoValido_devuelve400() {
        assertThatThrownBy(() -> valoracionService.valorarProducto(ID_CLIENTE_TEXTO, "no-es-un-id", 3))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        excepcion -> assertThat(excepcion.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        verifyNoInteractions(productoRepository, pedidoRepository, valoracionRepository);
    }

    @Test
    @DisplayName("Un cliente que recibió el producto y no lo ha valorado puede valorar")
    void consultarValoracion_clienteConPedidoFinalizado_puedeValorar() {
        productoExiste();
        when(valoracionResumenRepository.resumenDeProducto(ID_PRODUCTO))
                .thenReturn(new ResumenValoracionDto(4.5, 12));
        when(valoracionRepository.findByClienteIdAndProductoId(ID_CLIENTE, ID_PRODUCTO))
                .thenReturn(Optional.empty());
        clienteHaRecibidoElProducto(true);

        ValoracionProductoDto resultado = valoracionService.consultarValoracion(ID_CLIENTE_TEXTO, ID_PRODUCTO_TEXTO);

        assertThat(resultado.media()).isEqualTo(4.5);
        assertThat(resultado.numeroValoraciones()).isEqualTo(12);
        assertThat(resultado.puedeValorar()).isTrue();
        assertThat(resultado.miPuntuacion()).isNull();
        assertThat(resultado.motivo()).isNull();
    }

    @Test
    @DisplayName("Un cliente que ya valoró ve su puntuación y no puede valorar de nuevo")
    void consultarValoracion_yaValorado_devuelveSuPuntuacion() {
        productoExiste();
        when(valoracionResumenRepository.resumenDeProducto(ID_PRODUCTO))
                .thenReturn(new ResumenValoracionDto(4.0, 3));
        when(valoracionRepository.findByClienteIdAndProductoId(ID_CLIENTE, ID_PRODUCTO))
                .thenReturn(Optional.of(new Valoracion(ID_PRODUCTO, ID_CLIENTE, 5)));

        ValoracionProductoDto resultado = valoracionService.consultarValoracion(ID_CLIENTE_TEXTO, ID_PRODUCTO_TEXTO);

        assertThat(resultado.puedeValorar()).isFalse();
        assertThat(resultado.miPuntuacion()).isEqualTo(5);
        assertThat(resultado.motivo()).isEqualTo(ValoracionService.MENSAJE_YA_VALORADO);
        verifyNoInteractions(pedidoRepository);
    }

    @Test
    @DisplayName("Un cliente que no ha recibido el producto no puede valorar y se le explica el motivo")
    void consultarValoracion_sinCompra_noPuedeValorar() {
        productoExiste();
        when(valoracionResumenRepository.resumenDeProducto(ID_PRODUCTO))
                .thenReturn(new ResumenValoracionDto(null, 0));
        when(valoracionRepository.findByClienteIdAndProductoId(ID_CLIENTE, ID_PRODUCTO))
                .thenReturn(Optional.empty());
        clienteHaRecibidoElProducto(false);

        ValoracionProductoDto resultado = valoracionService.consultarValoracion(ID_CLIENTE_TEXTO, ID_PRODUCTO_TEXTO);

        assertThat(resultado.media()).isNull();
        assertThat(resultado.numeroValoraciones()).isZero();
        assertThat(resultado.puedeValorar()).isFalse();
        assertThat(resultado.motivo()).isEqualTo(ValoracionService.MENSAJE_NO_COMPRADO);
    }

    @Test
    @DisplayName("Consultar las valoraciones de un producto inexistente devuelve no encontrado")
    void consultarValoracion_productoInexistente_lanzaNoEncontrado() {
        when(productoRepository.existsById(ID_PRODUCTO)).thenReturn(false);

        assertThatThrownBy(() -> valoracionService.consultarValoracion(ID_CLIENTE_TEXTO, ID_PRODUCTO_TEXTO))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }
}
