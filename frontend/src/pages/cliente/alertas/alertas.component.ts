import { CurrencyPipe, DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { DialogoConfirmacionComponent } from '../../../components/dialogo-confirmacion/dialogo-confirmacion.component';
import { AlertaService } from '../../../services/tienda/alerta.service';
import { AlertaProductoNuevo } from '../../../types/alerta';

/** Situación de la lista: mientras llega del servidor, ya cargada o con un error. */
type EstadoCarga = 'cargando' | 'cargada' | 'error';

// Códigos HTTP que se tratan de forma especial (0 = el navegador no ha podido hablar con el servidor)
const ESTADO_SIN_CONEXION = 0;
const ESTADO_SIN_PERMISOS = 403;
const MENSAJE_SIN_CONEXION = 'No se ha podido conectar con el servidor. Inténtalo de nuevo más tarde.';
const MENSAJE_SIN_PERMISOS = 'Solo los clientes pueden consultar sus alertas.';
const MENSAJE_ERROR = 'No se han podido cargar tus alertas. Inténtalo de nuevo.';
const MENSAJE_NO_MARCADA = 'No se ha podido marcar la alerta como leída. Inténtalo de nuevo.';
const MENSAJE_NO_ELIMINADA = 'No se ha podido eliminar la alerta. Inténtalo de nuevo.';
const MENSAJE_NO_ELIMINADAS_TODAS = 'No se han podido eliminar las alertas. Inténtalo de nuevo.';

/**
 * HDU 292: página "Mis alertas". El cliente ve aquí los productos nuevos que se han publicado en sus categorías
 * favoritas, de los más recientes a los más antiguos, y puede abrir el producto o marcar la alerta como leída.
 * Abrir el producto desde la alerta también la marca como leída.
 * Ruta: /perfil/alertas (solo CLIENTE, ver pages/cliente/cliente.routes.ts).
 *
 * La lista vive en AlertaService (la comparte con el contador de la cabecera); aquí solo se guarda el estado de la
 * página. La lógica está aquí y el aspecto en alertas.component.html y .scss.
 */
@Component({
  selector: 'app-alertas',
  imports: [CurrencyPipe, DatePipe, RouterLink, DialogoConfirmacionComponent],
  templateUrl: './alertas.component.html',
  styleUrl: './alertas.component.scss',
})
export class AlertasComponent implements OnInit {
  // Servicio que hace las llamadas GET /api/alertas y PUT /api/alertas/{id}/leida
  private readonly alertaService = inject(AlertaService);

  /** Alertas del cliente (el signal del servicio: al marcar una como leída, la página se repinta sola). */
  protected readonly alertas = this.alertaService.alertas;
  /** Qué parte de la página se muestra: huecos de carga, la lista (o el mensaje de vacía) o el error. */
  protected readonly estado = signal<EstadoCarga>('cargando');
  protected readonly mensajeError = signal('');
  /** Sin permisos (403) no tiene sentido ofrecer "Reintentar": volvería a fallar. */
  protected readonly puedeReintentar = signal(true);
  /** Aviso de arriba ('' = no se muestra): solo sale si no se ha podido marcar una alerta como leída. */
  protected readonly aviso = signal('');
  /** Texto del contador ("3 alertas, 1 sin leer"). computed se recalcula solo al cambiar la lista. */
  protected readonly textoContador = computed(() => {
    const total = this.alertas().length;
    return `${total} ${total === 1 ? 'alerta' : 'alertas'}, ${this.alertaService.noLeidas()} sin leer`;
  });

  /** Alerta que se va a eliminar; mientras no es null se muestra el diálogo de confirmación. */
  protected readonly alertaAEliminar = signal<AlertaProductoNuevo | null>(null);
  /** True cuando se muestra el diálogo de confirmación para eliminar todas las alertas. */
  protected readonly confirmandoEliminarTodas = signal(false);
  /** True mientras se procesa la eliminación en el backend (el botón del diálogo se desactiva). */
  protected readonly eliminando = signal(false);

  /** Angular lo llama una vez al mostrar la página: es el momento de pedir los datos. */
  ngOnInit(): void {
    this.cargarAlertas();
  }

  /**
   * Pide al backend las alertas del cliente de la sesión y actualiza el estado de la página.
   * También lo usa el botón "Reintentar" cuando la carga falla.
   */
  cargarAlertas(): void {
    this.estado.set('cargando');
    this.mensajeError.set('');
    this.alertaService.obtenerAlertas().subscribe({
      next: () => this.estado.set('cargada'),
      error: (respuesta: HttpErrorResponse) => {
        // Si la sesión ha caducado (401), el interceptor de autenticación ya lleva al login
        this.mensajeError.set(obtenerMensajeError(respuesta));
        this.puedeReintentar.set(respuesta.status !== ESTADO_SIN_PERMISOS);
        this.estado.set('error');
      },
    });
  }

  /** Botón "Marcar como leída" de una alerta pendiente. */
  marcarLeida(alerta: AlertaProductoNuevo): void {
    this.aviso.set('');
    this.alertaService.marcarLeida(alerta.id).subscribe({
      error: () => this.aviso.set(MENSAJE_NO_MARCADA),
    });
  }

  /**
   * Abre el diálogo de confirmación para eliminar la alerta por si se ha pulsado por error.
   */
  solicitarEliminacion(alerta: AlertaProductoNuevo): void {
    this.aviso.set('');
    this.alertaAEliminar.set(alerta);
  }

  /** Cancela la eliminación y cierra el diálogo. */
  cancelarEliminacion(): void {
    this.alertaAEliminar.set(null);
  }

  /**
   * El cliente ha confirmado en el diálogo: se envía la petición de borrado lógico
   * y la alerta desaparece de la vista al completarse.
   */
  confirmarEliminacion(): void {
    const alerta = this.alertaAEliminar();
    if (alerta === null) {
      return;
    }
    this.eliminando.set(true);
    this.alertaService.eliminarAlerta(alerta.id).subscribe({
      next: () => {
        this.terminarEliminacion();
      },
      error: () => {
        this.terminarEliminacion();
        this.aviso.set(MENSAJE_NO_ELIMINADA);
      },
    });
  }

  private terminarEliminacion(): void {
    this.eliminando.set(false);
    this.alertaAEliminar.set(null);
  }

  /** Texto del diálogo de confirmación. */
  preguntaEliminar(alerta: AlertaProductoNuevo): string {
    return `¿Seguro que quieres eliminar la alerta del producto "${alerta.nombreProducto}"?`;
  }

  /** Abre el diálogo de confirmación para eliminar todas las alertas. */
  solicitarEliminarTodas(): void {
    this.aviso.set('');
    this.confirmandoEliminarTodas.set(true);
  }

  /** Cancela la eliminación masiva y cierra el diálogo. */
  cancelarEliminarTodas(): void {
    this.confirmandoEliminarTodas.set(false);
  }

  /** Confirma la eliminación de todas las alertas. */
  confirmarEliminarTodas(): void {
    this.eliminando.set(true);
    this.alertaService.eliminarTodas().subscribe({
      next: () => {
        this.eliminando.set(false);
        this.confirmandoEliminarTodas.set(false);
      },
      error: () => {
        this.eliminando.set(false);
        this.confirmandoEliminarTodas.set(false);
        this.aviso.set(MENSAJE_NO_ELIMINADAS_TODAS);
      },
    });
  }

  /**
   * Clic en el nombre del producto: la navegación al detalle sigue su curso y, a la vez, la alerta pendiente se
   * marca como leída. Si esa petición falla no se avisa: el cliente ya está viendo el producto y la alerta
   * seguirá pendiente la próxima vez que abra la página.
   */
  abrirProducto(alerta: AlertaProductoNuevo): void {
    if (alerta.leida) {
      return;
    }
    this.alertaService.marcarLeida(alerta.id).subscribe({ error: () => undefined });
  }

  /** Botón ✕ del aviso de arriba. */
  ocultarAviso(): void {
    this.aviso.set('');
  }
}

/** Mensaje que se enseña cuando falla la carga, según el motivo del error. */
function obtenerMensajeError(respuesta: HttpErrorResponse): string {
  if (respuesta.status === ESTADO_SIN_CONEXION) {
    return MENSAJE_SIN_CONEXION;
  }
  if (respuesta.status === ESTADO_SIN_PERMISOS) {
    return MENSAJE_SIN_PERMISOS;
  }
  return MENSAJE_ERROR;
}
