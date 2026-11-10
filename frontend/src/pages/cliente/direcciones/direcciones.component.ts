import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { DialogoConfirmacionComponent } from '../../../components/dialogo-confirmacion/dialogo-confirmacion.component';
import { FormularioDireccionComponent } from '../../formulario-direccion/formulario-direccion.component';
import { DireccionService } from '../../../services/identidad/direccion.service';
import { Direccion } from '../../../types/direccion';

/** Situación de la lista: mientras llega del servidor, ya cargada o con un error. */
type EstadoCarga = 'cargando' | 'cargada' | 'error';
/** Color del aviso de arriba: informativo (azul), de confirmación (verde) o de error (rojo). */
type TipoAviso = 'info' | 'exito' | 'error';

// Códigos HTTP que se tratan de forma especial (0 = el navegador no ha podido hablar con el servidor)
const ESTADO_SIN_CONEXION = 0;
const ESTADO_SIN_PERMISOS = 403;
const MENSAJE_SIN_CONEXION = 'No se ha podido conectar con el servidor. Inténtalo de nuevo más tarde.';
const MENSAJE_SIN_PERMISOS = 'Solo los clientes pueden guardar direcciones de envío.';
const MENSAJE_ERROR = 'No se han podido cargar tus direcciones. Inténtalo de nuevo.';
const MENSAJE_NO_ELIMINADA = 'No se ha podido eliminar la dirección. Inténtalo de nuevo.';

/**
 * HU-04: página "Mis direcciones". El cliente consulta las direcciones de envío guardadas en su cuenta
 * y desde aquí accede a añadir (HU-05), modificar (HU-08) y eliminar (HU-09) una dirección.
 * HU-05: "Añadir dirección" abre el formulario en una ventana emergente (FormularioDireccionComponent).
 * HU-08: "Modificar" abre esa misma ventana con los datos de la dirección.
 * HU-09: "Eliminar" pide confirmación (DialogoConfirmacionComponent) antes de borrarla.
 * Las direcciones de un pedido pagado que todavía no ha finalizado no se pueden modificar ni eliminar:
 * sus botones se desactivan y la tarjeta explica por qué (el backend lo comprueba también).
 * Ruta: /perfil/direcciones (solo CLIENTE, ver pages/cliente/cliente.routes.ts).
 *
 * La lógica está aquí y el aspecto en direcciones.component.html y .scss.
 * Los datos se guardan en "signals": cuando cambia su valor, Angular vuelve a pintar la parte de la página que los usa.
 */
@Component({
  selector: 'app-direcciones',
  imports: [RouterLink, FormularioDireccionComponent, DialogoConfirmacionComponent],
  templateUrl: './direcciones.component.html',
  styleUrl: './direcciones.component.scss',
})
export class DireccionesComponent implements OnInit {
  // Servicio que hace la llamada GET /api/direcciones (inject = Angular nos da la instancia compartida)
  private readonly direccionService = inject(DireccionService);

  /** Direcciones recibidas del servidor (vacía hasta que llegan). */
  protected readonly direcciones = signal<Direccion[]>([]);
  /** Qué parte de la página se muestra: huecos de carga, la lista (o el mensaje de vacía) o el error. */
  protected readonly estado = signal<EstadoCarga>('cargando');
  protected readonly mensajeError = signal('');
  /** Sin permisos (403) no tiene sentido ofrecer "Reintentar": volvería a fallar. */
  protected readonly puedeReintentar = signal(true);
  /** Aviso de arriba ('' = no se muestra): "Dirección … guardada / modificada / eliminada…" o un error. */
  protected readonly aviso = signal('');
  protected readonly tipoAviso = signal<TipoAviso>('info');
  /** HU-05 y HU-08: true mientras la ventana del formulario está abierta. */
  protected readonly formularioAbierto = signal(false);
  /** HU-08: dirección que se está modificando en la ventana (null = la ventana es "Añadir dirección"). */
  protected readonly direccionEnEdicion = signal<Direccion | null>(null);
  /** HU-09: dirección que se va a eliminar; mientras no es null se ve el diálogo "¿Eliminar…?". */
  protected readonly direccionAEliminar = signal<Direccion | null>(null);
  /** HU-09: true mientras se espera al backend tras confirmar (el botón del diálogo se desactiva). */
  protected readonly eliminando = signal(false);
  /** Texto del contador ("1 dirección" / "3 direcciones"). computed se recalcula solo al cambiar la lista. */
  protected readonly textoContador = computed(() => {
    const total = this.direcciones().length;
    return `${total} ${total === 1 ? 'dirección' : 'direcciones'}`;
  });

