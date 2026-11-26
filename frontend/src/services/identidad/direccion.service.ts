import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { DatosDireccion, Direccion } from '../../types/direccion';
import { URL_API } from '../comunes/api.config';

// Dirección del endpoint del backend (https://localhost:8081/api/direcciones). Se exporta para usarla en las pruebas.
export const URL_DIRECCIONES = `${URL_API}/direcciones`;

/**
 * Llamadas a la API de direcciones de envío del cliente (HU-04 consultar, HU-05 añadir, HU-08 modificar y
 * HU-09 eliminar).
 * El backend sabe qué cliente es por el token de su sesión, que añade el interceptor de autenticación,
 * así que nunca se envía el id del usuario.
 */
// providedIn 'root': Angular crea un único DireccionService para toda la aplicación
@Injectable({ providedIn: 'root' })
export class DireccionService {
  // HttpClient es el cliente HTTP de Angular: hace las peticiones y convierte el JSON de la respuesta
  private readonly http = inject(HttpClient);

  /**
   * HU-04: pide las direcciones guardadas por el cliente que ha iniciado sesión.
   *
   * La petición no sale hasta que alguien se suscribe (lo hace la página con subscribe).
   *
   * @returns sus direcciones, de la más reciente a la más antigua (vacía si no tiene ninguna)
   */
  listarMisDirecciones(): Observable<Direccion[]> {
    return this.http.get<Direccion[]>(URL_DIRECCIONES);
  }

  /**
   * HU-05: guarda una dirección nueva en la cuenta del cliente que ha iniciado sesión.
   * El backend responde 201 con la dirección guardada (ya con su id) o 400 con el motivo si algún dato no vale.
   *
   * @param datos datos del formulario, ya limpios
   * @returns la dirección guardada
   */
  crearDireccion(datos: DatosDireccion): Observable<Direccion> {
    return this.http.post<Direccion>(URL_DIRECCIONES, datos);
  }

  /**
   * HU-08: cambia los datos de una dirección del cliente que ha iniciado sesión.
   * El backend responde 200 con la dirección modificada, 400 si algún dato no vale, 404 si no es suya
   * o 409 si está en un pedido pagado que todavía no ha finalizado (con el motivo).
   *
   * @param id    id de la dirección
   * @param datos datos nuevos del formulario, ya limpios
   * @returns la dirección modificada
   */
  modificarDireccion(id: string, datos: DatosDireccion): Observable<Direccion> {
    return this.http.put<Direccion>(`${URL_DIRECCIONES}/${encodeURIComponent(id)}`, datos);
  }

  /**
   * HU-09: elimina una dirección del cliente que ha iniciado sesión.
   * El backend responde 204 (sin contenido), 404 si no es suya o 409 si está en un pedido pagado que todavía
   * no ha finalizado (con el motivo).
   *
   * @param id id de la dirección
   * @returns termina cuando el backend la ha borrado
   */
  eliminarDireccion(id: string): Observable<void> {
    return this.http.delete<void>(`${URL_DIRECCIONES}/${encodeURIComponent(id)}`);
  }
}
