import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { EstadisticaProducto } from '../../types/estadistica-producto';
import { ProductoValorado } from '../../types/valoracion-vendedor';
import { VendedorValorado } from '../../types/vendedor-valorado';
import { URL_API } from '../comunes/api.config';

export const URL_PRODUCTOS_MAS_VENDIDOS_GLOBAL =
  `${URL_API}/admin/estadisticas/productos/mas-vendidos`;
export const URL_PRODUCTOS_MEJOR_VALORADOS_GLOBAL =
  `${URL_API}/admin/estadisticas/productos/mejor-valorados`;
export const URL_VENDEDORES_MEJOR_VALORADOS_GLOBAL =
  `${URL_API}/admin/estadisticas/vendedores/mejor-valorados`;

/** Consulta las estadísticas globales de productos para administración. */
@Injectable({
  providedIn: 'root',
})
export class EstadisticaAdminService {
  private readonly http = inject(HttpClient);

  obtenerMasVendidosGlobales(): Observable<EstadisticaProducto[]> {
    return this.http.get<EstadisticaProducto[]>(URL_PRODUCTOS_MAS_VENDIDOS_GLOBAL);
  }

  obtenerMejorValoradosGlobales(): Observable<ProductoValorado[]> {
    return this.http.get<ProductoValorado[]>(URL_PRODUCTOS_MEJOR_VALORADOS_GLOBAL);
  }

  obtenerVendedoresMejorValoradosGlobales(): Observable<VendedorValorado[]> {
    return this.http.get<VendedorValorado[]>(URL_VENDEDORES_MEJOR_VALORADOS_GLOBAL);
  }
}
