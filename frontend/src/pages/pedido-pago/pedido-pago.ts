import { CurrencyPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, HostListener, OnInit, computed, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';

import { PasosCompra } from '../../components/pasos-compra/pasos-compra';
import { EnlaceVolverComponent } from '../../components/enlace-volver/enlace-volver.component';
import { urlDelLogo } from '../../services/identidad/metodo-pago.service';
import {
  CLAVE_EVENTO_PAGO_PEDIDO,
  PedidoRespuesta,
  PedidoService,
} from '../../services/tienda/pedido.service';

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
  private pagoConfirmadoEnOtraPestana = false;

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

  @HostListener('window:storage', ['$event'])
  sincronizarPagoEntrePestanas(evento: StorageEvent): void {
    if (evento.key !== CLAVE_EVENTO_PAGO_PEDIDO || !evento.newValue) {
      return;
    }

    const [idPedido] = evento.newValue.split('|');
    if (idPedido !== this.idPedido) {
      return;
    }

    if (!this.pedido()) {
      this.pagoConfirmadoEnOtraPestana = true;
      this.cargarPedido();
      return;
    }

    this.marcarPagadoDesdeOtraPestana();
  }

  cargarPedido(): void {
    this.cargando.set(true);
    this.mensajeError.set(null);

    this.pedidoService.obtenerPedido(this.idPedido).subscribe({
      next: (pedido) => {
        this.pedido.set(pedido);
        if (this.pagoConfirmadoEnOtraPestana) {
          this.marcarPagadoDesdeOtraPestana();
        }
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

  private marcarPagadoDesdeOtraPestana(): void {
    this.pedido.update((pedido) => pedido ? { ...pedido, estado: ESTADO_PAGADO } : pedido);
    this.pagoConfirmadoEnOtraPestana = false;
    this.pagoCompletado.set(false);
    this.pagando.set(false);
    this.mensajeAviso.set(null);
  }

  pagar(): void {
    if (this.pagando() || this.pagado()) {
      return;
    }

    this.pagando.set(true);
    this.mensajeAviso.set(null);

    this.pedidoService.pagarPedido(this.idPedido).subscribe({
      next: (pedido) => {
        this.pedido.set(pedido);
        this.pagoCompletado.set(true);
        this.pagando.set(false);
        if (!this.pedidoService.notificarPagoCompletado(this.idPedido)) {
          this.mensajeAviso.set(
            'El pago se completó, pero no se pudo sincronizar con otras pestañas. Consulta «Mis pedidos» para confirmar el estado.',
          );
        }
      },
      error: (error: HttpErrorResponse) => {
        if (error.status === ESTADO_CONFLICTO) {
          this.refrescarTrasConflictoDePago(error);
          return;
        }
        this.mensajeAviso.set(this.obtenerMensajeDePago(error));
        this.pagando.set(false);
      },
    });
  }

  private refrescarTrasConflictoDePago(error: HttpErrorResponse): void {
    this.pedidoService.obtenerPedido(this.idPedido).subscribe({
      next: (pedido) => {
        this.pedido.set(pedido);
        this.pagando.set(false);
        if (pedido.estado !== ESTADO_PAGADO) {
          this.mensajeAviso.set(this.obtenerMensajeDePago(error));
        }
      },
      error: () => {
        this.mensajeAviso.set(this.obtenerMensajeDePago(error));
        this.pagando.set(false);
      },
    });
  }

  private obtenerMensajeDePago(error: HttpErrorResponse): string {
    if (error.status === ESTADO_CONFLICTO) {
      return 'El pedido ya no admite el pago. Puede haberse abonado en otra pestaña o haberse agotado algún producto; revisa «Mis pedidos» o vuelve a la cesta.';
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