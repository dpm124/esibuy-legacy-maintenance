import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { EstadisticaProducto } from '../../types/estadistica-producto';
import { URL_API } from '../comunes/api.config';

export const URL_PRODUCTOS_MAS_VENDIDOS_GLOBAL =
  `${URL_API}/admin/estadisticas/productos/mas-vendidos`;

/** Consulta las estadísticas globales de productos para administración. */
@Injectable({
  providedIn: 'root',
})
export class EstadisticaAdminService {
  private readonly http = inject(HttpClient);

  obtenerMasVendidosGlobales(): Observable<EstadisticaProducto[]> {
    return this.http.get<EstadisticaProducto[]>(URL_PRODUCTOS_MAS_VENDIDOS_GLOBAL);
  }
}
