import { Routes } from '@angular/router';

import { AppShell } from '../components/app-shell/app-shell';
import { RUTAS_HOME } from '../pages/home/home.routes';
import { RUTAS_CLIENTE } from '../pages/cliente/cliente.routes';
import { InicioSesionPage } from '../pages/inicio-sesion/inicio-sesion.page';
import { Catalogo } from '../pages/catalogo/catalogo';
import { CuentaInactiva } from '../pages/cuenta-inactiva/cuenta-inactiva';
import { DetalleProducto } from '../pages/detalle-producto/detalle-producto';
import { EditarProducto } from '../pages/editar-producto/editar-producto';
import { Perfil } from '../pages/perfil/perfil';
import { VendedorProductos } from '../pages/vendedor-productos/vendedor-productos';
import { adminGuard, rolGuard, soloVisitantesGuard } from './guards/admin.guard';
import { Cesta } from '../pages/cesta/cesta';
import { MisListas } from '../pages/mis-listas/mis-listas';

import { Registro } from '../pages/registro/registro';
import { PedidoNuevo } from '../pages/pedido-nuevo/pedido-nuevo';
import { PedidoPago } from '../pages/pedido-pago/pedido-pago';
import { MisPedidos } from '../pages/mis-pedidos/mis-pedidos';
import { VendedorPedidos } from '../pages/vendedor-pedidos/vendedor-pedidos';
import { VendedorHistorial } from '../pages/vendedor-historial/vendedor-historial';
import { VendedorValoraciones } from '../pages/vendedor-valoraciones/vendedor-valoraciones';

import { RecuperarContrasenaPage } from '../pages/recuperar-contrasena/recuperar-contrasena.page';
import { RestablecerContrasenaPage } from '../pages/restablecer-contrasena/restablecer-contrasena.page';

import { VendedorMiCuenta } from '../pages/vendedor-mi-cuenta/vendedor-mi-cuenta';

/*
 * Recorrido de la aplicación:
 *   Home (HU-00)  →  Iniciar sesión / Registrarse
 *   Login correcto → página principal según el rol:
 *     ADMIN    → /panel-admin        Panel de control con pestañas Usuarios, Categorías (HU-26) y Productos (catálogo)
 *     VENDEDOR → /vendedor/productos Mis productos
 *     CLIENTE  → /catalogo           (y /perfil: consultar y modificar sus datos, HU-03 y HU-35)
 *                                    Desde su perfil: Mis direcciones (HU-04) → /perfil/direcciones
 *                                    y Mis métodos de pago (HU-10) → /perfil/metodos-pago
 *   Cerrar sesión (HU-07) desde la cabecera global → vuelta a la Home.
 * La cabecera muestra el título de la ruta activa, salvo en Home.
 */
