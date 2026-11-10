import { NgTemplateOutlet } from '@angular/common';
import { Component, computed, input, output, signal } from '@angular/core';

const ESTRELLAS: readonly number[] = [1, 2, 3, 4, 5];
const PORCENTAJE_COMPLETO = 100;

let siguienteId = 0;

/**
 * Estrellas reutilizables (HU-19). En modo lectura pinta una media con estrellas parciales (por ejemplo,
 * 3,5 rellena tres estrellas y media). En modo editable permite elegir de 1 a 5 estrellas con ratón o teclado.
 * Las estrellas son SVG propios porque la fuente de iconos del proyecto solo carga la variante de contorno
 * y no hay estrella rellena.
 */
@Component({
  selector: 'app-estrellas',
  imports: [NgTemplateOutlet],
  templateUrl: './estrellas.component.html',
  styleUrl: './estrellas.component.scss',
})
export class EstrellasComponent {
  protected readonly nombre = `estrellas-${siguienteId++}`;

  /** Puntuación de 0 a 5 (admite decimales en modo lectura); null si no hay. */
  readonly valor = input<number | null>(null);
  readonly editable = input(false);
  readonly tamano = input<'normal' | 'grande'>('normal');

  readonly seleccionar = output<number>();

  protected readonly estrellas = ESTRELLAS;
  /** Estrella sobre la que está el ratón o el foco: adelanta visualmente la selección. */
  protected readonly previa = signal<number | null>(null);

  /** Porcentaje relleno (0 a 100) de cada una de las cinco estrellas. */
  protected readonly rellenos = computed(() => {
    const puntuacion = this.editable() ? (this.previa() ?? this.valor() ?? 0) : (this.valor() ?? 0);
    return ESTRELLAS.map((numero) =>
      Math.round(Math.min(1, Math.max(0, puntuacion - (numero - 1))) * PORCENTAJE_COMPLETO),
    );
  });

  protected readonly etiqueta = computed(() => {
    const puntuacion = this.valor();
    return puntuacion === null ? 'Sin valoraciones' : `${puntuacion} de 5 estrellas`;
  });

  protected etiquetaEstrella(numero: number): string {
    return numero === 1 ? '1 estrella' : `${numero} estrellas`;
  }
}
