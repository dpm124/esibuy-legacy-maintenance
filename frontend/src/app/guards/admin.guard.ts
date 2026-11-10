import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { SesionService } from '../../services/identidad/sesion.service';
import { RolUsuario } from '../../types/usuario';

/**
 * Solo deja entrar a usuarios con sesión de ese rol. El resto vuelve a la Home, que a su vez
 * lleva a cada usuario con sesión a su propia página principal.
 */
export function rolGuard(rol: RolUsuario): CanActivateFn {
  return () => {
    const sesionService = inject(SesionService);
    return sesionService.tieneRol(rol) ? true : inject(Router).createUrlTree(['/']);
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
