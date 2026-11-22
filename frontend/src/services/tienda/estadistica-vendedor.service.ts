import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { EstadisticaProducto } from '../../types/estadistica-producto';
import { URL_API } from '../comunes/api.config';

export const URL_PRODUCTOS_MAS_VENDIDOS =
  `${URL_API}/vendedor/estadisticas/productos/mas-vendidos`;
export const URL_PRODUCTOS_MENOS_VENDIDOS =
  `${URL_API}/vendedor/estadisticas/productos/menos-vendidos`;

/** Consulta los rankings de productos de la tienda del vendedor autenticado. */
@Injectable({
  providedIn: 'root',
})
export class EstadisticaVendedorService {
  private readonly http = inject(HttpClient);

  obtenerMasVendidos(): Observable<EstadisticaProducto[]> {
    return this.http.get<EstadisticaProducto[]>(URL_PRODUCTOS_MAS_VENDIDOS);
  }

  obtenerMenosVendidos(): Observable<EstadisticaProducto[]> {
    return this.http.get<EstadisticaProducto[]>(URL_PRODUCTOS_MENOS_VENDIDOS);
  }
}
