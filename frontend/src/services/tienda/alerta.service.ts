import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, tap } from 'rxjs';
import { AlertaProductoNuevo } from '../../types/alerta';
import { URL_API } from '../comunes/api.config';

// Dirección del endpoint del backend (http://localhost:8081/api/alertas). Se exporta para usarla en las pruebas.
export const URL_ALERTAS = `${URL_API}/alertas`;

/**
 * HDU 292: llamadas a la API de alertas de producto nuevo en categorías favoritas del cliente.
 * El backend sabe qué cliente es por el token de su sesión (lo añade el interceptor de autenticación),
 * así que nunca se envía el id del usuario.
 *
 * Guarda la última lista recibida en un signal compartido: la cabecera enseña con ella cuántas alertas están sin
 * leer y la página "Mis alertas" la pinta, de modo que ambas siempre coinciden (por ejemplo, al marcar una como leída).
 */
// providedIn 'root': Angular crea un único AlertaService para toda la aplicación
@Injectable({ providedIn: 'root' })
export class AlertaService {
  private readonly http = inject(HttpClient);

  private readonly alertasSignal = signal<AlertaProductoNuevo[]>([]);

  /** Alertas del cliente, de la más reciente a la más antigua (vacía hasta que llegan del servidor). */
  readonly alertas = this.alertasSignal.asReadonly();

  /** Cuántas alertas tiene todavía sin leer: es el número que enseña la campana de la cabecera. */
  readonly noLeidas = computed(() => this.alertasSignal().filter((alerta) => !alerta.leida).length);

  /**
   * Pide las alertas del cliente de la sesión y las guarda para la cabecera y la página.
   * La petición no sale hasta que alguien se suscribe.
   */
  obtenerAlertas(): Observable<AlertaProductoNuevo[]> {
    return this.http
      .get<AlertaProductoNuevo[]>(URL_ALERTAS)
      .pipe(tap((alertas) => this.alertasSignal.set(alertas)));
  }

  /** Vuelve a leer las alertas para refrescar el contador de la cabecera (no avisa si falla: se corrige en la próxima lectura). */
  actualizarContador(): void {
    this.obtenerAlertas().subscribe({ error: () => undefined });
  }

  /**
   * Marca una alerta como leída (PUT /api/alertas/{id}/leida, responde 204 sin contenido) y, cuando el servidor
   * lo confirma, actualiza la lista guardada para que el contador baje.
   */
  marcarLeida(id: string): Observable<void> {
    return this.http.put<void>(`${URL_ALERTAS}/${id}/leida`, null).pipe(
      tap(() =>
        this.alertasSignal.update((alertas) =>
          alertas.map((alerta) => (alerta.id === id ? { ...alerta, leida: true } : alerta)),
        ),
      ),
    );
  }

  /**
   * Da de baja lógica una alerta (DELETE /api/alertas/{id}, responde 204 sin contenido)
   * y, cuando el servidor lo confirma, la retira de la lista guardada para que desaparezca de la vista al instante.
   */
  eliminarAlerta(id: string): Observable<void> {
    return this.http.delete<void>(`${URL_ALERTAS}/${id}`).pipe(
      tap(() =>
        this.alertasSignal.update((alertas) =>
          alertas.filter((alerta) => alerta.id !== id),
        ),
      ),
    );
  }

  /**
   * Da de baja lógica todas las alertas del cliente (DELETE /api/alertas, responde 204 sin contenido)
   * y vacía la lista guardada para retirar todas las alertas de la vista al instante y poner el contador a 0.
   */
  eliminarTodas(): Observable<void> {
    return this.http.delete<void>(URL_ALERTAS).pipe(
      tap(() => this.alertasSignal.set([])),
    );
  }

  /** Olvida las alertas guardadas: se usa al cerrar sesión para que no las vea la siguiente persona. */
  limpiar(): void {
    this.alertasSignal.set([]);
  }
}
