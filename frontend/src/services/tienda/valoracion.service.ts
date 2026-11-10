import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ValoracionProducto, ValoracionPublicada } from '../../types/valoracion';
import { URL_API } from '../comunes/api.config';

/** Dirección de las valoraciones de un producto del catálogo (HU-19). */
export function urlValoracion(idProducto: string): string {
  return `${URL_API}/productos/catalogo/${encodeURIComponent(idProducto)}/valoracion`;
}

@Injectable({ providedIn: 'root' })
export class ValoracionService {
  // El cliente se identifica por el token de su sesión (lo añade el interceptor de autenticación)
  private readonly http = inject(HttpClient);

  /** Media, número de valoraciones y si el cliente puede valorar el producto. */
  consultarValoracion(idProducto: string): Observable<ValoracionProducto> {
    return this.http.get<ValoracionProducto>(urlValoracion(idProducto));
  }

  /** Publica la valoración del cliente (1 a 5 estrellas); no se puede modificar después. */
  valorarProducto(idProducto: string, puntuacion: number): Observable<ValoracionPublicada> {
    return this.http.post<ValoracionPublicada>(urlValoracion(idProducto), { puntuacion });
  }
}
