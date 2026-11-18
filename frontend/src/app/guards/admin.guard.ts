import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { map } from 'rxjs';
import { SesionService } from '../../services/identidad/sesion.service';
import { RolUsuario } from '../../types/usuario';

/**
 * Solo deja entrar a usuarios con una sesión real de ese rol: la comprueba el servidor (PBI 362),
 * no basta con lo que haya guardado el navegador. Quien tiene sesión de otro rol vuelve a la Home,
 * que a su vez lleva a cada usuario con sesión a su propia página principal. Quien no tiene una
 * sesión real va al inicio de sesión.
 */
export function rolGuard(rol: RolUsuario): CanActivateFn {
  return () => {
    const sesionService = inject(SesionService);
    const router = inject(Router);
    return sesionService.verificarAcceso(rol).pipe(
      map((permitido) =>
        permitido ? true : router.createUrlTree([sesionService.estaAutenticado() ? '/' : '/iniciar-sesion']),
      ),
    );
  };
}

/** Panel de control del administrador (usuarios, categorías HU-26 y productos). */
export const adminGuard: CanActivateFn = rolGuard('ADMIN');

/**
 * Páginas para visitantes (Home, login y registro): quien ya ha iniciado sesión va directamente
 * a su página principal (HU-00: "la Home nunca se muestra a usuarios con sesión activa").
 */
export const soloVisitantesGuard: CanActivateFn = () => {
  const sesionService = inject(SesionService);
  return sesionService.estaAutenticado() ? inject(Router).parseUrl(sesionService.rutaPrincipal()) : true;
};
