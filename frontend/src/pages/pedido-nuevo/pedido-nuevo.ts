import { CurrencyPipe, DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';

import { PasosCompra } from '../../components/pasos-compra/pasos-compra';
import { CestaRespuesta, CestaService } from '../../services/tienda/cesta.service';
import { OpcionesPedido, OpcionPedido, PedidoRespuesta, PedidoService } from '../../services/tienda/pedido.service';
import { urlDelLogo } from '../../services/identidad/metodo-pago.service';
import { EnlaceVolverComponent } from '../../components/enlace-volver/enlace-volver.component';

const ESTADO_CONFLICTO = 409;
const ESTADO_SIN_PERMISOS = 403;
const MENSAJE_CONFLICTO_POR_DEFECTO = 'Revisa tu cesta: algún producto ya no está disponible.';
const MENSAJE_PREMIUM = 'No puedes confirmar este pedido: contiene productos exclusivos para clientes Premium.';
const CESTA_VACIA: CestaRespuesta = { tiendas: [], numeroArticulos: 0 };
const OPCIONES_VACIAS: OpcionesPedido = { direcciones: [], metodosPago: [] };

@Component({
  selector: 'app-pedido-nuevo',
  standalone: true,
  imports: [CurrencyPipe, DecimalPipe, RouterLink, PasosCompra, EnlaceVolverComponent],
  templateUrl: './pedido-nuevo.html',
  styleUrl: './pedido-nuevo.scss',
})
export class PedidoNuevo implements OnInit {

  private readonly cestaService = inject(CestaService);
  private readonly pedidoService = inject(PedidoService);
  private readonly idPedido = inject(ActivatedRoute).snapshot.paramMap.get('id') ?? '';

  cesta = signal<CestaRespuesta>(CESTA_VACIA);
  opciones = signal<OpcionesPedido>(OPCIONES_VACIAS);
  cargando = signal(true);
  enviando = signal(false);
  mensajeError = signal<string | null>(null);
  mensajeAviso = signal<string | null>(null);
  direccionSeleccionada = signal('');
  metodoPagoSeleccionado = signal('');
  pedidoCreado = signal<PedidoRespuesta | null>(null);

  tienda = computed(() =>
    this.cesta().tiendas.find((cestaTienda) => cestaTienda.pedidoId === this.idPedido)
  );

  hayProblemasDeStock = computed(() =>
    (this.tienda()?.lineas ?? []).some((linea) => linea.cantidad > linea.stockDisponible)
  );

  hayProductosBloqueadosPorPremium = computed(() =>
    (this.tienda()?.lineas ?? []).some((linea) => linea.bloqueadoPorPremium)
  );

  puedeConfirmar = computed(() =>
    (this.tienda()?.lineas.length ?? 0) > 0
    && !this.hayProblemasDeStock()
    && !this.hayProductosBloqueadosPorPremium()
    && this.direccionSeleccionada() !== ''
    && this.metodoPagoSeleccionado() !== ''
    && !this.enviando()
  );

  direccionElegida = computed(() =>
    this.buscarDescripcion(this.opciones().direcciones, this.direccionSeleccionada())
  );

  metodoPagoElegido = computed(() =>
    this.buscarDescripcion(this.opciones().metodosPago, this.metodoPagoSeleccionado())
  );

  // Logos cuya imagen no se ha podido cargar (porque falte el archivo): se deja de enseñarlos
  logosNoDisponibles = signal<ReadonlySet<string>>(new Set());

  logoMetodoElegido = computed(() => {
    const logo = this.opciones().metodosPago
      .find((metodo) => metodo.id === this.metodoPagoSeleccionado())?.logo;

    return logo && !this.logosNoDisponibles().has(logo) ? logo : null;
  });

    urlLogo(logo: string): string {
    return urlDelLogo(logo);
  }

  logoNoDisponible(logo: string): void {
    this.logosNoDisponibles.update((rutas) => new Set(rutas).add(logo));
  }

  ngOnInit(): void {
    this.cargarDatos();
  }

  cargarDatos(): void {
    this.cargando.set(true);
    this.mensajeError.set(null);

    forkJoin({
      cesta: this.cestaService.obtenerCesta(),
      opciones: this.pedidoService.obtenerOpciones(),
    }).subscribe({
      next: ({ cesta, opciones }) => {
        this.cesta.set(cesta);
        this.opciones.set(opciones);
        this.cargando.set(false);
      },
      error: () => {
        this.mensajeError.set('No se pudieron cargar los datos del pedido.');
        this.cargando.set(false);
      },
    });
  }

  seleccionarDireccion(evento: Event): void {
    this.direccionSeleccionada.set((evento.target as HTMLSelectElement).value);
  }

  seleccionarMetodoPago(evento: Event): void {
    this.metodoPagoSeleccionado.set((evento.target as HTMLSelectElement).value);
  }

  confirmarPedido(): void {
    if (!this.puedeConfirmar()) {
      return;
    }

    this.enviando.set(true);
    this.mensajeAviso.set(null);

    this.pedidoService
      .realizarPedido(this.idPedido, this.direccionSeleccionada(), this.metodoPagoSeleccionado())
      .subscribe({
        next: (pedido) => {
          this.pedidoCreado.set(pedido);
          this.enviando.set(false);
        },
        error: (error: HttpErrorResponse) => {
          this.mensajeAviso.set(
            error.status === ESTADO_SIN_PERMISOS
              ? error.error?.message || MENSAJE_PREMIUM
              : error.status === ESTADO_CONFLICTO
                ? error.error?.message || MENSAJE_CONFLICTO_POR_DEFECTO
                : 'No se pudo crear el pedido.'
          );
          this.enviando.set(false);
        },
      });
  }

  private buscarDescripcion(opciones: OpcionPedido[], id: string): string | null {
    return opciones.find((opcion) => opcion.id === id)?.descripcion ?? null;
  }
}