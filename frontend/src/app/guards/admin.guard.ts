import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { map, of, switchMap } from 'rxjs';
import { SesionService } from '../../services/identidad/sesion.service';
import { RolUsuario } from '../../types/usuario';
import { AlertController } from '@ionic/angular'; // PARA ANDROID
import { Capacitor } from '@capacitor/core'; // PARA ANDROID

/**
 * Comprueba si la aplicación se está ejecutando en un dispositivo móvil
 * (en la app nativa o simulada en el navegador con ?movil=true).
 */
export function esDispositivoMovil(): boolean {
  return (
    Capacitor.isNativePlatform() ||
    (typeof window !== 'undefined' && window.location.search.includes('movil=true'))
  );
}
/**
 * Muestra una alerta nativa amigable con Ionic si un vendedor o admin intenta acceder desde el móvil.
 */
async function mostrarAvisoMovilSoloClientes(alertController: AlertController): Promise<void> {
  const alerta = await alertController.create({
    header: 'Acceso no disponible',
    subHeader: 'App exclusiva para clientes',
    message: 'Esta aplicación móvil está pensada únicamente para clientes (comprar, ver pedidos y alertas). Para gestionar ventas o administración, por favor accede desde un ordenador.',
    buttons: ['Entendido'],
    backdropDismiss: false,
  });
  await alerta.present();
}

/**
 * Solo deja entrar a usuarios con una sesión real de ese rol: la comprueba el servidor (PBI 362),
 * no basta con lo que haya guardado el navegador. Quien tiene sesión de otro rol vuelve a la Home,
 * que a su vez lleva a cada usuario con sesión a su propia página principal. Quien no tiene una
 * sesión real va al inicio de sesión.
 * 
 * NUEVO DE ANDROID: En la versión móvil, bloquea estrictamente los reoles ADMIN y VENDEDOR
 */
export function rolGuard(rol: RolUsuario): CanActivateFn {
  return () => {
    const sesionService = inject(SesionService);
    const router = inject(Router);
    const alertController = inject(AlertController);
    // Si estamos en el móvil y la ruta que se intenta abrir NO es de CLIENTE (es ADMIN o VENDEDOR):
    if (esDispositivoMovil() && rol !== 'CLIENTE') {
      return of(false).pipe(
        switchMap(async () => {
          await mostrarAvisoMovilSoloClientes(alertController);
          // Si tenía una sesión iniciada que no es de cliente, la limpiamos para evitar bucles
          if (sesionService.usuario()?.rol !== 'CLIENTE') {
            sesionService.cerrarSesion();
          }
          return router.createUrlTree(['/iniciar-sesion']);
        })
      );
    }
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
 * 
 * NUEVO ANDROID: Si la versión activa no es de cliente, se cierra para que no vaya al panel admin/vendedor
 */
export const soloVisitantesGuard: CanActivateFn = () => {
  const sesionService = inject(SesionService);
  const router = inject(Router);
  if (esDispositivoMovil() && sesionService.estaAutenticado() && sesionService.usuario()?.rol !== 'CLIENTE') {
    sesionService.cerrarSesion();
    return true;
  }
  return sesionService.estaAutenticado() ? router.parseUrl(sesionService.rutaPrincipal()) : true;
};
