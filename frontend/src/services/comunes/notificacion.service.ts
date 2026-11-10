import { Injectable, signal } from '@angular/core';

export type TipoNotificacion = 'exito' | 'error' | 'info';

export interface Notificacion {
  id: number;
  mensaje: string;
  tipo: TipoNotificacion;
}

/**
 * Notificaciones ligeras para dar feedback tras acciones rápidas (favoritos, listas...).
 * Solo se muestra una a la vez y desaparece sola a los pocos segundos.
 */
@Injectable({
  providedIn: 'root',
})
export class NotificacionService {
  private readonly DURACION_MS = 3200;
  private contador = 0;
  private temporizador: ReturnType<typeof setTimeout> | null = null;

  readonly notificacion = signal<Notificacion | null>(null);

  mostrar(mensaje: string, tipo: TipoNotificacion = 'exito'): void {
    this.cancelarTemporizador();
    this.notificacion.set({ id: ++this.contador, mensaje, tipo });
    this.temporizador = setTimeout(() => this.ocultar(), this.DURACION_MS);
  }

  ocultar(): void {
    this.cancelarTemporizador();
    this.notificacion.set(null);
  }

  private cancelarTemporizador(): void {
    if (this.temporizador !== null) {
      clearTimeout(this.temporizador);
      this.temporizador = null;
    }
  }
}