export const routes: Routes = [
  ...RUTAS_HOME,

  // Páginas públicas que también comparten la cabecera global.
  {
    path: 'iniciar-sesion',
    component: InicioSesionPage,
    canActivate: [soloVisitantesGuard],
    title: 'Iniciar sesión | ESIBuy',
  },
  {
    path: 'registro',
    component: Registro,
    canActivate: [soloVisitantesGuard],
    title: 'Crear cuenta | ESIBuy',
  },

  {
    path: 'recuperar-contrasena',
    component: RecuperarContrasenaPage,
    title: 'Recuperar contraseña | ESIBuy',
  },
  {
    path: 'restablecer-contrasena',
    component: RestablecerContrasenaPage,
    title: 'Restablecer contraseña | ESIBuy',
  },

  // Páginas que comparten el layout de contenido.
  {
    path: '',
    component: AppShell,
    children: [
      { path: 'vendedor/productos/nuevo', redirectTo: 'vendedor/productos', pathMatch: 'full' },
      {
        path: 'panel-admin',
        loadComponent: () =>
          import('../pages/admin/usuarios/panel-usuarios').then((modulo) => modulo.PanelUsuarios),
        canActivate: [adminGuard],
        title: 'Panel de control | ESIBuy',
        data: { menu: 'Panel de control', rol: 'ADMIN' },
      },
      {
        path: 'vendedor/productos',
        component: VendedorProductos,
        canActivate: [rolGuard('VENDEDOR')],
        title: 'Mis productos | ESIBuy',
        data: { menu: 'Mis productos', rol: 'VENDEDOR' },
      },
      {
        path: 'vendedor/mi-cuenta',
        component: VendedorMiCuenta,
        canActivate: [rolGuard('VENDEDOR')],
        title: 'Mi cuenta | ESIBuy',
        data: { menu: 'Mi cuenta', rol: 'VENDEDOR' },
      },
      {
        path: 'vendedor/productos/:id/editar',
        component: EditarProducto,
        canActivate: [rolGuard('VENDEDOR')],
        title: 'Modificar producto | ESIBuy',
        data: { menu: 'Mis productos', rol: 'VENDEDOR' },
      },
      {
        path: 'vendedor/productos/:id',
        component: DetalleProducto,
        canActivate: [rolGuard('VENDEDOR')],
        title: 'Detalle del producto | ESIBuy',
        data: { menu: 'Mis productos', rol: 'VENDEDOR' },
      },
      {
        path: 'vendedor/pedidos',
        component: VendedorPedidos,
        canActivate: [rolGuard('VENDEDOR')],
        title: 'Pedidos por tramitar | ESIBuy',
        data: { menu: 'Pedidos por tramitar', rol: 'VENDEDOR' },
      },
      {
        path: 'vendedor/valoraciones',
        component: VendedorValoraciones,
        canActivate: [rolGuard('VENDEDOR')],
        title: 'Valoraciones | ESIBuy',
        data: { menu: 'Valoraciones', rol: 'VENDEDOR' },
      },
      {
        path: 'vendedor/estadisticas',
        loadComponent: () =>
          import('../pages/vendedor-estadisticas/vendedor-estadisticas')
            .then((pagina) => pagina.VendedorEstadisticas),
        canActivate: [rolGuard('VENDEDOR')],
        title: 'Estadísticas de ventas | ESIBuy',
        data: { menu: 'Estadísticas', rol: 'VENDEDOR' },
      },
      {
        path: 'catalogo',
        component: Catalogo,
        canActivate: [rolGuard('CLIENTE')],
        title: 'Catálogo | ESIBuy',
        data: { menu: 'Catálogo', rol: 'CLIENTE' },
      },
      {
        path: 'catalogo/detalle-producto/:id',
        component: DetalleProducto,
        canActivate: [rolGuard('CLIENTE')],
        title: 'Detalle del producto | ESIBuy',
        data: { menu: 'Catálogo', rol: 'CLIENTE' },
      },
      {
        path: 'cesta',
        component: Cesta,
        canActivate: [rolGuard('CLIENTE')],
        title: 'Mi cesta | ESIBuy',
        data: { menu: 'Mi cesta', rol: 'CLIENTE' },
      },
      {
        path: 'pedido/:id/detalles',
        component: PedidoNuevo,
        canActivate: [rolGuard('CLIENTE')],
        title: 'Detalles del pedido | ESIBuy',
        data: { menu: 'Detalles del pedido', rol: 'CLIENTE' },
      },
      {
        path: 'pedido/:id/pago',
        component: PedidoPago,
        canActivate: [rolGuard('CLIENTE')],
        title: 'Pago | ESIBuy',
        data: { menu: 'Pago', rol: 'CLIENTE' },
      },
      {
        path: 'mis-pedidos',
        component: MisPedidos,
        canActivate: [rolGuard('CLIENTE')],
        title: 'Mis pedidos | ESIBuy',
        data: { menu: 'Mis pedidos', rol: 'CLIENTE' },
      },
      {
        path: 'perfil',
        component: Perfil,
        canActivate: [rolGuard('CLIENTE')],
        title: 'Mi perfil | ESIBuy',
        data: { menu: 'Mi perfil', rol: 'CLIENTE' },
      },
      {
        path: 'vendedor/pedidos/historial',
        component: VendedorHistorial,
        canActivate: [rolGuard('VENDEDOR')],
        title: 'Historial de pedidos | ESIBuy',
        data: {
          menu: 'Historial de pedidos',
          rol: 'VENDEDOR',
          padre: { menu: 'Pedidos por tramitar', ruta: '/vendedor/pedidos' },
        },
      },

      // Listas de productos y Favoritos del cliente (HU-22, HU-24, HU-30)
      {
        path: 'mis-listas',
        component: MisListas,
        canActivate: [rolGuard('CLIENTE')],
        title: 'Mis listas | ESIBuy',
        data: { menu: 'Mis listas', rol: 'CLIENTE' },
      },

      // Páginas del perfil del cliente: direcciones (HU-04/05) y métodos de pago (HU-10/11), enlazadas desde /perfil
      ...RUTAS_CLIENTE,
      { path: 'cuenta-inactiva', component: CuentaInactiva, title: 'Cuenta pendiente | ESIBuy' },
    ],
  },

  // Direcciones antiguas: se mantienen para que ningún enlace se rompa
  { path: 'login', redirectTo: 'iniciar-sesion', pathMatch: 'full' },
  { path: 'home', redirectTo: '', pathMatch: 'full' },
  { path: 'admin/usuarios', redirectTo: 'panel-admin', pathMatch: 'full' },
  { path: 'admin/categorias', redirectTo: '/panel-admin?seccion=categorias', pathMatch: 'full' },
  { path: 'gestionar-productos', redirectTo: 'vendedor/productos', pathMatch: 'full' },
  { path: 'tienda/detalle-producto', redirectTo: 'catalogo', pathMatch: 'full' },
  { path: 'tienda', redirectTo: 'catalogo', pathMatch: 'full' },
  { path: 'mis-listas', redirectTo: 'mis-listas', pathMatch: 'full' },

  // Siempre el último
  { path: '**', redirectTo: '' },
];
