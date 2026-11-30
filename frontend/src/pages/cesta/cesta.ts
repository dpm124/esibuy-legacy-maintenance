import { CurrencyPipe, DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Observable } from 'rxjs';

import { PasosCompra } from '../../components/pasos-compra/pasos-compra';
import { CestaRespuesta, CestaService, CestaTienda, LineaCesta } from '../../services/tienda/cesta.service';
import { EnlaceVolverComponent } from '../../components/enlace-volver/enlace-volver.component';


const ESTADO_SIN_PERMISOS = 403;
const ESTADO_CONFLICTO = 409;
const CESTA_VACIA: CestaRespuesta = { tiendas: [], numeroArticulos: 0 };

@Component({
  selector: 'app-cesta',
  standalone: true,
  imports: [CurrencyPipe, DecimalPipe, RouterLink, PasosCompra, EnlaceVolverComponent],
  templateUrl: './cesta.html',
  styleUrl: './cesta.scss',
})
export class Cesta implements OnInit {

  private readonly cestaService = inject(CestaService);

  cesta = signal<CestaRespuesta>(CESTA_VACIA);
  tiendaSeleccionadaId = signal<string | null>(null);
  cargando = signal(true);
  operacionEnCurso = signal(false);
  sinPermisos = signal(false);
  mensajeError = signal<string | null>(null);
  mensajeAviso = signal<string | null>(null);

  tiendaSeleccionada = computed(() =>
    this.cesta().tiendas.find((tienda) => tienda.pedidoId === this.tiendaSeleccionadaId())
  );

  puedeComprar = computed(() => {
    const tienda = this.tiendaSeleccionada();

    return tienda !== undefined
      && !this.tieneProblemasDeStock(tienda)
      && !this.tieneProductosBloqueadosPorPremium(tienda);
  });

  ngOnInit(): void {
    this.cargarCesta();
  }

  cargarCesta(): void {
    this.cargando.set(true);
    this.sinPermisos.set(false);
    this.mensajeError.set(null);

    this.cestaService.obtenerCesta().subscribe({
      next: (cesta) => {
        this.aplicarCesta(cesta);
        this.cargando.set(false);
      },
      error: (error: HttpErrorResponse) => {
        this.sinPermisos.set(error.status === ESTADO_SIN_PERMISOS);
        this.mensajeError.set('No se pudo cargar tu cesta.');
        this.cargando.set(false);
      },
    });
  }

  seleccionarTienda(pedidoId: string): void {
    this.tiendaSeleccionadaId.set(pedidoId);
  }

  aumentarCantidad(linea: LineaCesta): void {
    this.aplicarCambio(this.cestaService.modificarCantidad(linea.productoId, linea.cantidad + 1));
  }

  disminuirCantidad(linea: LineaCesta): void {
    this.aplicarCambio(this.cestaService.modificarCantidad(linea.productoId, linea.cantidad - 1));
  }

  eliminarProducto(linea: LineaCesta): void {
    this.aplicarCambio(this.cestaService.eliminarProducto(linea.productoId));
  }

  superaStock(linea: LineaCesta): boolean {
    return linea.stockDisponible <= 0 || linea.cantidad > linea.stockDisponible;
  }

  estaAgotada(linea: LineaCesta): boolean {
    return linea.stockDisponible <= 0;
  }

  tieneProblemasDeStock(tienda: CestaTienda): boolean {
    return tienda.lineas.some((linea) => this.superaStock(linea));
  }

  tieneProductosBloqueadosPorPremium(tienda: CestaTienda): boolean {
    return tienda.lineas.some((linea) => linea.bloqueadoPorPremium);
  }

  private aplicarCesta(cesta: CestaRespuesta): void {
    this.cesta.set(cesta);
    this.ajustarSeleccion(cesta);
  }

  // Se mantiene la tienda elegida mientras siga en la cesta; con una sola tienda se elige sola
  private ajustarSeleccion(cesta: CestaRespuesta): void {
    const sigueEnLaCesta = cesta.tiendas.some((tienda) => tienda.pedidoId === this.tiendaSeleccionadaId());

    if (sigueEnLaCesta) {
      return;
    }

    this.tiendaSeleccionadaId.set(cesta.tiendas.length === 1 ? cesta.tiendas[0].pedidoId : null);
  }

  private aplicarCambio(peticion: Observable<CestaRespuesta>): void {
    if (this.operacionEnCurso()) {
      return;
    }

    this.operacionEnCurso.set(true);
    this.mensajeAviso.set(null);

    peticion.subscribe({
      next: (cesta) => {
        this.aplicarCesta(cesta);
        this.operacionEnCurso.set(false);
      },
      error: (error: HttpErrorResponse) => {
        this.mensajeAviso.set(
          error.status === ESTADO_CONFLICTO
            ? 'Un producto se ha agotado o ya no tiene stock suficiente. Hemos actualizado tu cesta.'
            : 'No se pudo actualizar la cesta.'
        );
        this.operacionEnCurso.set(false);
        if (error.status === ESTADO_CONFLICTO) {
          this.cargarCesta();
        }
      },
    });
  }
}