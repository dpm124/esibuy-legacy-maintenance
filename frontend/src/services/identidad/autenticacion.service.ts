import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { RolUsuario } from '../../types/usuario';
import {
  ProcesoAutenticacionMfa,
  RespuestaInicioMfa,
  VinculacionTotpPreparada,
  ContinuacionMfaRespuesta,
  CodigosRespaldoMfa
} from '../../types/autenticacion-mfa';
import { URL_API } from '../comunes/api.config';

export interface CredencialesInicioSesion {
  correo: string;
  contrasena: string;
}

/**
 * Respuesta definitiva después de completar MFA.
 * No debe utilizarse después de validar solamente
 * la contraseña.
 */
export interface RespuestaInicioSesion {
  tokenAcceso: string;
  rol: RolUsuario;
  email: string;
  nombre: string;
  imagen: string | null;
}

export const URL_INICIO_MFA =
  `${URL_API}/autenticacion-mfa/iniciar`;

/**
 * Alias para conservar compatibilidad con posibles
 * referencias del interceptor de autenticación.
 */
export const URL_INICIO_SESION = URL_INICIO_MFA;

@Injectable({ providedIn: 'root' })
export class AutenticacionService {

  private readonly http = inject(HttpClient);

  /**
   * Valida el primer factor e inicia un proceso MFA.
   *
   * No guarda sesiones, no concede acceso
   * y no devuelve un token de sesión definitiva.
   */
  iniciarMfa(
    credenciales: CredencialesInicioSesion
  ): Observable<RespuestaInicioMfa> {

    return this.http.post<RespuestaInicioMfa>(
      URL_INICIO_MFA,
      credenciales
    );
  }

  /**
   * Solicita el código de confirmación inicial del correo.
   * El destinatario se obtiene del usuario en el backend.
   */
  solicitarCorreoInicial(tokenProceso: string): Observable<void> {
    return this.http.post<void>(
      `${URL_API}/autenticacion-mfa/correo-inicial/solicitar`,
      { tokenProceso }
    );
  }

  /**
   * Verifica el código recibido por correo.
   * No crea una sesión autenticada.
   */
  confirmarCorreoInicial(
    tokenProceso: string,
    codigo: string
  ): Observable<void> {
    return this.http.post<void>(
      `${URL_API}/autenticacion-mfa/correo-inicial/confirmar`,
      { tokenProceso, codigo }
    );
  }
  /**
   * Prepara la vinculación TOTP.
   *
   * Devuelve la URI otpauth que se utilizará para
   * configurar Google Authenticator.
   */
  prepararVinculacionTotp(
    tokenProceso: string
  ): Observable<VinculacionTotpPreparada> {
    return this.http.post<VinculacionTotpPreparada>(
      `${URL_API}/autenticacion-mfa/totp/preparar`,
      { tokenProceso }
    );
  }

  /**
   * Confirma la vinculación verificando un código TOTP y obtiene códigos de respaldo.
   *
   * No genera todavía una sesión definitiva.
   */
  confirmarVinculacionTotp(
    tokenProceso: string,
    codigo: string
  ): Observable<CodigosRespaldoMfa> {
    return this.http.post<CodigosRespaldoMfa>(
      `${URL_API}/autenticacion-mfa/totp/confirmar`,
      { tokenProceso, codigo }
    );
  }

  /**
   * Continúa la autenticación después de verificar TOTP.
   *
   * El backend determina si debe exigirse un tercer factor.
   * Este método no crea sesiones definitivas.
   */
  continuarMfa(
    tokenProceso: string
  ): Observable<ContinuacionMfaRespuesta> {
    return this.http.post<ContinuacionMfaRespuesta>(
      `${URL_API}/autenticacion-mfa/continuar`,
      { tokenProceso }
    );
  }

  
  /**
   * Verifica el segundo factor de un usuario
   * que ya tiene TOTP configurado.
   *
   * No crea una sesión definitiva.
   */
  verificarSegundoFactor(
    tokenProceso: string,
    codigo: string
  ): Observable<void> {
    return this.http.post<void>(
      `${URL_API}/autenticacion-mfa/totp/verificar`,
      { tokenProceso, codigo }
    );
  }

  /**
   * Finaliza un proceso MFA que ha superado
   * todos los factores obligatorios.
   *
   * Devuelve la sesión autenticada definitiva.
   */
  finalizarMfa(
    tokenProceso: string
  ): Observable<RespuestaInicioSesion> {
    return this.http.post<RespuestaInicioSesion>(
      `${URL_API}/autenticacion-mfa/finalizar`,
      { tokenProceso }
    );
  }

  /**
   * Confirma el tercer factor mediante el código
   * OTP recibido en el correo electrónico.
   *
   * No genera una sesión definitiva.
   */
  confirmarTercerFactor(
    tokenProceso: string,
    codigo: string
  ): Observable<void> {
    return this.http.post<void>(
      `${URL_API}/autenticacion-mfa/tercer-factor/confirmar`,
      { tokenProceso, codigo }
    );
  }

  /**
   * Reintenta el envío del OTP del tercer factor
   * cuando la entrega inicial ha fallado.
   *
   * No vuelve a verificar TOTP ni crea sesiones.
   */
  reintentarCorreoTercerFactor(
    tokenProceso: string
  ): Observable<void> {
    return this.http.post<void>(
      `${URL_API}/autenticacion-mfa/tercer-factor/reintentar-envio`,
      { tokenProceso }
    );
  }


}

