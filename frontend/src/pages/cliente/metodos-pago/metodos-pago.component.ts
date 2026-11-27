import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { DialogoConfirmacionComponent } from '../../../components/dialogo-confirmacion/dialogo-confirmacion.component';
import { FormularioMetodoPagoComponent } from '../../formulario-metodo-pago/formulario-metodo-pago.component';
import { MetodoPagoService, iconoDeCategoria, urlDelLogo } from '../../../services/identidad/metodo-pago.service';
import { MetodoPago } from '../../../types/metodo-pago';

/** Situación de la lista: mientras llega del servidor, ya cargada o con un error. */
type EstadoCarga = 'cargando' | 'cargada' | 'error';

// Códigos HTTP que se tratan de forma especial (0 = el navegador no ha podido hablar con el servidor)
const ESTADO_SIN_CONEXION = 0;
const ESTADO_SIN_PERMISOS = 403;
const MENSAJE_SIN_CONEXION = 'No se ha podido conectar con el servidor. Inténtalo de nuevo más tarde.';
const MENSAJE_SIN_PERMISOS = 'Solo los clientes pueden guardar métodos de pago.';
const MENSAJE_ERROR = 'No se han podido cargar tus métodos de pago. Inténtalo de nuevo.';
const MENSAJE_NO_ELIMINADO = 'No se ha podido eliminar el método de pago. Inténtalo de nuevo.';

/** Color del aviso de arriba: informativo (azul), de confirmación (verde) o de error (rojo). */
type TipoAviso = 'info' | 'exito' | 'error';

/**
 * HU-10: página "Mis métodos de pago". El cliente consulta los métodos de pago guardados en su cuenta,
 * cada uno con el logo de su tipo y sus datos ocultos, y desde aquí accede a añadir (HU-11),
 * modificar (HU-13) y eliminar (HU-14). Ruta: /perfil/metodos-pago (solo CLIENTE).
 * HU-11: "Añadir método de pago" abre el formulario en una ventana emergente (FormularioMetodoPagoComponent),
 * igual que "Añadir dirección" en "Mis direcciones".
 * HU-13: "Modificar" abre esa misma ventana con el método elegido (su tipo no se puede cambiar).
 * HU-14: "Eliminar" pide confirmación (DialogoConfirmacionComponent) antes de borrarlo.
 *
 * Funciona igual que "Mis direcciones" (HU-04): la lógica está aquí y el aspecto en el .html y el .scss.
 */
@Component({
  selector: 'app-metodos-pago',
  imports: [RouterLink, FormularioMetodoPagoComponent, DialogoConfirmacionComponent],
  templateUrl: './metodos-pago.component.html',
  styleUrl: './metodos-pago.component.scss',
})
export class MetodosPagoComponent implements OnInit {
  // Servicio que hace la llamada GET /api/metodos-pago
  private readonly metodoPagoService = inject(MetodoPagoService);

  /** Métodos recibidos del servidor (vacía hasta que llegan). */
  protected readonly metodos = signal<MetodoPago[]>([]);
  /** Qué parte de la página se muestra: huecos de carga, la lista (o el mensaje de vacía) o el error. */
  protected readonly estado = signal<EstadoCarga>('cargando');
  protected readonly mensajeError = signal('');
  /** Sin permisos (403) no tiene sentido ofrecer "Reintentar": volvería a fallar. */
  protected readonly puedeReintentar = signal(true);
  /** Aviso de arriba ('' = no se muestra): "Método de pago … guardado / modificado / eliminado…" o un error. */
  protected readonly aviso = signal('');
  protected readonly tipoAviso = signal<TipoAviso>('info');
  /** HU-11 y HU-13: true mientras la ventana del formulario está abierta. */
  protected readonly formularioAbierto = signal(false);
  /** HU-13: método que se está modificando en la ventana (null = la ventana es "Añadir método de pago"). */
  protected readonly metodoEnEdicion = signal<MetodoPago | null>(null);
  /** HU-14: método que se va a eliminar; mientras no es null se ve el diálogo "¿Eliminar…?". */
  protected readonly metodoAEliminar = signal<MetodoPago | null>(null);
  /** HU-14: true mientras se espera al backend tras confirmar (el botón del diálogo se desactiva). */
  protected readonly eliminando = signal(false);
  /**
   * Logos que no se han podido cargar (porque su imagen todavía no está en el servidor).
   * Se guarda la ruta del logo: si falla el de Visa, falla para todas las Visa.
   */
  protected readonly logosNoDisponibles = signal<ReadonlySet<string>>(new Set());
  /** Texto del contador ("1 método de pago" / "7 métodos de pago"). */
  protected readonly textoContador = computed(() => {
    const total = this.metodos().length;
    return `${total} ${total === 1 ? 'método' : 'métodos'} de pago`;
  });

