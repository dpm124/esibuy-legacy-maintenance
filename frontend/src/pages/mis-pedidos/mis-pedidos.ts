import { CurrencyPipe, DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, ElementRef, OnInit, computed, inject, signal, viewChild } from '@angular/core';
import { RouterLink } from '@angular/router';

import { EnlaceVolverComponent } from '../../components/enlace-volver/enlace-volver.component';
import { URL_BACKEND } from '../../services/comunes/api.config';
import { PedidoRespuesta, PedidoService } from '../../services/tienda/pedido.service';
import { contarArticulos, referenciaDePedido } from '../../utils/pedido.utils';
import { ValoracionProductoComponent } from '../valoracion-producto/valoracion-producto.component';

type Pestana = 'curso' | 'historial';

const ESTADO_SIN_PERMISOS = 403;
const ESTADO_CONFLICTO = 409;
const EN_PROCESO = 'EN_PROCESO';
const PAGADO = 'PAGADO';
const TRAMITADO = 'TRAMITADO';
const FINALIZADO = 'FINALIZADO';
const CANCELADO = 'CANCELADO';

const ETIQUETAS_ESTADO: Record<string, string> = {
  [PAGADO]: 'Pagado',
  [TRAMITADO]: 'Tramitado',
  [FINALIZADO]: 'Finalizado',
  [CANCELADO]: 'Cancelado',
};

@Component({
  selector: 'app-mis-pedidos',
  standalone: true,
  imports: [CurrencyPipe, DatePipe, RouterLink, EnlaceVolverComponent, ValoracionProductoComponent],
  templateUrl: './mis-pedidos.html',
  styleUrl: './mis-pedidos.scss',
})
export class MisPedidos implements OnInit {

  private readonly pedidoService = inject(PedidoService);
  private readonly dialogo = viewChild<ElementRef<HTMLDialogElement>>('dialogoCancelar');
  private readonly dialogoValoracion = viewChild<ElementRef<HTMLDialogElement>>('dialogoValoracion');

  pedidos = signal<PedidoRespuesta[]>([]);
  pestanaActiva = signal<Pestana>('curso');
  cargando = signal(true);
  cancelando = signal(false);
  recepcionEnCursoId = signal<string | null>(null);
  sinPermisos = signal(false);
  mensajeError = signal<string | null>(null);
  mensajeAviso = signal<string | null>(null);
  mensajeExito = signal<string | null>(null);
  pedidoPorCancelar = signal<PedidoRespuesta | null>(null);
  productoPorValorar = signal<{ productoId: string; nombre: string; imagen: string | null } | null>(null);

  enCurso = computed(() =>
    this.pedidos().filter((pedido) => pedido.estado === PAGADO || pedido.estado === TRAMITADO)
  );

  // Los pedidos del historial se ordenan por la fecha en que se cerraron, el más reciente primero
  historial = computed(() =>
    this.pedidos()
      .filter((pedido) => this.estaEnHistorial(pedido))
      .sort((a, b) => this.instanteDeCierre(b) - this.instanteDeCierre(a))
  );

  pedidosVisibles = computed(() => (this.pestanaActiva() === 'curso' ? this.enCurso() : this.historial()));

  ngOnInit(): void {
    this.cargarPedidos();
  }

  cargarPedidos(): void {
    this.cargando.set(true);
    this.sinPermisos.set(false);
    this.mensajeError.set(null);

    this.pedidoService.listarPedidos().subscribe({
      next: (pedidos) => {
        this.pedidos.set(pedidos.filter((pedido) => pedido.estado !== EN_PROCESO));
        this.cargando.set(false);
      },
      error: (error: HttpErrorResponse) => {
        this.sinPermisos.set(error.status === ESTADO_SIN_PERMISOS);
        this.mensajeError.set('No se pudieron cargar tus pedidos.');
        this.cargando.set(false);
      },
    });
  }

  seleccionarPestana(pestana: Pestana): void {
    this.pestanaActiva.set(pestana);
  }

  pedirConfirmacion(pedido: PedidoRespuesta): void {
    this.pedidoPorCancelar.set(pedido);
    this.dialogo()?.nativeElement.showModal();
  }

  cerrarDialogo(): void {
    this.dialogo()?.nativeElement.close();
  }

