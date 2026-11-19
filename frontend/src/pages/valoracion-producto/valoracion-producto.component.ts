import { DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, effect, inject, input, output, signal, untracked } from '@angular/core';
import { ValoracionService } from '../../services/tienda/valoracion.service';
import { ValoracionProducto } from '../../types/valoracion';
import { DialogoConfirmacionComponent } from '../../components/dialogo-confirmacion/dialogo-confirmacion.component';
import { EstrellasComponent } from '../estrellas/estrellas.component';

/**
 * HU-19 · Valoraciones de un producto en su detalle del catálogo (solo clientes).
 * Muestra la media y el número de valoraciones y, según el caso, el selector de estrellas (el cliente ha
 * recibido el producto y no lo ha valorado), su propia valoración (ya valoró) o el motivo por el que
 * todavía no puede valorar. La valoración no se puede modificar, así que se pide confirmación antes de publicarla.
 */
@Component({
  selector: 'app-valoracion-producto',
  imports: [DecimalPipe, EstrellasComponent, DialogoConfirmacionComponent],
  templateUrl: './valoracion-producto.component.html',
  styleUrl: './valoracion-producto.component.scss',
})
export class ValoracionProductoComponent {
  private readonly valoracionService = inject(ValoracionService);

  readonly idProducto = input.required<string>();
  readonly valoracionActualizada = output<'publicada' | 'ya-valorada'>();

  protected readonly cargando = signal(true);
  protected readonly mensajeError = signal<string | null>(null);
  protected readonly datos = signal<ValoracionProducto | null>(null);

  protected readonly seleccion = signal<number | null>(null);
  protected readonly confirmando = signal(false);
  protected readonly enviando = signal(false);
  protected readonly mensajeEnvio = signal<string | null>(null);
  protected readonly publicada = signal(false);

  constructor() {
    // Si el detalle pasa a otro producto, se vuelve a cargar y se limpia lo que estaba a medias
    effect(() => {
      this.idProducto(); // se lee solo para que el efecto se repita al cambiar de producto
      untracked(() => {
        this.seleccion.set(null);
        this.publicada.set(false);
        this.cargar();
      });
    });
  }

  protected cargar(): void {
    this.cargando.set(true);
    this.mensajeError.set(null);
    this.consultar();
  }

  protected pedirConfirmacion(): void {
    if (this.seleccion() !== null) {
      this.mensajeEnvio.set(null);
      this.confirmando.set(true);
    }
  }

  protected cancelarConfirmacion(): void {
    this.confirmando.set(false);
  }

  protected textoConfirmacion(): string {
    const puntuacion = this.seleccion();
    const estrellas = puntuacion === 1 ? '1 estrella' : `${puntuacion} estrellas`;
    return `Vas a valorar este producto con ${estrellas}. Una vez publicada, no podrás modificarla ni eliminarla.`;
  }

  protected publicar(): void {
    const puntuacion = this.seleccion();
    if (puntuacion === null || this.enviando()) {
      return;
    }

    this.enviando.set(true);
    this.valoracionService.valorarProducto(this.idProducto(), puntuacion).subscribe({
      next: () => {
        this.enviando.set(false);
        this.confirmando.set(false);
        this.publicada.set(true);
        this.consultar();
        this.valoracionActualizada.emit('publicada');
      },
      error: (error: HttpErrorResponse) => {
        this.enviando.set(false);
        this.confirmando.set(false);
        this.mensajeEnvio.set(this.obtenerMensajeEnvio(error));
        if (error.status === 409) {
          // Ya estaba valorado (por ejemplo, desde otra pestaña): se refresca para mostrar su valoración
          this.consultar();
        }
      },
    });
  }

  private consultar(): void {
    this.valoracionService.consultarValoracion(this.idProducto()).subscribe({
      next: (datos) => {
        this.datos.set(datos);
        this.cargando.set(false);
        if (datos.miPuntuacion !== null && !this.publicada()) {
          this.valoracionActualizada.emit('ya-valorada');
        }
      },
      error: (error: HttpErrorResponse) => {
        this.mensajeError.set(this.obtenerMensajeCarga(error));
        this.cargando.set(false);
      },
    });
  }

  private obtenerMensajeCarga(error: HttpErrorResponse): string {
    if (error.status === 0) {
      return 'No se pudo conectar con ESIBuy. Comprueba que el servidor esté disponible.';
    }
    return 'No se pudieron cargar las valoraciones. Inténtalo de nuevo.';
  }

  private obtenerMensajeEnvio(error: HttpErrorResponse): string {
    if (error.status === 0) {
      return 'No se pudo conectar con ESIBuy. Comprueba que el servidor esté disponible.';
    }
    return error.error?.mensaje ?? 'No se pudo publicar la valoración. Inténtalo de nuevo.';
  }
}