  /**
   * Angular lo llama una vez al mostrar la página: es el momento de pedir los datos.
   */
  ngOnInit(): void {
    this.cargarMetodosPago();
  }

  /**
   * Pide al backend los métodos de pago del cliente de la sesión y actualiza el estado de la página.
   * También lo usa el botón "Reintentar" cuando la carga falla.
   */
  cargarMetodosPago(): void {
    this.estado.set('cargando');
    this.mensajeError.set('');
    this.metodoPagoService.listarMisMetodosPago().subscribe({
      next: (metodos) => {
        this.metodos.set(metodos);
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
   * Indica si se puede enseñar el logo de un método: tiene logo y su imagen no ha fallado.
   *
   * @param metodo método de la lista
   * @returns true para enseñar la imagen; false para enseñar el icono de su familia
   */
  protected tieneLogo(metodo: MetodoPago): boolean {
    return metodo.logo !== null && !this.logosNoDisponibles().has(metodo.logo);
  }

  /**
   * Dirección completa de la imagen del logo (el backend guarda solo la ruta).
   *
   * @param metodo método de la lista (con logo)
   * @returns por ejemplo "https://localhost:8081/imagenes/metodos-pago/visa.svg"
   */
  protected urlLogo(metodo: MetodoPago): string {
    return urlDelLogo(metodo.logo ?? '');
  }

  /**
   * La imagen del logo no ha cargado (evento "error" de la etiqueta img): a partir de ahora se enseña el icono.
   * Así nunca se ve una imagen rota mientras falte el archivo de algún logo.
   *
   * @param metodo método cuyo logo ha fallado
   */
  protected logoNoDisponible(metodo: MetodoPago): void {
    const logo = metodo.logo;
    if (logo !== null) {
      this.logosNoDisponibles.update((rutas) => new Set(rutas).add(logo));
    }
  }

  /**
   * Icono genérico que sustituye al logo según la familia del método.
   *
   * @param metodo método de la lista
   * @returns nombre del icono de Material Symbols
   */
  protected iconoDe(metodo: MetodoPago): string {
    return iconoDeCategoria(metodo.categoria);
  }

  /**
   * Texto corto de un método ("Visa •••• 4242") para los avisos y los nombres accesibles de sus botones.
   *
   * @param metodo método de la lista
   * @returns tipo y detalle oculto
   */
  protected resumen(metodo: MetodoPago): string {
    return resumir(metodo);
  }

  /**
   * HU-11: botón "Añadir método de pago". Abre la ventana con el formulario.
   */
  anadirMetodoPago(): void {
    this.ocultarAviso();
    this.metodoEnEdicion.set(null);
    this.formularioAbierto.set(true);
  }

  /**
   * HU-11 y HU-13: la ventana avisa de que el cliente ha cancelado o la ha cerrado (X, Escape o Cancelar).
   */
  cerrarFormulario(): void {
    this.formularioAbierto.set(false);
    this.metodoEnEdicion.set(null);
  }

  /**
   * HU-11: la ventana avisa de que el método ya está guardado en el servidor.
   * Se cierra la ventana, el método aparece el primero de la lista (es el más reciente)
   * y se confirma con un aviso verde (condición "el sistema confirma que se ha añadido correctamente").
   *
   * @param metodo método recién guardado (con su id y los datos ya ocultos)
   */
  metodoPagoAnadido(metodo: MetodoPago): void {
    this.formularioAbierto.set(false);
    if (this.estado() === 'cargada') {
      this.metodos.update((lista) => [metodo, ...lista]);
    } else {
      // Si la lista no se había podido cargar, se vuelve a pedir entera
      this.cargarMetodosPago();
    }
    this.avisar(`Método de pago «${resumir(metodo)}» guardado correctamente.`, 'exito');
  }

  /**
   * HU-13: botón "Modificar" de un método. Abre la ventana del formulario con ese método
   * (su tipo ya elegido y los datos que se pueden enseñar ya escritos).
   *
   * @param metodo método elegido en la lista
   */
  modificarMetodoPago(metodo: MetodoPago): void {
    this.ocultarAviso();
    this.metodoEnEdicion.set(metodo);
    this.formularioAbierto.set(true);
  }

  /**
   * HU-13: la ventana avisa de que el método ya está modificado en el servidor
   * (condición "el sistema guarda los cambios y confirma la actualización").
   * Se cierra la ventana, la tarjeta se actualiza en su sitio y se confirma con un aviso verde.
   *
   * @param metodo método con sus datos nuevos (ya ocultos)
   */
  metodoPagoModificado(metodo: MetodoPago): void {
    this.cerrarFormulario();
    this.metodos.update((lista) => lista.map((actual) => (actual.id === metodo.id ? metodo : actual)));
    this.avisar(`Método de pago «${resumir(metodo)}» modificado correctamente.`, 'exito');
  }

  /**
   * HU-14: botón "Eliminar" de un método. No borra nada todavía: abre el diálogo de confirmación
   * (condición "el sistema solicita confirmación antes de eliminarlo").
   *
   * @param metodo método elegido en la lista
   */
  eliminarMetodoPago(metodo: MetodoPago): void {
    this.ocultarAviso();
    this.metodoAEliminar.set(metodo);
  }

  /**
   * HU-14: el cliente ha confirmado en el diálogo. Se pide al backend que lo borre; si va bien, desaparece
   * de la lista y se confirma con un aviso verde (y ya no se puede elegir al pagar, porque la compra lee los
   * métodos guardados). Si no, se explica el motivo en rojo y el método sigue en la lista.
   */
  confirmarEliminacion(): void {
    const metodo = this.metodoAEliminar();
    if (metodo === null) {
      return;
    }
    this.eliminando.set(true);
    this.metodoPagoService.eliminarMetodoPago(metodo.id).subscribe({
      next: () => {
        this.terminarEliminacion();
        this.metodos.update((lista) => lista.filter((actual) => actual.id !== metodo.id));
        this.avisar(`Método de pago «${resumir(metodo)}» eliminado correctamente.`, 'exito');
      },
      error: (respuesta: HttpErrorResponse) => {
        this.terminarEliminacion();
        this.avisar(respuesta.error?.mensaje ?? MENSAJE_NO_ELIMINADO, 'error');
      },
    });
  }

  /**
   * HU-14: el cliente ha pulsado "Cancelar" (o la ✕, o Escape) en el diálogo: no se borra nada.
   */
  cancelarEliminacion(): void {
    this.metodoAEliminar.set(null);
  }

  /**
   * HU-14: texto del diálogo de confirmación, con el método que se va a borrar.
   *
   * @param metodo método que se va a eliminar
   * @returns la pregunta del diálogo
   */
  protected preguntaEliminar(metodo: MetodoPago): string {
    return (
      `¿Seguro que quieres eliminar el método de pago «${resumir(metodo)}»? ` +
      'Ya no podrás elegirlo al pagar tus pedidos.'
    );
  }

  /**
   * Cierra el diálogo de eliminar cuando el backend ya ha respondido (bien o mal).
   */
  private terminarEliminacion(): void {
    this.eliminando.set(false);
    this.metodoAEliminar.set(null);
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
}

/**
 * @param metodo método de la lista
 * @returns tipo y, si lo tiene, su detalle oculto ("Visa •••• 4242" o "Google Pay l•••@example.org")
 */
function resumir(metodo: MetodoPago): string {
  return metodo.detalle ? `${metodo.tipo} ${metodo.detalle}` : metodo.tipo;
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
