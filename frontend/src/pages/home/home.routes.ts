import { Routes } from '@angular/router';
import { soloVisitantesGuard } from '../../app/guards/admin.guard';
import { HomeComponent } from './home.component';

/**
 * Rutas de la HU-00 (Home). Se añaden en app/app.routes.ts.
 * Con la sesión iniciada la Home no se muestra: soloVisitantesGuard lleva a la página principal del rol (T-00.8).
 */
export const RUTAS_HOME: Routes = [
  { path: '', pathMatch: 'full', component: HomeComponent, canActivate: [soloVisitantesGuard], title: 'ESIBuy' },
];
