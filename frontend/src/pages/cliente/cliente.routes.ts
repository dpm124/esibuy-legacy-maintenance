import { Routes } from '@angular/router';
import { rolGuard } from '../../app/guards/admin.guard';
import { DireccionesComponent } from './direcciones/direcciones.component';
import { MetodosPagoComponent } from './metodos-pago/metodos-pago.component';
import { AlertasComponent } from './alertas/alertas.component';

/**
 * Páginas del perfil que solo tiene el cliente: direcciones (HU-04 y HU-05), métodos de pago
 * (HU-10 y HU-11) y alertas de producto nuevo (HDU 292). Se añaden dentro de AppShell en app/app.routes.ts.
 *
 * Por qué un archivo aparte: así las HU del cliente añaden aquí sus rutas y casi no tocan
 * app.routes.ts, que es un archivo compartido por el equipo entero (menos conflictos al mergear).
 * Por qué /perfil/...: en la reunión se decidió que direcciones y métodos de pago son opciones
 * del perfil del cliente. La página del perfil (HU-03) solo tendrá que enlazar con estas rutas.
 */
/** Página de la que cuelgan todas: se entra desde "Mi perfil" y la cabecera lo enseña en su ruta. */
const PERFIL = { menu: 'Mi perfil', ruta: '/perfil' };

export const RUTAS_CLIENTE: Routes = [
  {
    path: 'perfil/direcciones',
    component: DireccionesComponent,
    // Solo entra un usuario con sesión de CLIENTE; el resto vuelve al inicio
    canActivate: [rolGuard('CLIENTE')],
    // Texto de la pestaña del navegador
    title: 'Mis direcciones | ESIBuy',
    // "menu" y "padre" son lo que la cabecera muestra en la ruta "Inicio / Mi perfil / Mis direcciones"
    data: { menu: 'Mis direcciones', rol: 'CLIENTE', padre: PERFIL },
  },
  {
    // HU-10: consultar métodos de pago (misma protección y mismo tipo de datos que las direcciones)
    path: 'perfil/metodos-pago',
    component: MetodosPagoComponent,
    canActivate: [rolGuard('CLIENTE')],
    title: 'Mis métodos de pago | ESIBuy',
    data: { menu: 'Mis métodos de pago', rol: 'CLIENTE', padre: PERFIL },
  },
  {
    // HDU 292: alertas de producto nuevo en las categorías favoritas del cliente
    path: 'perfil/alertas',
    component: AlertasComponent,
    canActivate: [rolGuard('CLIENTE')],
    title: 'Mis alertas | ESIBuy',
    data: { menu: 'Mis alertas', rol: 'CLIENTE', padre: PERFIL },
  },
];
