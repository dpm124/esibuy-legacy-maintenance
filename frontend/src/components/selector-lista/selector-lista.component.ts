import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, inject, input, output, signal } from '@angular/core';

import { ListaProductosService } from '../../services/tienda/lista-productos.service';
import { NotificacionService } from '../../services/comunes/notificacion.service';
import { ListaProductos } from '../../types/lista-productos';
import { VentanaModalComponent } from '../ventana-modal/ventana-modal.component';

/**
 * Ventana para guardar un producto del catálogo en una de las listas del cliente.
 * Muestra todas sus listas (incluida Favoritos) y permite añadirlo o quitarlo.
 */
@Component({
  selector: 'app-selector-lista',
  imports: [VentanaModalComponent],
  templateUrl: './selector-lista.component.html',
  styleUrl: './selector-lista.component.scss',
})
export class SelectorListaComponent implements OnInit {
  private readonly listaService = inject(ListaProductosService);
  private readonly notificacionService = inject(NotificacionService);

  readonly producto = input.required<{ id: string; nombre: string }>();
  readonly cerrar = output<void>();

  protected readonly listas = signal<ListaProductos[]>([]);
  protected readonly cargando = signal(true);
  protected readonly mensajeError = signal<string | null>(null);
  protected readonly guardando = signal<string | null>(null);

  ngOnInit(): void {
    this.cargarListas();
  }

  protected cargarListas(): void {
    this.cargando.set(true);
    this.mensajeError.set(null);

    this.listaService.obtenerListas().subscribe({
      next: (listas) => {
        this.listas.set(listas);
        this.cargando.set(false);
      },
      error: (error: HttpErrorResponse) => {
        this.mensajeError.set(this.obtenerMensajeError(error, 'cargar'));
        this.cargando.set(false);
      },
    });
  }

  protected yaIncluida(lista: ListaProductos): boolean {
    return lista.productosId.includes(this.producto().id);
  }

  protected alternar(lista: ListaProductos): void {
    if (this.guardando()) {
      return;
    }

    const estabaIncluida = this.yaIncluida(lista);
    this.guardando.set(lista.id);

    const peticion = estabaIncluida
      ? this.listaService.eliminarProducto(lista.id, this.producto().id)
      : this.listaService.anadirProducto(lista.id, this.producto().id);

    peticion.subscribe({
      next: (listaActualizada) => {
        this.listas.update((listas) =>
          listas.map((item) => (item.id === listaActualizada.id ? listaActualizada : item)),
        );
        this.guardando.set(null);
        this.notificacionService.mostrar(
          estabaIncluida
            ? `«${this.producto().nombre}» se ha quitado de la lista «${listaActualizada.nombre}».`
            : `«${this.producto().nombre}» se ha añadido a la lista «${listaActualizada.nombre}».`,
        );
      },
      error: (error: HttpErrorResponse) => {
        this.guardando.set(null);
        this.notificacionService.mostrar(this.obtenerMensajeError(error, 'anadir'), 'error');
      },
    });
  }

  private obtenerMensajeError(error: HttpErrorResponse, contexto: 'cargar' | 'anadir'): string {
    if (error.status === 0) {
      return 'No se pudo conectar con ESIBuy. Comprueba que el servidor esté disponible.';
    }

    if (error.status === 401) {
      return 'Tu sesión ha caducado. Vuelve a iniciar sesión.';
    }

    if (error.status === 403) {
      return contexto === 'cargar'
        ? 'No tienes permisos para consultar tus listas.'
        : 'No tienes permisos para modificar esta lista.';
    }

    if (error.status === 404) {
      return (
        error.error?.mensaje ??
        (contexto === 'cargar' ? 'No se han encontrado tus listas.' : 'La lista o el producto ya no existe.')
      );
    }

    return (
      error.error?.mensaje ??
      (contexto === 'cargar'
        ? 'No se han podido cargar tus listas. Inténtalo de nuevo.'
        : 'No se ha podido añadir el producto. Inténtalo de nuevo.')
    );
  }
}
