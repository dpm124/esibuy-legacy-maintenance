import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, catchError, map, of } from 'rxjs';
import { RolUsuario, UsuarioSesion } from '../../types/usuario';
import { URL_API } from '../comunes/api.config';

export const CLAVE_SESION = 'esibuy_sesion';
export const URL_CERRAR_SESION = `${URL_API}/sesiones/cerrar`;
export const URL_SESION_ACTUAL = `${URL_API}/sesiones/actual`;

const ROLES_VALIDOS: ReadonlySet<RolUsuario> = new Set(['ADMIN', 'VENDEDOR', 'CLIENTE']);

/** Lo que responde el backend en GET /sesiones/actual cuando el token es real y sigue vigente. */
interface SesionVerificada {
  usuarioId: string;
  rol?: RolUsuario;
}

/** Página a la que va cada rol al iniciar sesión (y al pulsar "Inicio" con la sesión abierta). */
export const RUTA_PRINCIPAL_POR_ROL: Record<RolUsuario, string> = {
  ADMIN: '/panel-admin',
  VENDEDOR: '/vendedor/productos',
  CLIENTE: '/catalogo',
};

@Injectable({ providedIn: 'root' })
export class SesionService {
  private readonly http = inject(HttpClient);
  private readonly usuarioActual = signal<UsuarioSesion | null>(leerSesionGuardada());

  readonly usuario = this.usuarioActual.asReadonly();
  readonly estaAutenticado = computed(() => this.usuarioActual() !== null);

  /** Lo llama el formulario de login (HU-02) cuando el backend valida las credenciales. */
  guardarSesion(usuario: UsuarioSesion): void {
    localStorage.setItem(CLAVE_SESION, JSON.stringify(usuario));
    this.usuarioActual.set(usuario);
  }

  /**
   * HU-07: invalida el token en el backend y borra la sesión del navegador.
   * La sesión local se borra siempre, aunque el servidor no responda: cerrar sesión nunca debe fallar.
   */
  cerrarSesion(): void {
    const token = this.usuarioActual()?.token;
    this.olvidarSesion();
    if (token) {
      const cabeceras = new HttpHeaders({ Authorization: `Bearer ${token}` });
      this.http.post<void>(URL_CERRAR_SESION, null, { headers: cabeceras }).subscribe({ error: () => undefined });
    }
  }

  /**
   * Al abrir la aplicación comprueba con el backend que la sesión guardada en el navegador sigue vigente
   * (HU-07: pudo cerrarse en otra pestaña o caducar). Si ya no vale, la borra y avisa con `alCaducar`.
   * Si el servidor no responde, se mantiene: la próxima petición a la API lo volverá a comprobar.
   */
  verificarSesionGuardada(alCaducar: () => void): void {
    const token = this.usuarioActual()?.token;
    if (!token) {
      return;
    }
    const cabeceras = new HttpHeaders({ Authorization: `Bearer ${token}` });
    this.http.get(URL_SESION_ACTUAL, { headers: cabeceras }).subscribe({
      error: (error: { status?: number }) => {
        if (error.status === 401) {
          this.olvidarSesion();
          alCaducar();
        }
      },
    });
  }

  /**
   * PBI 362: comprueba con el backend que la sesión es real antes de dejar entrar a una ruta privada.
   * El token lo valida el servidor y el rol que cuenta es el que devuelve el servidor, no el del navegador.
   * Si no hay token, el servidor lo rechaza, no responde o el rol guardado no es el de la cuenta,
   * se borra la sesión local y no se deja entrar.
   */
  verificarAcceso(rol: RolUsuario): Observable<boolean> {
    const usuario = this.usuarioActual();
    if (!usuario?.token) {
      this.olvidarSesion();
      return of(false);
    }
    const cabeceras = new HttpHeaders({ Authorization: `Bearer ${usuario.token}` });
    return this.http.get<SesionVerificada>(URL_SESION_ACTUAL, { headers: cabeceras }).pipe(
      map((sesion) => {
        if (sesion.rol !== usuario.rol) {
          this.olvidarSesion();
          return false;
        }
        return sesion.rol === rol;
      }),
      catchError(() => {
        this.olvidarSesion();
        return of(false);
      }),
    );
  }

  /**
   * Borra la sesión solo en el navegador, sin avisar al backend. Se usa cuando el backend ya
   * no la acepta (caducada o cerrada): no hay nada que invalidar allí.
   */
  olvidarSesion(): void {
    localStorage.removeItem(CLAVE_SESION);
    this.usuarioActual.set(null);
  }

  tieneRol(rol: RolUsuario): boolean {
    return this.usuarioActual()?.rol === rol;
  }

  /** Página principal del usuario con sesión (la Home si no hay sesión). */
  rutaPrincipal(): string {
    const usuario = this.usuarioActual();
    return usuario ? RUTA_PRINCIPAL_POR_ROL[usuario.rol] : '/';
  }
}

function leerSesionGuardada(): UsuarioSesion | null {
  const guardada = localStorage.getItem(CLAVE_SESION);
  if (!guardada) {
    return null;
  }
  try {
    const datos = JSON.parse(guardada) as Partial<UsuarioSesion>;
    return esUsuarioValido(datos) ? datos : null;
  } catch {
    // Si alguien ha manipulado el valor guardado, se trata como si no hubiera sesión
    return null;
  }
}

function esUsuarioValido(datos: Partial<UsuarioSesion>): datos is UsuarioSesion {
  return (
    typeof datos.email === 'string' &&
    typeof datos.nombre === 'string' &&
    ROLES_VALIDOS.has(datos.rol as RolUsuario) &&
    typeof datos.token === 'string' &&
    datos.token.length > 0
  );
}
