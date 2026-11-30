import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { DatosPerfil, PerfilCliente, ConfiguracionSeguridad } from '../../types/perfil';
import { URL_API } from '../comunes/api.config';

export const URL_PERFIL = `${URL_API}/perfil`;

@Injectable({ providedIn: 'root' })
export class PerfilService {
  // El cliente se identifica por el token de su sesión (lo añade el interceptor de autenticación)
  private readonly http = inject(HttpClient);

  /**
   * Qué: Pide al backend el perfil del cliente con sesión.
   * Para qué: Mostrar la página "Mi perfil" (HU-03).
   * Cómo: GET a /api/perfil; el interceptor añade el token y el backend sabe de quién es el perfil.
   */
  obtenerPerfil(): Observable<PerfilCliente> {
    return this.http.get<PerfilCliente>(URL_PERFIL);
  }

  /**
   * Qué: Envía los datos editados del perfil.
   * Para qué: Guardar los cambios del cliente (HU-35).
   * Cómo: PUT a /api/perfil con DatosPerfil y devuelve el perfil ya actualizado.
   */
  modificarPerfil(datos: DatosPerfil): Observable<PerfilCliente> {
    return this.http.put<PerfilCliente>(URL_PERFIL, datos);
  }

  /**
   * Qué: Tramita el alta oficial en la suscripción Premium (HDU 329 / Tarea 331).
   * Para qué: Permitir al cliente suscribirse mediante el flujo oficial de la tienda.
   * Cómo: POST a /api/perfil/suscripcion.
   */
  solicitarAltaPremium(): Observable<PerfilCliente> {
    return this.http.post<PerfilCliente>(`${URL_PERFIL}/suscripcion`, {});
  }

  /**
   * Qué: Cancela la suscripción Premium del cliente autenticado.
   * Para qué: Volver a una cuenta normal sin modificar los pedidos anteriores.
   * Cómo: DELETE a /api/perfil/suscripcion y devuelve el perfil actualizado.
   */
  cancelarPremium(): Observable<PerfilCliente> {
    return this.http.delete<PerfilCliente>(`${URL_PERFIL}/suscripcion`);
  }

  /**
   * Qué: Da de baja la cuenta del cliente con sesión.
   * Para qué: Eliminar su cuenta y sus datos personales (HU-36).
   * Cómo: DELETE a /api/perfil; el backend responde 204 si la baja se completa y 409 si tiene pedidos en
   *     curso.
   */
  darDeBaja(): Observable<void> {
    return this.http.delete<void>(URL_PERFIL);
  }

  /**
   * Qué: Obtiene las categorías favoritas activas del cliente autenticado (HDU 48.3 / Tarea 308).
   * Para qué: Permitir consultar específicamente el listado de categorías de interés del cliente.
   * Cómo: GET a /api/perfil/categorias-favoritas.
   */
  obtenerCategoriasFavoritas(): Observable<string[]> {
    return this.http.get<string[]>(`${URL_PERFIL}/categorias-favoritas`);
  }

  /**
   * Qué: Elimina una categoría específica de las favoritas del cliente autenticado (HDU 48.3).
   * Para qué: Quitar una categoría favorita individualmente de forma inmediata.
   * Cómo: DELETE a /api/perfil/categorias-favoritas/{categoria}.
   */
  eliminarCategoriaFavorita(categoria: string): Observable<string[]> {
    return this.http.delete<string[]>(`${URL_PERFIL}/categorias-favoritas/${encodeURIComponent(categoria)}`);
  }

  /**
   * Qué: Actualiza las categorías favoritas del cliente autenticado (HDU 48.1).
   * Para qué: Conectar el selector múltiple de la vista de cuenta con el backend.
   * Cómo: PUT a /api/perfil/categorias-favoritas con { categoriasFavoritas }.
   */
  actualizarCategoriasFavoritas(categoriasFavoritas: string[]): Observable<string[]> {
    return this.http.put<string[]>(`${URL_PERFIL}/categorias-favoritas`, { categoriasFavoritas });
  }

  /**
   * Qué: Obtiene la configuración de seguridad (2FA y 3FA) del cliente autenticado (HDU 367 / Tarea 373).
   * Para qué: Mostrar el estado de los factores en Mi Cuenta.
   * Cómo: GET a /api/perfil/seguridad.
   */
  obtenerConfiguracionSeguridad(): Observable<ConfiguracionSeguridad> {
    return this.http.get<ConfiguracionSeguridad>(`${URL_PERFIL}/seguridad`);
  }

  /**
   * Qué: Conmuta de forma voluntaria el estado del 2FA (HDU 367 / Tarea 373).
   * Para qué: Permitir al cliente activar o desactivar el segundo factor.
   * Cómo: PATCH a /api/perfil/seguridad/2fa con { activo }.
   */
  conmutarSegundoFactor(activo: boolean, contrasenaActual?: string): Observable<ConfiguracionSeguridad> {
    return this.http.patch<ConfiguracionSeguridad>(`${URL_PERFIL}/seguridad/2fa`, { activo, contrasenaActual });
  }

  /**
   * Qué: Conmuta de forma voluntaria el estado del 3FA (HDU 367 / Tarea 373 / HM-02).
   * Para qué: Permitir al cliente activar o desactivar el tercer factor.
   * Cómo: PATCH a /api/perfil/seguridad/3fa con { activo, contrasenaActual }.
   */
  conmutarTercerFactor(activo: boolean, contrasenaActual?: string): Observable<ConfiguracionSeguridad> {
    return this.http.patch<ConfiguracionSeguridad>(`${URL_PERFIL}/seguridad/3fa`, { activo, contrasenaActual });
  }
}
