
import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Categoria, CategoriaOpcion, DatosCategoria } from '../../types/categoria';
import { URL_API } from '../comunes/api.config';

export const URL_CATEGORIAS = `${URL_API}/categorias`;

@Injectable({ providedIn: 'root' })
export class CategoriaService {
  private readonly http = inject(HttpClient);

  /** Lista pública de categorías para el registro de vendedores. */
  listarCategoriasPublicas(): Observable<CategoriaOpcion[]> {
    return this.http.get<CategoriaOpcion[]>(`${URL_CATEGORIAS}/publicas`);
  }

  listarCategorias(): Observable<Categoria[]> {
    return this.http.get<Categoria[]>(URL_CATEGORIAS);
  }

  crearCategoria(datos: DatosCategoria): Observable<Categoria> {
    return this.http.post<Categoria>(URL_CATEGORIAS, datos);
  }

  actualizarCategoria(id: string, datos: DatosCategoria): Observable<Categoria> {
    return this.http.put<Categoria>(`${URL_CATEGORIAS}/${id}`, datos);
  }

  eliminarCategoria(id: string): Observable<void> {
    return this.http.delete<void>(`${URL_CATEGORIAS}/${id}`);
  }
}
