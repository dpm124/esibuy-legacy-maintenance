import { Component, input, output } from '@angular/core';
import { VentanaModalComponent } from '../ventana-modal/ventana-modal.component';

/** Pregunta "¿Estás seguro…?" con los botones Cancelar y Confirmar. */
@Component({
  selector: 'app-dialogo-confirmacion',
  imports: [VentanaModalComponent],
  templateUrl: './dialogo-confirmacion.component.html',
  styleUrl: './dialogo-confirmacion.component.scss',
})
export class DialogoConfirmacionComponent {
  readonly titulo = input.required<string>();
  readonly mensaje = input.required<string>();
  readonly textoCancelar = input('Cancelar');
  readonly textoConfirmar = input('Confirmar');
  readonly peligroso = input(false);
  readonly ocupado = input(false);

  readonly confirmar = output<void>();
  readonly cancelar = output<void>();
}