  /**
   * Angular lo llama una vez al mostrar la página: es el momento de pedir los datos.
   */
  ngOnInit(): void {
    this.cargarDirecciones();
  }

  /**
   * Pide al backend las direcciones del cliente de la sesión y actualiza el estado de la página.
   * También lo usa el botón "Reintentar" cuando la carga falla.
   * No se envía ningún id: el backend sabe quién es el cliente por el token de su sesión.
   */
  cargarDirecciones(): void {
    this.estado.set('cargando');
    this.mensajeError.set('');
    // subscribe: la petición sale al servidor y, cuando responde, se ejecuta "next" (bien) o "error" (mal)
    this.direccionService.listarMisDirecciones().subscribe({
      next: (direcciones) => {
        this.direcciones.set(direcciones);
        this.estado.set('cargada');
      },
      error: (respuesta: HttpErrorResponse) => {
        // Si la sesión ha caducado (401), el interceptor de autenticación ya lleva al login
        this.mensajeError.set(obtenerMensajeError(respuesta));
        this.puedeReintentar.set(respuesta.status !== ESTADO_SIN_PERMISOS);
        this.estado.set('error');
      },
    });
  }

  /**
   * HU-05: botón "Añadir dirección". Abre la ventana con el formulario.
   */
  anadirDireccion(): void {
    this.ocultarAviso();
    this.direccionEnEdicion.set(null);
    this.formularioAbierto.set(true);
  }

  /**
   * HU-05 y HU-08: la ventana avisa de que el cliente ha cancelado o la ha cerrado (X, Escape o Cancelar).
   */
  cerrarFormulario(): void {
    this.formularioAbierto.set(false);
    this.direccionEnEdicion.set(null);
  }

  /**
   * HU-05: la ventana avisa de que la dirección ya está guardada en el servidor.
   * Se cierra la ventana, la dirección aparece la primera de la lista (es la más reciente)
   * y se confirma con un aviso verde.
   *
   * @param direccion dirección recién guardada (ya con su id)
   */
  direccionAnadida(direccion: Direccion): void {
    this.formularioAbierto.set(false);
    if (this.estado() === 'cargada') {
      this.direcciones.update((lista) => [direccion, ...lista]);
    } else {
      // Si la lista no se había podido cargar, se vuelve a pedir entera
      this.cargarDirecciones();
    }
    this.avisar(`Dirección «${resumir(direccion)}» guardada correctamente.`, 'exito');
  }

  /**
   * HU-08: botón "Modificar" de una dirección. Abre la ventana del formulario con sus datos ya escritos.
   *
   * @param direccion dirección elegida en la lista
   */
  modificarDireccion(direccion: Direccion): void {
    this.ocultarAviso();
    this.direccionEnEdicion.set(direccion);
    this.formularioAbierto.set(true);
  }

  /**
   * HU-08: la ventana avisa de que la dirección ya está modificada en el servidor.
   * Se cierra la ventana, la tarjeta se actualiza en su sitio y se confirma con un aviso verde.
   *
   * @param direccion dirección con sus datos nuevos
   */
  direccionModificada(direccion: Direccion): void {
    this.cerrarFormulario();
    this.direcciones.update((lista) => lista.map((actual) => (actual.id === direccion.id ? direccion : actual)));
    this.avisar(`Dirección «${resumir(direccion)}» modificada correctamente.`, 'exito');
  }

