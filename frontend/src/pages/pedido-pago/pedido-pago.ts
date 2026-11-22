import { CurrencyPipe} from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';

import { PasosCompra } from '../../components/pasos-compra/pasos-compra';
import { PedidoRespuesta, PedidoService } from '../../services/tienda/pedido.service';
import { EnlaceVolverComponent } from '../../components/enlace-volver/enlace-volver.component';
import { urlDelLogo } from '../../services/identidad/metodo-pago.service';

const ESTADO_PAGADO = 'PAGADO';
const ESTADO_NO_ENCONTRADO = 404;
const ESTADO_CONFLICTO = 409;
const CENTIMOS = 100;

@Component({
  selector: 'app-pedido-pago',
  standalone: true,
  imports: [CurrencyPipe, RouterLink, PasosCompra, EnlaceVolverComponent],
  templateUrl: './pedido-pago.html',
  styleUrl: './pedido-pago.scss',
})
export class PedidoPago implements OnInit {

  private readonly pedidoService = inject(PedidoService);
  private readonly idPedido = inject(ActivatedRoute).snapshot.paramMap.get('id') ?? '';

  pedido = signal<PedidoRespuesta | null>(null);
  cargando = signal(true);
  pagando = signal(false);
  pagoCompletado = signal(false);
  mensajeError = signal<string | null>(null);
  mensajeAviso = signal<string | null>(null);

  pagado = computed(() => this.pedido()?.estado === ESTADO_PAGADO);

  direccionTexto = computed(() => {
    const descripcion = this.pedido()?.direccionEnvio?.['descripcion'];

    return typeof descripcion === 'string' ? descripcion : null;
  });

    // Si el archivo del logo no existe en el servidor, se enseña el icono genérico en lugar de una imagen rota
  logoNoDisponible = signal(false);

  logoMetodo = computed(() => {
    const logo = this.pedido()?.logoMetodoPago;

    return logo && !this.logoNoDisponible() ? urlDelLogo(logo) : null;
  });

  marcarLogoNoDisponible(): void {
    this.logoNoDisponible.set(true);
  }

  ngOnInit(): void {
    this.cargarPedido();
  }

  cargarPedido(): void {
    this.cargando.set(true);
    this.mensajeError.set(null);

    this.pedidoService.obtenerPedido(this.idPedido).subscribe({
      next: (pedido) => {
        this.pedido.set(pedido);
        this.cargando.set(false);
      },
      error: (error: HttpErrorResponse) => {
        this.mensajeError.set(
          error.status === ESTADO_NO_ENCONTRADO
            ? 'No encontramos este pedido.'
            : 'No se pudo cargar el pedido.'
        );
        this.cargando.set(false);
      },
    });
  }

  pagar(): void {
    this.pagando.set(true);
    this.mensajeAviso.set(null);

    this.pedidoService.pagarPedido(this.idPedido).subscribe({
      next: (pedido) => {
        this.pedido.set(pedido);
        this.pagoCompletado.set(true);
        this.pagando.set(false);
      },
      error: (error: HttpErrorResponse) => {
        this.mensajeAviso.set(this.obtenerMensajeDePago(error));
        this.pagando.set(false);
      },
    });
  }

  private obtenerMensajeDePago(error: HttpErrorResponse): string {
    if (error.status === ESTADO_CONFLICTO) {
      return 'Algún producto se ha agotado o el pedido ya no admite pago. Vuelve a la cesta y revisa las cantidades.';
    }

    return 'No se pudo completar el pago.';
  }

    articulos = computed(() =>
    (this.pedido()?.lineas ?? []).reduce((total, linea) => total + linea.cantidad, 0)
  );

  importeSinDescuento = computed(() => {
    const importe = (this.pedido()?.lineas ?? [])
      .reduce((total, linea) => total + linea.precioUnitario * linea.cantidad, 0);

    return Math.round(importe * CENTIMOS) / CENTIMOS;
  });

  ahorro = computed(() => {
    const diferencia = this.importeSinDescuento() - (this.pedido()?.total ?? 0);

    return Math.max(0, Math.round(diferencia * CENTIMOS) / CENTIMOS);
  });
}