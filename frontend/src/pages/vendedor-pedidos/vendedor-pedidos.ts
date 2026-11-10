import { CurrencyPipe, DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, ElementRef, OnInit, inject, signal, viewChild } from '@angular/core';
import { RouterLink } from '@angular/router';

import { PedidoVendedor, PedidoVendedorService } from '../../services/tienda/pedido-vendedor.service';
import { EnlaceVolverComponent } from '../../components/enlace-volver/enlace-volver.component';

const ESTADO_SIN_PERMISOS = 403;
const ESTADO_CONFLICTO = 409;
const LONGITUD_REFERENCIA = 6;

@Component({
  selector: 'app-vendedor-pedidos',
  standalone: true,
  imports: [CurrencyPipe, DatePipe, RouterLink, EnlaceVolverComponent],
  templateUrl: './vendedor-pedidos.html',
  styleUrl: './vendedor-pedidos.scss',
})
export class VendedorPedidos implements OnInit {

  private readonly pedidoVendedorService = inject(PedidoVendedorService);
  private readonly dialogo = viewChild<ElementRef<HTMLDialogElement>>('dialogoTramitar');

  pedidos = signal<PedidoVendedor[]>([]);
  cargando = signal(true);
  tramitando = signal(false);
  sinPermisos = signal(false);
  mensajeError = signal<string | null>(null);
  mensajeAviso = signal<string | null>(null);
  mensajeExito = signal<string | null>(null);
  pedidoPorTramitar = signal<PedidoVendedor | null>(null);

  ngOnInit(): void {
    this.cargarPedidos();
  }

  cargarPedidos(): void {
    this.cargando.set(true);
    this.sinPermisos.set(false);
    this.mensajeError.set(null);

    this.pedidoVendedorService.listarPedidosPendientes().subscribe({
      next: (pedidos) => {
        this.pedidos.set(pedidos);
        this.cargando.set(false);
      },
      error: (error: HttpErrorResponse) => {
        this.sinPermisos.set(error.status === ESTADO_SIN_PERMISOS);
        this.mensajeError.set('No se pudieron cargar los pedidos.');
        this.cargando.set(false);
      },
    });
  }

  pedirConfirmacion(pedido: PedidoVendedor): void {
    this.pedidoPorTramitar.set(pedido);
    this.dialogo()?.nativeElement.showModal();
  }

  cerrarDialogo(): void {
    this.dialogo()?.nativeElement.close();
  }

  confirmarTramitacion(): void {
    const pedido = this.pedidoPorTramitar();

    if (!pedido) {
      return;
    }

    this.tramitando.set(true);
    this.mensajeAviso.set(null);
    this.mensajeExito.set(null);

    this.pedidoVendedorService.tramitarPedido(pedido.id).subscribe({
      next: () => {
        this.pedidos.update((lista) => lista.filter((actual) => actual.id !== pedido.id));
        this.mensajeExito.set(`El pedido ${this.referencia(pedido)} se ha tramitado correctamente.`);
        this.terminarTramitacion();
      },
      error: (error: HttpErrorResponse) => {
        this.mensajeAviso.set(
          error.status === ESTADO_CONFLICTO
            ? 'El pedido ya no está pendiente: puede que el cliente lo haya cancelado.'
            : 'No se pudo tramitar el pedido.'
        );
        this.terminarTramitacion();
        this.cargarPedidos();
      },
    });
  }

  referencia(pedido: PedidoVendedor): string {
    return '#' + pedido.id.slice(-LONGITUD_REFERENCIA).toUpperCase();
  }

  articulos(pedido: PedidoVendedor): number {
    return pedido.lineas.reduce((total, linea) => total + linea.cantidad, 0);
  }

  private terminarTramitacion(): void {
    this.tramitando.set(false);
    this.cerrarDialogo();
  }
}