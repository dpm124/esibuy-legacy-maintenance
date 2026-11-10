import { Component, input } from '@angular/core';
import { RouterLink } from '@angular/router';

/**
 * Enlace "← Volver a…" para la parte de arriba de una página. Por defecto lleva al catálogo.
 * Con `desactivado` se apaga, para las páginas con un formulario en edición: no se debe salir sin guardar o cancelar.
 */
@Component({
  selector: 'app-enlace-volver',
  imports: [RouterLink],
  templateUrl: './enlace-volver.component.html',
  styleUrl: './enlace-volver.component.scss',
})
export class EnlaceVolverComponent {
  readonly ruta = input('/catalogo');
  readonly texto = input('Volver al catálogo');
  readonly desactivado = input(false);
}