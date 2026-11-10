import { URL_API } from '../comunes/api.config';
import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';

/**
 * HU-06: comunicación con la API de recuperación
 * de contraseñas.
 *
 * No crea sesiones ni modifica el estado MFA.
 */
@Injectable({
  providedIn: 'root'
})
export class RecuperacionContrasenaService {

  private readonly http = inject(HttpClient);

  private readonly rutaApi =
  `${URL_API}/contrasenas/recuperacion`;

  /**
   * Solicita el envío de un enlace de recuperación.
   *
   * El backend devuelve HTTP 202 tanto para correos
   * registrados como para correos inexistentes.
   */
  solicitarRecuperacion(
    email: string
  ): Observable<void> {

    return this.http.post<void>(
      `${this.rutaApi}/solicitar`,
      { email }
    );
  }

  /**
   * Restablece la contraseña mediante el token
   * temporal recibido por correo electrónico.
   *
   * El backend devuelve HTTP 204 si tiene éxito.
   */
  restablecerContrasena(
    token: string,
    nuevaContrasena: string
  ): Observable<void> {

    return this.http.post<void>(
      `${this.rutaApi}/restablecer`,
      {
        token,
        nuevaContrasena
      }
    );
  }
}
