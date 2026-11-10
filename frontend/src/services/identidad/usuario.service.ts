import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';

import { URL_API } from '../comunes/api.config';
import {
  DatosEdicionUsuario,
  DatosNuevoAdministrador,
  EstadoUsuario,
  Usuario,
  UsuarioDetalle,
} from '../../types/usuario';

@Injectable({ providedIn: 'root' })
export class UsuarioService {
  private static readonly URL_USUARIOS = `${URL_API}/usuarios`;


  constructor(private readonly http: HttpClient) {}

  obtenerUsuarios(): Observable<Usuario[]> {
    return this.http.get<Usuario[]>(UsuarioService.URL_USUARIOS);
  }

  cambiarEstadoUsuario(idUsuario: string, estado: EstadoUsuario): Observable<Usuario> {
    return this.http.patch<Usuario>(
      `${UsuarioService.URL_USUARIOS}/${encodeURIComponent(idUsuario)}/estado`,
      { estado },
    );
  }


  /**
   * Qué: Pide al backend crear un administrador.
   * Para qué: Que el panel de usuarios dé de alta a otros administradores.
   * Cómo: POST a /api/usuarios/administradores; el interceptor añade el token con el que el backend
   *     identifica al solicitante.
   */
  crearAdministrador(datos: DatosNuevoAdministrador): Observable<Usuario> {
    return this.http.post<Usuario>(`${UsuarioService.URL_USUARIOS}/administradores`, datos);
  }

  /**
   * Qué: Pide el detalle de un usuario concreto.
   * Para qué: Rellenar el formulario de edición (HU-25).
   * Cómo: GET a /api/usuarios/{id}, con el id codificado para la URL.
   */
  obtenerDetalleUsuario(idUsuario: string): Observable<UsuarioDetalle> {
    return this.http.get<UsuarioDetalle>(
      `${UsuarioService.URL_USUARIOS}/${encodeURIComponent(idUsuario)}`,
    );
  }

  /**
   * Qué: Envía los datos editados de un usuario.
   * Para qué: Guardar los cambios del formulario de edición del administrador (HU-25).
   * Cómo: PUT a /api/usuarios/{id} con DatosEdicionUsuario y devuelve el detalle actualizado.
   */
  actualizarUsuario(idUsuario: string, datos: DatosEdicionUsuario): Observable<UsuarioDetalle> {
    return this.http.put<UsuarioDetalle>(
      `${UsuarioService.URL_USUARIOS}/${encodeURIComponent(idUsuario)}`,
      datos,
    );
  }

  /**
   * Qué: Pide eliminar la cuenta de un administrador.
   * Para qué: Atender la baja de administradores desde el panel (HU-38).
   * Cómo: DELETE a /api/usuarios/administradores/{id}; el backend responde 204 sin cuerpo.
   */
  darDeBajaAdministrador(idUsuario: string): Observable<void> {
    return this.http.delete<void>(
      `${UsuarioService.URL_USUARIOS}/administradores/${encodeURIComponent(idUsuario)}`,
    );
  }
}
