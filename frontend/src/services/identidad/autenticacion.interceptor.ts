import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { URL_API } from '../comunes/api.config';
import { SesionService } from './sesion.service';

/** Peticiones en las que un 401 no significa "sesión caducada" (login fallido, cierre de sesión...). */
const URLS_SIN_REDIRECCION = [`${URL_API}/usuarios/iniciar-sesion`, `${URL_API}/sesiones/`, `${URL_API}/registro/`];

/**
 * Envía el token de la sesión en todas las peticiones a la API ("Authorization: Bearer <token>"),
 * que es lo que el backend usa para saber quién es el usuario y qué rol tiene.
 *
 * Si la API responde 401 (sesión cerrada o caducada), borra la sesión del navegador y lleva al login.
 */
export const autenticacionInterceptor: HttpInterceptorFn = (peticion, siguiente) => {
  const sesionService = inject(SesionService);
  const router = inject(Router);
  const token = sesionService.usuario()?.token;
  const esApi =
    peticion.url.startsWith(URL_API) ||
    peticion.url.startsWith('/api/');

  const peticionFinal =
    esApi && token && !peticion.headers.has('Authorization')
      ? peticion.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
      : peticion;

  return siguiente(peticionFinal).pipe(
    catchError((error: unknown) => {
      const debeVolverAlLogin =
        error instanceof HttpErrorResponse &&
        error.status === 401 &&
        esApi &&
        sesionService.estaAutenticado() &&
        !URLS_SIN_REDIRECCION.some((url) => peticion.url.startsWith(url));

      if (debeVolverAlLogin) {
        sesionService.olvidarSesion();
        router.navigate(['/iniciar-sesion']);
      }
      return throwError(() => error);
    }),
  );
};
