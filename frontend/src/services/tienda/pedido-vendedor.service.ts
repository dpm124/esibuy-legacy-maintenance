import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { LineaPedidoResumen } from './pedido.service';
import { URL_API } from '../comunes/api.config';

export interface PedidoVendedor {
  id: string;
  fechaPago: string;
  fechaFinalizacion: string | null;
  lineas: LineaPedidoResumen[];
  total: number;
  direccionEnvio: string | null;
}

@Injectable({
  providedIn: 'root'
})
export class PedidoVendedorService {

  private readonly URL_PEDIDOS = `${URL_API}/vendedor/pedidos`;
  private readonly URL_HISTORIAL = `${this.URL_PEDIDOS}/historial`;

  private readonly http = inject(HttpClient);

  listarPedidosPendientes(): Observable<PedidoVendedor[]> {
    return this.http.get<PedidoVendedor[]>(this.URL_PEDIDOS);
  }

  listarHistorial(): Observable<PedidoVendedor[]> {
    return this.http.get<PedidoVendedor[]>(this.URL_HISTORIAL);
  }

  tramitarPedido(idPedido: string): Observable<void> {
    return this.http.post<void>(`${this.URL_PEDIDOS}/${idPedido}/tramitacion`, {});
  }
}