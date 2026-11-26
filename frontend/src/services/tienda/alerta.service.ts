import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, tap } from 'rxjs';
import { AlertaProductoNuevo } from '../../types/alerta';
import { URL_API } from '../comunes/api.config';
import { NotificacionService } from '../comunes/notificacion.service';
import { SesionService } from '../identidad/sesion.service';

// Dirección del endpoint del backend (https://localhost:8081/api/alertas). Se exporta para usarla en las pruebas.
export const URL_ALERTAS = `${URL_API}/alertas`;
export const URL_ALERTAS_STREAM = `${URL_ALERTAS}/stream`;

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
  private readonly notificacionService = inject(NotificacionService);
  private readonly sesionService = inject(SesionService);

  private readonly alertasSignal = signal<AlertaProductoNuevo[]>([]);
  private alertasInicializadas = false;
  private controladorStream: AbortController | null = null;
  private refrescoPendiente: ReturnType<typeof setTimeout> | null = null;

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
      .pipe(tap((alertas) => this.actualizarAlertas(alertas)));
  }

  private actualizarAlertas(alertas: AlertaProductoNuevo[]): void {
    if (this.alertasInicializadas) {
      const idsAnteriores = new Set(this.alertasSignal().map((alerta) => alerta.id));
      const nuevas = alertas.filter((alerta) => !idsAnteriores.has(alerta.id));
      if (nuevas.length > 0) {
        const mensaje = nuevas.length === 1
          ? `Nueva alerta: ${nuevas[0].nombreProducto}.`
          : `Tienes ${nuevas.length} alertas nuevas.`;
        this.notificacionService.mostrar(mensaje, 'info');
      }
    }
    this.alertasInicializadas = true;
    this.alertasSignal.set(alertas);
  }

  /** Vuelve a leer las alertas para refrescar el contador de la cabecera (no avisa si falla: se corrige en la próxima lectura). */
  actualizarContador(): void {
    this.obtenerAlertas().subscribe({ error: () => undefined });
  }

  /** Abre un único canal SSE para recibir avisos inmediatos mientras haya una sesión de cliente. */
  conectarEnTiempoReal(): void {
    if (this.controladorStream) {
      return;
    }
    const token = this.sesionService.usuario()?.token;
    if (!token) {
      return;
    }
    const controlador = new AbortController();
    this.controladorStream = controlador;
    void this.escucharStream(token, controlador);
  }

  desconectarEnTiempoReal(): void {
    this.controladorStream?.abort();
    this.controladorStream = null;
  }

  private async escucharStream(token: string, controlador: AbortController): Promise<void> {
    let esperaMs = 500;
    while (!controlador.signal.aborted) {
      try {
        const respuesta = await fetch(URL_ALERTAS_STREAM, {
          headers: { Authorization: `Bearer ${token}`, Accept: 'text/event-stream' },
          signal: controlador.signal,
        });
        if (!respuesta.ok || !respuesta.body) {
          throw new Error(`No se pudo abrir el canal de alertas (${respuesta.status})`);
        }

        // Al reconectar, sincroniza las alertas que pudieron llegar durante el corte del canal.
        this.actualizarContador();
        esperaMs = 500;
        await this.leerEventos(respuesta.body, controlador);
        if (!controlador.signal.aborted) {
          await new Promise((resolve) => setTimeout(resolve, esperaMs));
          esperaMs = Math.min(esperaMs * 2, 10_000);
        }
      } catch {
        if (!controlador.signal.aborted) {
          await new Promise((resolve) => setTimeout(resolve, esperaMs));
          esperaMs = Math.min(esperaMs * 2, 10_000);
        }
      }
    }
  }

  private async leerEventos(cuerpo: ReadableStream<Uint8Array>, controlador: AbortController): Promise<void> {
    const lector = cuerpo.getReader();
    const decodificador = new TextDecoder();
    let pendiente = '';
    try {
      while (!controlador.signal.aborted) {
        const { value, done } = await lector.read();
        if (done) {
          return;
        }
        pendiente += decodificador.decode(value, { stream: true }).replaceAll('\r\n', '\n');
        const eventos = pendiente.split('\n\n');
        pendiente = eventos.pop() ?? '';
        const contieneAlerta = eventos.some((evento) =>
          evento.split('\n').some((linea) => linea.startsWith('event:') && linea.slice(6).trim() === 'alerta'),
        );
        if (contieneAlerta) {
          this.programarActualizacion();
        }
      }
    } finally {
      await lector.cancel().catch(() => undefined);
    }
  }

  private programarActualizacion(): void {
    if (this.refrescoPendiente !== null) {
      clearTimeout(this.refrescoPendiente);
    }
    this.refrescoPendiente = setTimeout(() => {
      this.refrescoPendiente = null;
      this.actualizarContador();
    }, 100);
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
    this.desconectarEnTiempoReal();
    if (this.refrescoPendiente !== null) {
      clearTimeout(this.refrescoPendiente);
      this.refrescoPendiente = null;
    }
    this.alertasSignal.set([]);
    this.alertasInicializadas = false;
  }
}
