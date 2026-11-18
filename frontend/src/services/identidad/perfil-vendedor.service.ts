import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { DatosPerfilVendedor, PerfilVendedor } from '../../types/perfil-vendedor';
import { URL_API } from '../comunes/api.config';

export const URL_PERFIL_VENDEDOR = `${URL_API}/vendedores/mi-cuenta`;

@Injectable({ providedIn: 'root' })
export class PerfilVendedorService {
  // El vendedor se identifica por el token de su sesión (lo añade el interceptor de autenticación)
  private readonly http = inject(HttpClient);

  /**
   * Qué: Pide al backend el perfil del vendedor con sesión.
   * Para qué: Rellenar el formulario de "Mi cuenta" del vendedor (HDU 332).
   * Cómo: GET a /api/vendedores/mi-cuenta; el interceptor añade el token y el backend sabe de quién es el perfil.
   */
  obtenerPerfil(): Observable<PerfilVendedor> {
    return this.http.get<PerfilVendedor>(URL_PERFIL_VENDEDOR);
  }

  /**
   * Qué: Envía los datos editados del perfil del vendedor.
   * Para qué: Guardar los cambios de nombre, tienda, categoría, DNI y teléfono (HDU 332).
   * Cómo: PUT a /api/vendedores/mi-cuenta con DatosPerfilVendedor y devuelve el perfil ya actualizado; el backend
   *     responde 400 si la categoría no existe y 409 si otro vendedor ya usa el nombre comercial.
   */
  modificarPerfil(datos: DatosPerfilVendedor): Observable<PerfilVendedor> {
    return this.http.put<PerfilVendedor>(URL_PERFIL_VENDEDOR, datos);
  }
}
