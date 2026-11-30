import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { Observable, tap } from 'rxjs';
import { URL_API } from '../comunes/api.config';

export interface LineaCesta {
  productoId: string;
  nombre: string;
  imagen: string | null;
  precioUnitario: number;
  descuentoAplicado: number;
  cantidad: number;
  stockDisponible: number;
  bloqueadoPorPremium: boolean;
  subtotal: number;
}

export interface CestaTienda {
  pedidoId: string;
  vendedorId: string;
  nombreTienda: string;
  lineas: LineaCesta[];
  total: number;
  numeroArticulos: number;
}

export interface CestaRespuesta {
  tiendas: CestaTienda[];
  numeroArticulos: number;
}

@Injectable({
  providedIn: 'root'
})
export class CestaService {

  private readonly URL_CESTA = `${URL_API}/cesta`;
  private readonly URL_LINEAS = `${this.URL_CESTA}/lineas`;

  private readonly http = inject(HttpClient);

  // Contador compartido de la cesta
  private readonly numeroArticulosSignal = signal(0);

  readonly numeroArticulos = this.numeroArticulosSignal.asReadonly();

  obtenerCesta(): Observable<CestaRespuesta> {
    return this.http.get<CestaRespuesta>(this.URL_CESTA).pipe(
      tap((cesta) => this.numeroArticulosSignal.set(cesta.numeroArticulos))
    );
  }

  // Tras pagar o cancelar un pedido, el contador se vuelve a leer del servidor porque quedan otras tiendas
  actualizarContador(): void {
    this.obtenerCesta().subscribe({
      error: () => this.numeroArticulosSignal.set(0),
    });
  }

  anadirProducto(productoId: string, cantidad = 1): Observable<CestaRespuesta> {
    return this.http.post<CestaRespuesta>(this.URL_LINEAS, { productoId, cantidad }).pipe(
      tap((cesta) => this.numeroArticulosSignal.set(cesta.numeroArticulos))
    );
  }

  modificarCantidad(productoId: string, cantidad: number): Observable<CestaRespuesta> {
    return this.http.put<CestaRespuesta>(`${this.URL_LINEAS}/${productoId}`, { cantidad }).pipe(
      tap((cesta) => this.numeroArticulosSignal.set(cesta.numeroArticulos))
    );
  }

  eliminarProducto(productoId: string): Observable<CestaRespuesta> {
    return this.http.delete<CestaRespuesta>(`${this.URL_LINEAS}/${productoId}`).pipe(
      tap((cesta) => this.numeroArticulosSignal.set(cesta.numeroArticulos))
    );
  }
}