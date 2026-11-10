
import { CurrencyPipe, DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import {
  Component,
  DestroyRef,
  ElementRef,
  Injector,
  OnInit,
  afterNextRender,
  computed,
  inject,
  signal,
  viewChild,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';

import { DialogoConfirmacionComponent } from '../../components/dialogo-confirmacion/dialogo-confirmacion.component';
import { EnlaceVolverComponent } from '../../components/enlace-volver/enlace-volver.component';

import { ListaProductos } from '../../types/lista-productos';
import { ListaProductosService } from '../../services/tienda/lista-productos.service';
import { ProductoDetalle, ProductoService } from '../../services/tienda/producto';
import { CestaService } from '../../services/tienda/cesta.service';
import { NotificacionService } from '../../services/comunes/notificacion.service';
import { ValoracionService } from '../../services/tienda/valoracion.service';
import { ValoracionProducto } from '../../types/valoracion';
import { mensajeErrorCesta } from '../../utils/error-cesta';

type ProductoGuardado =
  | { estado: 'cargando' }
  | { estado: 'disponible'; producto: ProductoDetalle }
  | { estado: 'no-disponible' }
  | { estado: 'error' };

type ValoracionGuardada =
  | { estado: 'cargando' }
  | { estado: 'disponible'; datos: ValoracionProducto }
  | { estado: 'error' };

@Component({
  selector: 'app-mis-listas',
  imports: [CurrencyPipe, DecimalPipe, RouterLink, DialogoConfirmacionComponent, EnlaceVolverComponent],
  templateUrl: './mis-listas.html',
  styleUrl: './mis-listas.scss',
})
export class MisListas implements OnInit {

  private readonly listaService = inject(ListaProductosService);
  private readonly productoService = inject(ProductoService);
  private readonly cestaService = inject(CestaService);
  private readonly valoracionService = inject(ValoracionService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly listas = signal<ListaProductos[]>([]);
  protected readonly listaSeleccionada = signal<ListaProductos | null>(null);
  protected readonly productosGuardados = signal<Record<string, ProductoGuardado>>({});
  protected readonly valoraciones = signal<Record<string, ValoracionGuardada>>({});
  protected readonly productosAnadiendo = signal<Set<string>>(new Set());

  protected readonly cargando = signal(true);
  protected readonly mensajeError = signal<string | null>(null);

  protected readonly mostrarFormulario = signal(false);
  protected readonly nuevoNombre = signal('');
  protected readonly mensajeFormulario = signal<string | null>(null);

  // HU-30: lista pendiente de confirmar su eliminación
  protected readonly listaAEliminar = signal<ListaProductos | null>(null);
  protected readonly eliminando = signal(false);

  // Ventana para cambiar el nombre de una lista personalizada
  protected readonly listaARenombrar = signal<ListaProductos | null>(null);
  protected readonly nombreRenombrar = signal('');
  protected readonly renombrando = signal(false);
  private readonly errorServidorRenombrar = signal<string | null>(null);
  protected readonly LONGITUD_MAXIMA_NOMBRE = 60;

  private readonly campoRenombrar = viewChild<ElementRef<HTMLInputElement>>('campoRenombrar');

  /** Error que impide guardar el nuevo nombre (se valida mientras se escribe). */
  protected readonly errorRenombrar = computed(() => {
    const lista = this.listaARenombrar();
    const nombre = this.nombreRenombrar().trim();

    if (this.errorServidorRenombrar()) {
      return this.errorServidorRenombrar();
    }

    if (!nombre) {
      return 'Introduce un nombre para la lista.';
    }

    const repetido = this.listas().some(otra =>
      otra.id !== lista?.id && otra.nombre.trim().toLowerCase() === nombre.toLowerCase()
    );

    return repetido ? 'Ya tienes otra lista con ese nombre.' : null;
  });

  /** El nombre escrito es el mismo que ya tiene la lista. */
  protected readonly nombreSinCambios = computed(() =>
    this.nombreRenombrar().trim() === this.listaARenombrar()?.nombre
  );

  protected readonly puedeGuardarNombre = computed(() =>
    !this.renombrando() && !this.errorRenombrar() && !this.nombreSinCambios()
  );

  private readonly notificacionService = inject(NotificacionService);
  private readonly injector = inject(Injector);

  ngOnInit(): void {
    this.cargarListas();
  }

  // Cargar todas las listas del cliente
  protected cargarListas(): void {
    this.cargando.set(true);
    this.mensajeError.set(null);

    this.listaService.obtenerListas().subscribe({
      next: (listas) => {
        this.listas.set(listas);
        this.cargando.set(false);
      },
      error: (error: HttpErrorResponse) => {
        this.mensajeError.set(this.obtenerMensajeError(error));
        this.cargando.set(false);
      }
    });
  }

  // Abrir una lista para consultar sus productos
  protected seleccionarLista(lista: ListaProductos): void {
    this.listaSeleccionada.set(lista);
    this.mensajeFormulario.set(null);
    for (const id of lista.productosId) {
      this.cargarProducto(id);
    }
  }

  protected nombreProducto(productoId: string): string {
    const resultado = this.productosGuardados()[productoId];
    return resultado?.estado === 'disponible' ? resultado.producto.nombre : productoId;
  }

  protected cargarProducto(id: string): void {
    if (this.productosGuardados()[id]?.estado === 'cargando') {
      return;
    }
    this.productosGuardados.update(productos => ({ ...productos, [id]: { estado: 'cargando' } }));
    this.productoService.obtenerDetalleCatalogo(id).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: producto => {
        this.productosGuardados.update(productos => ({
          ...productos, [id]: { estado: 'disponible', producto }
        }));
        this.cargarValoracion(id);
      },
      error: (error: HttpErrorResponse) => {
        this.productosGuardados.update(productos => ({
          ...productos, [id]: { estado: error.status === 404 ? 'no-disponible' : 'error' }
        }));
      }
    });
  }

  protected cargarValoracion(id: string): void {
    this.valoraciones.update(valoraciones => ({ ...valoraciones, [id]: { estado: 'cargando' } }));
    this.valoracionService.consultarValoracion(id).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: datos => this.valoraciones.update(valoraciones => ({
        ...valoraciones, [id]: { estado: 'disponible', datos }
      })),
      error: () => this.valoraciones.update(valoraciones => ({
        ...valoraciones, [id]: { estado: 'error' }
      }))
    });
  }

  protected anadirACesta(producto: ProductoDetalle): void {
    if (producto.requierePremium || this.productosAnadiendo().has(producto.id)) {
      return;
    }
    this.productosAnadiendo.update(ids => new Set(ids).add(producto.id));
    this.cestaService.anadirProducto(producto.id).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: () => {
        this.finalizarAnadir(producto.id);
        this.notificacionService.mostrar(`«${producto.nombre}» se ha añadido a tu cesta.`);
      },
      error: (error: HttpErrorResponse) => {
        this.finalizarAnadir(producto.id);
        this.notificacionService.mostrar(mensajeErrorCesta(error, producto.nombre), 'error');
      }
    });
  }

  private finalizarAnadir(id: string): void {
    this.productosAnadiendo.update(ids => {
      const actualizados = new Set(ids);
      actualizados.delete(id);
      return actualizados;
    });
  }

  // Volver a la vista de todas las listas
  protected volverAListas(): void {
    this.listaSeleccionada.set(null);
  }

  // Mostrar u ocultar el formulario de creación
  protected abrirFormulario(): void {
    this.nuevoNombre.set('');
    this.mensajeFormulario.set(null);
    this.mostrarFormulario.set(true);
  }

  /**
   * Clic en el fondo oscuro de una ventana: la cierra. Los clics dentro de la ventana no la cierran
   * ni se propagan fuera de ella (como antes). Con el teclado se cierra con Escape o con la X.
   */
  protected pulsarFondo(evento: Event, ventana: 'crear' | 'renombrar'): void {
    if (evento.target !== evento.currentTarget) {
      evento.stopPropagation();
      return;
    }
    if (ventana === 'crear') {
      this.cerrarFormulario();
    } else {
      this.cerrarRenombrar();
    }
  }

  protected cerrarFormulario(): void {
    this.mostrarFormulario.set(false);
    this.mensajeFormulario.set(null);
  }

  // Crear una lista personalizada
  protected crearLista(): void {
    const nombre = this.nuevoNombre().trim();

    if (!nombre) {
      this.mensajeFormulario.set('Introduce un nombre para la lista.');
      return;
    }

    this.listaService.crearLista(nombre).subscribe({
      next: (lista) => {
        this.listas.update(listas => [...listas, lista]);
        this.cerrarFormulario();

        this.notificacionService.mostrar(`Se ha creado la lista «${lista.nombre}».`);
      },
      error: (error: HttpErrorResponse) => {
        const mensaje = this.obtenerMensajeError(error);
        this.mensajeFormulario.set(mensaje);
        this.notificacionService.mostrar(mensaje, 'error');
      }
    });
  }

  // Abrir la ventana para cambiar el nombre de una lista personalizada
  protected renombrarLista(lista: ListaProductos): void {
    if (lista.esFavoritos) {
      return;
    }

    this.listaARenombrar.set(lista);
    this.nombreRenombrar.set(lista.nombre);
    this.errorServidorRenombrar.set(null);

    // Al abrirse, el campo recibe el foco con el nombre seleccionado para escribir directamente
    afterNextRender(() => this.campoRenombrar()?.nativeElement.select(), { injector: this.injector });
  }

  protected escribirNombreRenombrar(valor: string): void {
    this.nombreRenombrar.set(valor);
    this.errorServidorRenombrar.set(null);
  }

  protected cerrarRenombrar(): void {
    if (this.renombrando()) {
      return;
    }

    this.listaARenombrar.set(null);
  }

  // Guardar el nuevo nombre de la lista
  protected guardarNombre(): void {
    const lista = this.listaARenombrar();

    if (!lista || !this.puedeGuardarNombre()) {
      return;
    }

    const nuevoNombre = this.nombreRenombrar().trim();
    this.renombrando.set(true);

    this.listaService.renombrarLista(lista.id, nuevoNombre).subscribe({
      next: (listaActualizada) => {
        this.listas.update(listas =>
          listas.map(item => item.id === listaActualizada.id ? listaActualizada : item)
        );

        if (this.listaSeleccionada()?.id === listaActualizada.id) {
          this.listaSeleccionada.set(listaActualizada);
        }

        this.renombrando.set(false);
        this.listaARenombrar.set(null);
        this.notificacionService.mostrar(
          `La lista «${lista.nombre}» ahora se llama «${listaActualizada.nombre}».`
        );
      },
      error: (error: HttpErrorResponse) => {
        const mensaje = this.obtenerMensajeError(error);
        this.renombrando.set(false);
        this.errorServidorRenombrar.set(mensaje);
        this.notificacionService.mostrar(mensaje, 'error');
      }
    });
  }

  // Quitar un producto de la lista seleccionada
  protected quitarProducto(productoId: string): void {
    const lista = this.listaSeleccionada();

    if (!lista) {
      return;
    }

    this.listaService.eliminarProducto(lista.id, productoId).subscribe({
      next: (listaActualizada) => {
        this.actualizarLista(listaActualizada);
        this.notificacionService.mostrar(
          `«${this.nombreProducto(productoId)}» se ha quitado de la lista «${listaActualizada.nombre}».`
        );
      },
      error: (error: HttpErrorResponse) => {
        this.notificacionService.mostrar(this.obtenerMensajeError(error), 'error');
      }
    });
  }

  // HU-30: abrir la confirmación para eliminar una lista personalizada
  protected pedirConfirmacionEliminar(lista: ListaProductos): void {
    if (lista.esFavoritos) {
      return;
    }

    this.listaAEliminar.set(lista);
  }

  protected cancelarEliminar(): void {
    if (this.eliminando()) {
      return;
    }

    this.listaAEliminar.set(null);
  }

  // HU-30: eliminar la lista tras confirmar (los productos no se tocan)
  protected eliminarLista(): void {
    const lista = this.listaAEliminar();

    if (!lista || this.eliminando()) {
      return;
    }

    this.eliminando.set(true);

    this.listaService.eliminarLista(lista.id).subscribe({
      next: () => {
        this.listas.update(listas => listas.filter(item => item.id !== lista.id));

        if (this.listaSeleccionada()?.id === lista.id) {
          this.listaSeleccionada.set(null);
        }

        this.eliminando.set(false);
        this.listaAEliminar.set(null);
        this.notificacionService.mostrar(`Se ha eliminado la lista «${lista.nombre}».`);
      },
      error: (error: HttpErrorResponse) => {
        this.eliminando.set(false);
        this.listaAEliminar.set(null);
        this.notificacionService.mostrar(this.obtenerMensajeError(error), 'error');
      }
    });
  }

  private actualizarLista(listaActualizada: ListaProductos): void {
    this.listas.update(listas =>
      listas.map(lista => lista.id === listaActualizada.id ? listaActualizada : lista)
    );

    this.listaSeleccionada.set(listaActualizada);
  }

  private obtenerMensajeError(error: HttpErrorResponse): string {
    if (error.status === 0) {
      return 'No se pudo conectar con ESIBuy. Comprueba que el servidor esté disponible.';
    }

    if (error.status === 401) {
      return 'Tu sesión ha caducado. Vuelve a iniciar sesión.';
    }

    if (error.status === 403) {
      return 'No tienes permisos para gestionar estas listas.';
    }

    if (error.status === 404) {
      return error.error?.mensaje ?? 'La lista ya no existe.';
    }

    if (error.status === 409) {
      return error.error?.mensaje ?? 'No se ha podido realizar la operación.';
    }

    return error.error?.mensaje ?? 'Ha ocurrido un error. Inténtalo de nuevo.';
  }
}