  /**
   * HU-09: botón "Eliminar" de una dirección. No borra nada todavía: abre el diálogo de confirmación.
   *
   * @param direccion dirección elegida en la lista
   */
  eliminarDireccion(direccion: Direccion): void {
    this.ocultarAviso();
    this.direccionAEliminar.set(direccion);
  }

  /**
   * HU-09: el cliente ha confirmado en el diálogo. Se pide al backend que la borre; si va bien, desaparece
   * de la lista y se confirma con un aviso verde. Si no (por ejemplo, el 409 de una dirección que está en un
   * pedido pagado sin finalizar), se explica el motivo en rojo y la dirección sigue en la lista.
   */
  confirmarEliminacion(): void {
    const direccion = this.direccionAEliminar();
    if (direccion === null) {
      return;
    }
    this.eliminando.set(true);
    this.direccionService.eliminarDireccion(direccion.id).subscribe({
      next: () => {
        this.terminarEliminacion();
        this.direcciones.update((lista) => lista.filter((actual) => actual.id !== direccion.id));
        this.avisar(`Dirección «${resumir(direccion)}» eliminada correctamente.`, 'exito');
      },
      error: (respuesta: HttpErrorResponse) => {
        this.terminarEliminacion();
        this.avisar(respuesta.error?.mensaje ?? MENSAJE_NO_ELIMINADA, 'error');
      },
    });
  }

  /**
   * HU-09: el cliente ha pulsado "Cancelar" (o la ✕, o Escape) en el diálogo: no se borra nada.
   */
  cancelarEliminacion(): void {
    this.direccionAEliminar.set(null);
  }

  /**
   * HU-09: texto del diálogo de confirmación, con la dirección que se va a borrar.
   *
   * @param direccion dirección que se va a eliminar
   * @returns la pregunta del diálogo
   */
  protected preguntaEliminar(direccion: Direccion): string {
    return (
      `¿Seguro que quieres eliminar la dirección «${resumir(direccion)}»? ` +
      'Ya no podrás elegirla en tus pedidos.'
    );
  }

  /**
   * Cierra el diálogo de eliminar cuando el backend ya ha respondido (bien o mal).
   */
  private terminarEliminacion(): void {
    this.eliminando.set(false);
    this.direccionAEliminar.set(null);
  }

  /**
   * Cierra el aviso de arriba (botón ✕).
   */
  ocultarAviso(): void {
    this.aviso.set('');
  }

  /**
   * Muestra un aviso arriba de la lista.
   *
   * @param texto mensaje que se enseña
   * @param tipo  'info' (azul), 'exito' (verde) o 'error' (rojo)
   */
  private avisar(texto: string, tipo: TipoAviso): void {
    this.tipoAviso.set(tipo);
    this.aviso.set(texto);
  }

  /**
   * Texto corto de una dirección para los nombres accesibles de sus botones: así un lector de pantalla
   * dice "Modificar la dirección Calle Toledo, 12" y no solo "Modificar".
   *
   * @param direccion dirección de la lista
   * @returns calle y número
   */
  protected resumen(direccion: Direccion): string {
    return resumir(direccion);
  }
}

/**
 * @param direccion dirección de la lista
 * @returns calle y número ("Calle Toledo, 12")
 */
function resumir(direccion: Direccion): string {
  return `${direccion.calle}, ${direccion.numero}`;
}

/**
 * Traduce el error de la API a un mensaje comprensible para el cliente.
 *
 * @param respuesta error HTTP recibido
 * @returns el mensaje que se muestra en la página
 */
function obtenerMensajeError(respuesta: HttpErrorResponse): string {
  if (respuesta.status === ESTADO_SIN_CONEXION) {
    return MENSAJE_SIN_CONEXION;
  }
  if (respuesta.status === ESTADO_SIN_PERMISOS) {
    return MENSAJE_SIN_PERMISOS;
  }
  return MENSAJE_ERROR;
}
