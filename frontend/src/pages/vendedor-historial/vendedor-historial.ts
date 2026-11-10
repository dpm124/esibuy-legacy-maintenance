import { CurrencyPipe, DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { EnlaceVolverComponent } from '../../components/enlace-volver/enlace-volver.component';
import { PedidoVendedor, PedidoVendedorService } from '../../services/tienda/pedido-vendedor.service';
import { contarArticulos, referenciaDePedido } from '../../utils/pedido.utils';

const ESTADO_SIN_PERMISOS = 403;

/*
Historial de pedidos del vendedor (HU-43): los pedidos de su tienda que el cliente ya ha recibido, en
solo lectura. Reutiliza los estilos de "Pedidos por tramitar" porque las tarjetas son las mismas.
*/
@Component({
  selector: 'app-vendedor-historial',
  standalone: true,
  imports: [CurrencyPipe, DatePipe, RouterLink, EnlaceVolverComponent],
  templateUrl: './vendedor-historial.html',
  styleUrls: ['../vendedor-pedidos/vendedor-pedidos.scss', './vendedor-historial.scss'],
})
export class VendedorHistorial implements OnInit {

  private readonly pedidoVendedorService = inject(PedidoVendedorService);

  pedidos = signal<PedidoVendedor[]>([]);
  cargando = signal(true);
  sinPermisos = signal(false);
  mensajeError = signal<string | null>(null);

  ngOnInit(): void {
    this.cargarHistorial();
  }

  cargarHistorial(): void {
    this.cargando.set(true);
    this.sinPermisos.set(false);
    this.mensajeError.set(null);

    this.pedidoVendedorService.listarHistorial().subscribe({
      next: (pedidos) => {
        this.pedidos.set(pedidos);
        this.cargando.set(false);
      },
      error: (error: HttpErrorResponse) => {
        this.sinPermisos.set(error.status === ESTADO_SIN_PERMISOS);
        this.mensajeError.set('No se pudo cargar el historial de pedidos.');
        this.cargando.set(false);
      },
    });
  }

  referencia(pedido: PedidoVendedor): string {
    return referenciaDePedido(pedido.id);
  }

  articulos(pedido: PedidoVendedor): number {
    return contarArticulos(pedido.lineas);
  }
}