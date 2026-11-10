/*
 * HU-04 y HU-10: las páginas "Mis direcciones" (/perfil/direcciones) y "Mis métodos de pago"
 * (/perfil/metodos-pago) solo son para clientes.
 * El backend también lo comprueba (403 a vendedores y administradores, 401 sin sesión).
 *
 * Cómo funcionan: RouterTestingHarness simula la navegación del navegador a una URL con las rutas reales
 * de pages/cliente/cliente.routes.ts, y se mira en qué URL acaba el usuario según su rol.
 */
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { URL_DIRECCIONES } from '../../services/identidad/direccion.service';
import { URL_METODOS_PAGO } from '../../services/identidad/metodo-pago.service';
import { SesionService } from '../../services/identidad/sesion.service';
import { RolUsuario } from '../../types/usuario';
import { RUTAS_CLIENTE } from './cliente.routes';

// Angular exige que cada ruta tenga un componente (si no, NG04014): para la prueba basta una página vacía
@Component({ template: '' })
class PaginaDestino {}

describe('Rutas del cliente (HU-04 y HU-10)', () => {
  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([{ path: '', component: PaginaDestino }, ...RUTAS_CLIENTE]),
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    });
  });

  afterEach(() => localStorage.clear());

  /** Guarda en el navegador una sesión del rol indicado. */
  function iniciarSesion(rol: RolUsuario): void {
    TestBed.inject(SesionService).guardarSesion({ email: 'u@esibuy.es', nombre: 'Laura', rol, token: 'token' });
  }

  /** Intenta abrir "Mis direcciones" y devuelve el arnés para inspeccionar la página mostrada. */
  async function abrirMisDirecciones(): Promise<RouterTestingHarness> {
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/perfil/direcciones');
    harness.detectChanges();
    return harness;
  }

  it('un cliente entra en "Mis direcciones" y la página pide sus direcciones', async () => {
    iniciarSesion('CLIENTE');
    const harness = await abrirMisDirecciones();

    expect(TestBed.inject(Router).url).toBe('/perfil/direcciones');
    TestBed.inject(HttpTestingController).expectOne(URL_DIRECCIONES).flush([]);
    harness.detectChanges();
    expect(harness.routeNativeElement?.querySelector('h1')?.textContent).toContain('Mis direcciones');
  });

  it('un vendedor no puede entrar: vuelve al inicio', async () => {
    iniciarSesion('VENDEDOR');
    await abrirMisDirecciones();

    expect(TestBed.inject(Router).url).toBe('/');
    TestBed.inject(HttpTestingController).expectNone(URL_DIRECCIONES);
  });

  it('sin sesión tampoco se puede entrar', async () => {
    await abrirMisDirecciones();

    expect(TestBed.inject(Router).url).toBe('/');
    TestBed.inject(HttpTestingController).expectNone(URL_DIRECCIONES);
  });

  // ---- HU-10: "Mis métodos de pago" ----

  /** Intenta abrir "Mis métodos de pago" y devuelve el arnés para inspeccionar la página mostrada. */
  async function abrirMisMetodosPago(): Promise<RouterTestingHarness> {
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/perfil/metodos-pago');
    harness.detectChanges();
    return harness;
  }

  it('HU-10: un cliente entra en "Mis métodos de pago" y la página pide sus métodos', async () => {
    iniciarSesion('CLIENTE');
    const harness = await abrirMisMetodosPago();

    expect(TestBed.inject(Router).url).toBe('/perfil/metodos-pago');
    TestBed.inject(HttpTestingController).expectOne(URL_METODOS_PAGO).flush([]);
    harness.detectChanges();
    expect(harness.routeNativeElement?.querySelector('h1')?.textContent).toContain('Mis métodos de pago');
  });

  it('HU-10: un administrador no puede entrar en "Mis métodos de pago": vuelve al inicio', async () => {
    iniciarSesion('ADMIN');
    await abrirMisMetodosPago();

    expect(TestBed.inject(Router).url).toBe('/');
    TestBed.inject(HttpTestingController).expectNone(URL_METODOS_PAGO);
  });

  it('HU-10: sin sesión tampoco se puede entrar en "Mis métodos de pago"', async () => {
    await abrirMisMetodosPago();

    expect(TestBed.inject(Router).url).toBe('/');
    TestBed.inject(HttpTestingController).expectNone(URL_METODOS_PAGO);
  });
});

describe('Rutas del cliente: ubicación en la cabecera', () => {
  it('las dos páginas cuelgan de "Mi perfil" ("Inicio / Mi perfil / Mis direcciones")', () => {
    for (const ruta of RUTAS_CLIENTE) {
      expect(ruta.data?.['padre']).toEqual({ menu: 'Mi perfil', ruta: '/perfil' });
    }
  });
});
