import { Injectable, inject, signal } from '@angular/core';
import { Observable, map, switchMap, tap } from 'rxjs';

import { ListaProductos } from '../../types/lista-productos';
import { ListaProductosService } from './lista-productos.service';

export interface ResultadoFavorito {
  lista: ListaProductos;
  anadido: boolean;
}

/**
 * Mantiene el estado de la lista de Favoritos para que el catálogo y el detalle
 * de producto puedan mostrar el corazón relleno y alternar el producto.
 */
@Injectable({
  providedIn: 'root',
})
export class FavoritosService {
  private readonly listaService = inject(ListaProductosService);
  private readonly lista = signal<ListaProductos | null>(null);

  readonly favoritos = this.lista.asReadonly();

  cargar(): Observable<ListaProductos> {
    return this.listaService.obtenerFavoritos().pipe(
      tap((lista) => this.lista.set(lista)),
    );
  }

  estaEnFavoritos(productoId: string): boolean {
    return this.lista()?.productosId.includes(productoId) ?? false;
  }

  alternar(productoId: string): Observable<ResultadoFavorito> {
    const lista = this.lista();

    if (!lista) {
      return this.cargar().pipe(switchMap(() => this.alternar(productoId)));
    }

    const estabaEnFavoritos = lista.productosId.includes(productoId);
    const peticion = estabaEnFavoritos
      ? this.listaService.eliminarProducto(lista.id, productoId)
      : this.listaService.anadirProducto(lista.id, productoId);

    return peticion.pipe(
      tap((actualizada) => this.lista.set(actualizada)),
      map((actualizada) => ({
        lista: actualizada,
        anadido: !estabaEnFavoritos,
      })),
    );
  }
}
