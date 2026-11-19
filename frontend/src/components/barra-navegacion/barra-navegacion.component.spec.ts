/*
 * TDD · HU-07 Cierre de sesión — pruebas del frontend (cabecera)
 *
 * Criterios de aceptación de la HU-07 y prueba que los comprueba:
 *  1. "El usuario podrá cerrar su sesión desde la aplicación cuando lo desee"
 *       → 'pide confirmación antes de cerrar la sesión', 'al cancelar…', 'al confirmar…'
 *         ("Cerrar sesión" está en el menú de la cuenta; sus pruebas, en menu-cuenta.component.spec.ts)
 *  2. "El usuario es redirigido a la pantalla de inicio"
 *       → 'al confirmar invalida el token, borra la sesión, vuelve al inicio y lo confirma con un aviso'
 *  3. "Deberá iniciar sesión de nuevo con sus credenciales para volver a acceder"
 *       → aquí: la sesión del navegador se borra y se envía el token al backend para invalidarlo;
 *         en el backend lo comprueban las pruebas TDD de backend/src/test/java/esibuy/TDD/HU-07_CódigoTDD.java
 *
 * Las pruebas del servicio de sesión del navegador están en src/services/identidad/sesion.service.spec.ts.
 */
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Component } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, Routes, provideRouter } from '@angular/router';
import { SesionService, URL_CERRAR_SESION } from '../../services/identidad/sesion.service';
import { AlertaService, URL_ALERTAS } from '../../services/tienda/alerta.service';
import { AlertaProductoNuevo } from '../../types/alerta';
import { BarraNavegacionComponent } from './barra-navegacion.component';

// Angular exige que cada ruta tenga un componente (si no, NG04014): para la prueba basta una página vacía
@Component({ template: '' })
class PaginaVacia {}

const RUTAS_PRUEBA: Routes = [
  { path: '', component: PaginaVacia, title: 'ESIBuy' },
  { path: 'iniciar-sesion', component: PaginaVacia, title: 'Iniciar sesión | ESIBuy' },
  { path: 'registro', component: PaginaVacia, title: 'Crear cuenta | ESIBuy' },
  { path: 'cuenta-inactiva', component: PaginaVacia, title: 'Cuenta pendiente | ESIBuy' },
  { path: 'panel-admin', component: PaginaVacia, title: 'Panel de control | ESIBuy', data: { menu: 'Panel de control' } },
  { path: 'catalogo', component: PaginaVacia, title: 'Catálogo | ESIBuy', data: { menu: 'Catálogo' } },
  {
    path: 'perfil/direcciones',
    component: PaginaVacia,
    title: 'Mis direcciones | ESIBuy',
    data: { menu: 'Mis direcciones', padre: { menu: 'Mi perfil', ruta: '/perfil' } },
  },
];