  confirmarCancelacion(): void {
    const pedido = this.pedidoPorCancelar();

    if (!pedido) {
      return;
    }

    this.cancelando.set(true);
    this.mensajeAviso.set(null);
    this.mensajeExito.set(null);

    this.pedidoService.cancelarPedido(pedido.id).subscribe({
      next: (cancelado) => {
        this.sustituirPedido(cancelado);
        this.mensajeExito.set(
          `El pedido ${this.referencia(pedido)} se ha cancelado correctamente. Lo encontrarás en el Historial.`
        );
        this.terminarCancelacion();
      },
      error: (error: HttpErrorResponse) => {
        this.mensajeAviso.set(
          error.status === ESTADO_CONFLICTO
            ? 'El pedido ya ha sido tramitado por el vendedor y no se puede cancelar.'
            : 'No se pudo cancelar el pedido.'
        );
        this.terminarCancelacion();
        this.cargarPedidos();
      },
    });
  }

  confirmarRecepcion(pedido: PedidoRespuesta): void {
    this.recepcionEnCursoId.set(pedido.id);
    this.mensajeAviso.set(null);
    this.mensajeExito.set(null);

    this.pedidoService.confirmarRecepcion(pedido.id).subscribe({
      next: (finalizado) => {
        this.sustituirPedido(finalizado);
        this.mensajeExito.set(
          `El pedido ${this.referencia(pedido)} ha pasado a Finalizado. ¡Gracias por tu compra! Lo encontrarás en el Historial.`
        );
        this.recepcionEnCursoId.set(null);
      },
      error: (error: HttpErrorResponse) => {
        this.mensajeAviso.set(
          error.status === ESTADO_CONFLICTO
            ? 'No se pudo confirmar la recepción: el pedido ya no está pendiente.'
            : 'No se pudo confirmar la recepción del pedido.'
        );
        this.recepcionEnCursoId.set(null);
        this.cargarPedidos();
      },
    });
  }

  pedirValoracion(productoId: string, nombre: string, imagen: string | null): void {
    this.productoPorValorar.set({ productoId, nombre, imagen });
    this.mensajeAviso.set(null);
    this.mensajeExito.set(null);
    this.dialogoValoracion()?.nativeElement.showModal();
  }

  urlImagen(imagen: string): string {
    if (/^https?:\/\//i.test(imagen)) {
      return imagen;
    }

    const rutaImagen = imagen.startsWith('/') ? imagen : `/imagenes/productos/${imagen}`;
    return `${URL_BACKEND}${rutaImagen}`;
  }

  cerrarValoracion(): void {
    this.dialogoValoracion()?.nativeElement.close();
  }

  marcarComoValorado(productoId: string, resultado: 'publicada' | 'ya-valorada'): void {
    this.pedidos.update((lista) =>
      lista.map((pedido) =>
        ({
          ...pedido,
          lineas: pedido.lineas.map((linea) =>
            linea.productoId === productoId ? { ...linea, yaValorado: true } : linea
          ),
        })
      )
    );
    this.mensajeAviso.set(null);
    this.mensajeExito.set(
      resultado === 'publicada'
        ? 'Tu valoración se ha publicado correctamente. ¡Gracias por compartir tu opinión!'
        : 'Este producto ya constaba como valorado. Hemos actualizado el pedido.'
    );
  }

  referencia(pedido: PedidoRespuesta): string {
    return referenciaDePedido(pedido.id);
  }

  articulos(pedido: PedidoRespuesta): number {
    return contarArticulos(pedido.lineas);
  }

  etiquetaEstado(estado: string): string {
    return ETIQUETAS_ESTADO[estado] ?? estado;
  }

  direccionTexto(pedido: PedidoRespuesta): string | null {
    const descripcion = pedido.direccionEnvio?.['descripcion'];

    return typeof descripcion === 'string' ? descripcion : null;
  }

  fechaCierre(pedido: PedidoRespuesta): string | null {
    return pedido.fechaFinalizacion ?? pedido.fechaCancelacion;
  }

  etiquetaCierre(pedido: PedidoRespuesta): string {
    return pedido.estado === FINALIZADO ? 'Recibido el' : 'Cancelado el';
  }

  esCancelable(pedido: PedidoRespuesta): boolean {
    return pedido.estado === PAGADO;
  }

  esTramitado(pedido: PedidoRespuesta): boolean {
    return pedido.estado === TRAMITADO;
  }

  private estaEnHistorial(pedido: PedidoRespuesta): boolean {
    return pedido.estado === FINALIZADO || pedido.estado === CANCELADO;
  }

  private instanteDeCierre(pedido: PedidoRespuesta): number {
    return new Date(this.fechaCierre(pedido) ?? pedido.fechaCreacion).getTime();
  }

  private sustituirPedido(actualizado: PedidoRespuesta): void {
    this.pedidos.update((lista) => lista.map((pedido) => (pedido.id === actualizado.id ? actualizado : pedido)));
  }

  private terminarCancelacion(): void {
    this.cancelando.set(false);
    this.cerrarDialogo();
  }
}