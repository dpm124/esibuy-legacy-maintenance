
import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { URL_API } from '../comunes/api.config';
import { SesionService } from './sesion.service';

@Injectable({ providedIn: 'root' })
export class BajaVendedorService {
  private readonly http = inject(HttpClient);
  private readonly sesion = inject(SesionService);

  darDeBaja(): Observable<void> {
    const token = this.sesion.usuario()?.token;

    const headers = token
      ? new HttpHeaders({ Authorization: `Bearer ${token}` })
      : new HttpHeaders();

    return this.http.delete<void>(
      `${URL_API}/vendedores/mi-cuenta`,
      { headers }
    );
  }
}
