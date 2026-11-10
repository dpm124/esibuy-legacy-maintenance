
import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';

import { SesionService } from '../identidad/sesion.service';
import { URL_API } from '../comunes/api.config';
import { ListaProductos } from '../../types/lista-productos';

@Injectable({
  providedIn: 'root'
})
export class ListaProductosService {

  private static readonly URL_LISTAS = `${URL_API}/listas`;

  constructor(
    private readonly http: HttpClient,
    private readonly sesionService: SesionService
  ) {}

  // Obtener todas las listas del cliente
  obtenerListas(): Observable<ListaProductos[]> {
    return this.http.get<ListaProductos[]>(
      ListaProductosService.URL_LISTAS,
      { headers: this.obtenerCabeceras() }
    );
  }

  // Obtener la lista de favoritos
  obtenerFavoritos(): Observable<ListaProductos> {
    return this.http.get<ListaProductos>(
      `${ListaProductosService.URL_LISTAS}/favoritos`,
      { headers: this.obtenerCabeceras() }
    );
  }

  // Crear una lista personalizada
  crearLista(nombre: string): Observable<ListaProductos> {
    return this.http.post<ListaProductos>(
      ListaProductosService.URL_LISTAS,
      { nombre },
      { headers: this.obtenerCabeceras() }
    );
  }

  // Cambiar el nombre de una lista
  renombrarLista(listaId: string, nombre: string): Observable<ListaProductos> {
    return this.http.put<ListaProductos>(
      `${ListaProductosService.URL_LISTAS}/${listaId}`,
      { nombre },
      { headers: this.obtenerCabeceras() }
    );
  }

  // HU-30: Eliminar una lista personalizada (la de Favoritos no se puede eliminar)
  eliminarLista(listaId: string): Observable<void> {
    return this.http.delete<void>(
      `${ListaProductosService.URL_LISTAS}/${listaId}`,
      { headers: this.obtenerCabeceras() }
    );
  }

  // Añadir un producto a una lista
  anadirProducto(listaId: string, productoId: string): Observable<ListaProductos> {
    return this.http.post<ListaProductos>(
      `${ListaProductosService.URL_LISTAS}/${listaId}/productos/${productoId}`,
      {},
      { headers: this.obtenerCabeceras() }
    );
  }

  // Eliminar un producto de una lista
  eliminarProducto(listaId: string, productoId: string): Observable<ListaProductos> {
    return this.http.delete<ListaProductos>(
      `${ListaProductosService.URL_LISTAS}/${listaId}/productos/${productoId}`,
      { headers: this.obtenerCabeceras() }
    );
  }

  // Obtener las cabeceras con el token de sesión
  private obtenerCabeceras(): HttpHeaders {
    const token = this.sesionService.usuario()?.token;

    return new HttpHeaders({
      Authorization: token ? `Bearer ${token}` : ''
    });
  }
}
