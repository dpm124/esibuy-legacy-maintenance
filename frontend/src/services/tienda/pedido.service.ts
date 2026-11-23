import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map, tap } from 'rxjs';

import { CestaService } from './cesta.service';
import { URL_API } from '../comunes/api.config';

export const CLAVE_EVENTO_PAGO_PEDIDO = 'esibuy.pedido.pago-completado';

export interface OpcionPedido {
  id: string;
  descripcion: string;
  logo?: string | null;
}

export interface OpcionesPedido {
  direcciones: OpcionPedido[];
  metodosPago: OpcionPedido[];
}

export interface LineaPedidoResumen {
  productoId: string;
  nombre: string;
  imagen: string | null;
  precioUnitario: number;
  descuentoAplicado: number;
  cantidad: number;
  subtotal: number;
  yaValorado?: boolean;
}

export interface PedidoRespuesta {
  id: string;
  estado: string;
  lineas: LineaPedidoResumen[];
  total: number;
  direccionEnvio: Record<string, unknown> | null;
  metodoPago: string | null;
  fechaCreacion: string;
  fechaFinalizacion: string | null;
  fechaCancelacion: string | null;
  logoMetodoPago?: string | null;
}

@Injectable({
  providedIn: 'root'
})
export class PedidoService {

  private readonly URL_PEDIDOS = `${URL_API}/pedidos`;
  private readonly URL_OPCIONES = `${this.URL_PEDIDOS}/opciones`;

  private readonly http = inject(HttpClient);
  private readonly cestaService = inject(CestaService);

  obtenerOpciones(): Observable<OpcionesPedido> {
    return this.http.get<OpcionesPedido>(this.URL_OPCIONES);
  }

  realizarPedido(idPedido: string, direccionId: string, metodoPagoId: string): Observable<PedidoRespuesta> {
    return this.http.post<PedidoRespuesta>(
      `${this.URL_PEDIDOS}/${idPedido}/confirmacion`,
      { direccionId, metodoPagoId }
    );
  }

  obtenerPedido(idPedido: string): Observable<PedidoRespuesta> {
    return this.http.get<PedidoRespuesta>(`${this.URL_PEDIDOS}/${idPedido}`);
  }

  pagarPedido(idPedido: string): Observable<PedidoRespuesta> {
    return this.http.post<PedidoRespuesta>(`${this.URL_PEDIDOS}/${idPedido}/pago`, {}).pipe(
      tap(() => this.cestaService.actualizarContador())
    );
  }

  notificarPagoCompletado(idPedido: string): boolean {
    if (typeof window === 'undefined') {
      return false;
    }

    try {
      window.localStorage.setItem(
        CLAVE_EVENTO_PAGO_PEDIDO,
        `${idPedido}|${Date.now()}`,
      );
      return true;
    } catch (error) {
      if (error instanceof DOMException) {
        return false;
      }
      throw error;
    }
  }

  listarPedidos(): Observable<PedidoRespuesta[]> {
    return this.http.get<PedidoRespuesta[]>(this.URL_PEDIDOS).pipe(
      map((pedidos) => pedidos.filter((pedido) => pedido.estado !== 'EN_PROCESO'))
    );
  }

  cancelarPedido(idPedido: string): Observable<PedidoRespuesta> {
    return this.http.post<PedidoRespuesta>(`${this.URL_PEDIDOS}/${idPedido}/cancelacion`, {});
  }

  confirmarRecepcion(idPedido: string): Observable<PedidoRespuesta> {
    return this.http.post<PedidoRespuesta>(`${this.URL_PEDIDOS}/${idPedido}/recepcion`, {});
  }
}