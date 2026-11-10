import { Component, ElementRef, afterNextRender, input, output, viewChild } from '@angular/core';

let contadorVentanas = 0;

/**
 * Ventana emergente reutilizable: oscurece el fondo y muestra el contenido proyectado.
 * Se cierra con la X, con la tecla Escape o pulsando fuera de la ventana.
 * Los formularios largos (añadir dirección y método de pago) desactivan lo de pulsar fuera con
 * [cerrarAlPulsarFuera]="false", para que un clic sin querer no borre lo que el cliente ha escrito.
 */
@Component({
  selector: 'app-ventana-modal',
  templateUrl: './ventana-modal.component.html',
  styleUrl: './ventana-modal.component.scss',
  host: {
    '(document:keydown.escape)': 'cerrar.emit()',
    '(click)': 'pulsarFondo($event)',
  },
})
export class VentanaModalComponent {
  readonly titulo = input.required<string>();
  readonly anchoMaximo = input('520px');
  /** Si es false, pulsar en el fondo oscuro no cierra la ventana (la X y Escape siguen cerrándola). */
  readonly cerrarAlPulsarFuera = input(true);
  readonly cerrar = output<void>();

  protected readonly idTitulo = `ventana-modal-titulo-${++contadorVentanas}`;
  private readonly ventana = viewChild.required<ElementRef<HTMLElement>>('ventana');
  private readonly fondo = viewChild.required<ElementRef<HTMLElement>>('fondo');

  constructor() {
    // Lleva el foco al primer campo o botón para poder usar la ventana solo con teclado
    afterNextRender(() => {
      this.ventana().nativeElement.querySelector<HTMLElement>('input, textarea, button:not(.cerrar)')?.focus();
    });
  }

  /**
   * Clic en el fondo oscuro (fuera de la ventana): la cierra, salvo que se haya desactivado con cerrarAlPulsarFuera.
   */
  protected pulsarFondo(evento: Event): void {
    // Los clics dentro de la ventana no la cierran ni se propagan fuera del componente (como antes)
    if (evento.target !== this.fondo().nativeElement) {
      evento.stopPropagation();
      return;
    }
    if (this.cerrarAlPulsarFuera()) {
      this.cerrar.emit();
    }
  }
}
