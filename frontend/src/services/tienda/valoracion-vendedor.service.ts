import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { ValoracionesVendedor } from '../../types/valoracion-vendedor';
import { URL_API } from '../comunes/api.config';

export const URL_VALORACIONES_VENDEDOR = `${URL_API}/vendedor/valoraciones`;

/**
 * Valoraciones de la tienda del vendedor autenticado (PBI 286): su nota media y los diez productos mejor y
 * peor valorados. El backend identifica al vendedor por su sesión, así que no hace falta enviar ningún id.
 */
@Injectable({
  providedIn: 'root'
})
export class ValoracionVendedorService {

  private readonly http = inject(HttpClient);

  consultarValoraciones(): Observable<ValoracionesVendedor> {
    return this.http.get<ValoracionesVendedor>(URL_VALORACIONES_VENDEDOR);
  }
}