describe('BarraNavegacionComponent (HU-07)', () => {
  let fixture: ComponentFixture<BarraNavegacionComponent>;
  let elemento: HTMLElement;

  beforeEach(async () => {
    localStorage.clear();
    await TestBed.configureTestingModule({
      imports: [BarraNavegacionComponent],
      providers: [provideRouter(RUTAS_PRUEBA), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
  });

  async function crear(ruta: string): Promise<void> {
    await TestBed.inject(Router).navigateByUrl(ruta);
    fixture = TestBed.createComponent(BarraNavegacionComponent);
    elemento = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
  }

  function iniciarSesionComoAdmin(): SesionService {
    const sesionService = TestBed.inject(SesionService);
    sesionService.guardarSesion({ email: 'a@esibuy.es', nombre: 'Ana', rol: 'ADMIN', token: 'token-ana' });
    return sesionService;
  }

  function pulsar(selector: string): void {
    (elemento.querySelector(selector) as HTMLButtonElement).click();
    fixture.detectChanges();
  }

  /** "Cerrar sesión" está dentro del menú de la cuenta: primero se abre el menú y luego se elige la opción. */
  function elegirCerrarSesion(): void {
    pulsar('.boton-cuenta');
    pulsar('.opcion-cerrar-sesion');
  }

  it('muestra la ubicación y el acceso complementario en las rutas públicas', async () => {
    // Login y registro no llevan esta cabecera (tienen la suya): se prueba con otra página pública
    await crear('/cuenta-inactiva');
    expect(elemento.querySelector('.brand')?.textContent).toContain('ESIBuy');
    expect(elemento.querySelector('.estado-navegacion')?.textContent).toContain('Cuenta pendiente');
    expect(elemento.querySelector('.enlace-invitado')?.getAttribute('href')).toBe('/iniciar-sesion');
    expect(elemento.querySelector('app-menu-cuenta')).toBeNull();
  });

  it('no muestra la cabecera en Home', async () => {
    await crear('/');
    expect(elemento.querySelector('.global-header')).toBeNull();
  });

  it('no muestra la cabecera en el login ni en el registro', async () => {
    await crear('/iniciar-sesion');
    expect(elemento.querySelector('.global-header')).toBeNull();
    await crear('/registro');
    expect(elemento.querySelector('.global-header')).toBeNull();
  });

  it('muestra el perfil y la ruta activa para un usuario autenticado', async () => {
    iniciarSesionComoAdmin();
    await crear('/panel-admin');
    expect(elemento.querySelector('.estado-navegacion')?.textContent).toContain('Panel de control');
    expect(elemento.querySelector('.datos-usuario')?.textContent).toContain('Ana');
    expect(elemento.querySelector('.rol')?.textContent).toContain('Administrador');
    // "Cerrar sesión" ya no es un botón suelto de la cabecera: está en el menú de la cuenta
    pulsar('.boton-cuenta');
    expect(elemento.querySelector('.opcion-cerrar-sesion')?.textContent).toContain('Cerrar sesión');
  });

  it('en las páginas del perfil la ruta enseña la página padre: "Inicio / Mi perfil / Mis direcciones"', async () => {
    TestBed.inject(SesionService).guardarSesion({ email: 'l@esibuy.es', nombre: 'Laura', rol: 'CLIENTE', token: 't' });
    await crear('/perfil/direcciones');

    // Angular quita los espacios entre etiquetas (la separación en pantalla la da el "gap" del CSS),
    // así que se lee el texto de cada parte de la ruta y se une con espacios
    const partes = Array.from(elemento.querySelector('.estado-navegacion')?.children ?? []);
    const ruta = partes.map((parte) => parte.textContent?.trim()).join(' ');
    expect(ruta).toBe('Inicio / Mi perfil / Mis direcciones');
    expect(elemento.querySelector('.enlace-padre')?.getAttribute('href')).toBe('/perfil');
  });

  it('las páginas sin padre siguen enseñando solo "Inicio / página"', async () => {
    iniciarSesionComoAdmin();
    await crear('/panel-admin');

    expect(elemento.querySelector('.enlace-padre')).toBeNull();
  });

  it('un cliente tiene en el menú de la cuenta "Gestionar mi perfil" (desde ahí entra a sus direcciones y métodos de pago)', async () => {
    TestBed.inject(SesionService).guardarSesion({ email: 'l@esibuy.es', nombre: 'Laura', rol: 'CLIENTE', token: 't' });
    await crear('/catalogo');

    pulsar('.boton-cuenta');

    const enlace = elemento.querySelector('.opcion-perfil');
    expect(enlace?.getAttribute('href')).toBe('/perfil');
    expect(enlace?.textContent).toContain('Gestionar mi perfil');
  });

  it('los demás roles no tienen "Gestionar mi perfil" en el menú de la cuenta', async () => {
    iniciarSesionComoAdmin();
    await crear('/panel-admin');

    pulsar('.boton-cuenta');

    expect(elemento.querySelector('.opcion-perfil')).toBeNull();
    expect(elemento.querySelector('.opcion-cerrar-sesion')).not.toBeNull();
  });

  it('pide confirmación antes de cerrar la sesión', async () => {
    const sesionService = iniciarSesionComoAdmin();
    await crear('/panel-admin');

    elegirCerrarSesion();

    expect(elemento.querySelector('app-dialogo-confirmacion')?.textContent).toContain(
      '¿Estás seguro de que quieres cerrar sesión?',
    );
    expect(sesionService.estaAutenticado()).toBe(true);
  });

  it('al cancelar se cierra el aviso y la sesión sigue abierta', async () => {
    const sesionService = iniciarSesionComoAdmin();
    await crear('/panel-admin');
    elegirCerrarSesion();

    pulsar('app-dialogo-confirmacion .secondary-button');

    expect(elemento.querySelector('app-dialogo-confirmacion')).toBeNull();
    expect(sesionService.estaAutenticado()).toBe(true);
  });

  it('al confirmar invalida el token, borra la sesión, vuelve al inicio y lo confirma con un aviso', async () => {
    const sesionService = iniciarSesionComoAdmin();
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    await crear('/panel-admin');
    elegirCerrarSesion();

    pulsar('.boton-confirmar');

    const peticion = TestBed.inject(HttpTestingController).expectOne(URL_CERRAR_SESION);
    expect(peticion.request.headers.get('Authorization')).toBe('Bearer token-ana');
    peticion.flush(null, { status: 204, statusText: 'No Content' });
    expect(sesionService.estaAutenticado()).toBe(false);
    expect(navegar).toHaveBeenCalledWith(['/']);
    expect(elemento.querySelector('app-menu-cuenta')).toBeNull();
    expect(elemento.querySelector('app-dialogo-confirmacion')).toBeNull();
    expect(elemento.querySelector('.aviso-cierre')?.textContent).toContain('Has cerrado sesión correctamente');
  });

  it('el aviso de sesión cerrada se puede ocultar', async () => {
    iniciarSesionComoAdmin();
    vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    await crear('/panel-admin');
    elegirCerrarSesion();
    pulsar('.boton-confirmar');

    pulsar('.cerrar-aviso');

    expect(elemento.querySelector('.aviso-cierre')).toBeNull();
  });
});

describe('BarraNavegacionComponent: campana de alertas (HDU 292)', () => {
  let fixture: ComponentFixture<BarraNavegacionComponent>;
  let elemento: HTMLElement;
  let http: HttpTestingController;

  const ALERTAS: AlertaProductoNuevo[] = [
    { id: 'a1', productoId: 'p1', nombreProducto: 'Auriculares', categoria: 'Audio', fecha: '2026-11-18T12:00:00Z', leida: false },
    { id: 'a2', productoId: 'p2', nombreProducto: 'Teclado', categoria: 'Informática', fecha: '2026-11-17T12:00:00Z', leida: false },
    { id: 'a3', productoId: 'p3', nombreProducto: 'Ratón', categoria: 'Informática', fecha: '2026-11-16T12:00:00Z', leida: true },
  ];

  beforeEach(async () => {
    localStorage.clear();
    await TestBed.configureTestingModule({
      imports: [BarraNavegacionComponent],
      providers: [
        provideRouter([...RUTAS_PRUEBA, { path: 'perfil/alertas', component: PaginaVacia, title: 'Mis alertas | ESIBuy' }]),
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
  });

  function iniciarSesion(rol: 'CLIENTE' | 'ADMIN'): void {
    TestBed.inject(SesionService).guardarSesion({ email: 'u@esibuy.es', nombre: 'Laura', rol, token: 'token' });
  }

  async function crear(ruta: string): Promise<void> {
    await TestBed.inject(Router).navigateByUrl(ruta);
    fixture = TestBed.createComponent(BarraNavegacionComponent);
    elemento = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
  }

  it('un cliente tiene la campana, que lleva a "Mis alertas", y al iniciar la cabecera pide sus alertas', async () => {
    iniciarSesion('CLIENTE');
    await crear('/catalogo');

    const peticion = http.expectOne(URL_ALERTAS);
    expect(peticion.request.method).toBe('GET');
    peticion.flush([]);
    fixture.detectChanges();

    expect(elemento.querySelector('.boton-alertas')?.getAttribute('href')).toBe('/perfil/alertas');
  });

  it('la campana enseña cuántas alertas están sin leer y lo dice también en su etiqueta', async () => {
    iniciarSesion('CLIENTE');
    await crear('/catalogo');

    http.expectOne(URL_ALERTAS).flush(ALERTAS);
    fixture.detectChanges();

    expect(elemento.querySelector('.alertas-contador')?.textContent?.trim()).toBe('2');
    expect(elemento.querySelector('.boton-alertas')?.getAttribute('aria-label')).toBe('Ver mis alertas, 2 sin leer');
  });

  it('sin alertas pendientes la campana no lleva número', async () => {
    iniciarSesion('CLIENTE');
    await crear('/catalogo');

    http.expectOne(URL_ALERTAS).flush([ALERTAS[2]]);
    fixture.detectChanges();

    expect(elemento.querySelector('.alertas-contador')).toBeNull();
    expect(elemento.querySelector('.boton-alertas')?.getAttribute('aria-label')).toBe('Ver mis alertas');
  });

  it('al navegar vuelve a pedir las alertas para avisar de los productos nuevos sin recargar', async () => {
    iniciarSesion('CLIENTE');
    await crear('/catalogo');
    http.expectOne(URL_ALERTAS).flush([]);
    fixture.detectChanges();
    expect(elemento.querySelector('.alertas-contador')).toBeNull();

    await TestBed.inject(Router).navigateByUrl('/perfil/alertas');
    http.expectOne(URL_ALERTAS).flush(ALERTAS);
    fixture.detectChanges();

    expect(elemento.querySelector('.alertas-contador')?.textContent?.trim()).toBe('2');
  });

  it('un administrador no tiene campana ni pide alertas', async () => {
    iniciarSesion('ADMIN');
    await crear('/panel-admin');

    expect(elemento.querySelector('.boton-alertas')).toBeNull();
    http.expectNone(URL_ALERTAS);
  });

  it('al cerrar la sesión se olvidan las alertas del cliente', async () => {
    iniciarSesion('CLIENTE');
    await crear('/catalogo');
    http.expectOne(URL_ALERTAS).flush(ALERTAS);
    fixture.detectChanges();
    expect(elemento.querySelector('.alertas-contador')).not.toBeNull();

    TestBed.inject(SesionService).cerrarSesion();
    fixture.detectChanges();

    expect(elemento.querySelector('.boton-alertas')).toBeNull();
    expect(TestBed.inject(AlertaService).alertas()).toEqual([]);
  });
});
