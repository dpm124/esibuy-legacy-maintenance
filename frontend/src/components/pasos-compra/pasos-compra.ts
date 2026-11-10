import { Component, input } from '@angular/core';

const PASOS_COMPRA = ['Cesta', 'Detalles del pedido', 'Pago'];

@Component({
  selector: 'app-pasos-compra',
  standalone: true,
  templateUrl: './pasos-compra.html',
  styleUrl: './pasos-compra.scss',
})
export class PasosCompra {

  readonly PASOS = PASOS_COMPRA;

  pasoActual = input.required<number>();
}