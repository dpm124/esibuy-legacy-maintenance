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
import { SesionService, URL_SESION_ACTUAL } from '../../services/identidad/sesion.service';
import { URL_ALERTAS } from '../../services/tienda/alerta.service';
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
        provideRouter([
          { path: '', component: PaginaDestino },
          { path: 'iniciar-sesion', component: PaginaDestino },
          ...RUTAS_CLIENTE,
        ]),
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

  /**
   * Abre una ruta como lo haría el navegador. El guard pregunta al servidor si la sesión es real,
   * así que, si hay sesión, se espera a esa petición y se contesta con el rol que tiene la cuenta.
   */
  async function abrirRuta(url: string, rolEnServidor?: RolUsuario): Promise<RouterTestingHarness> {
    const harness = await RouterTestingHarness.create();
    const navegacion = harness.navigateByUrl(url);
    if (rolEnServidor) {
      await vi.waitFor(() =>
        TestBed.inject(HttpTestingController)
          .expectOne(URL_SESION_ACTUAL)
          .flush({ usuarioId: 'u-1', rol: rolEnServidor, fechaExpiracion: '2030-01-01T00:00:00Z' }),
      );
    }
    await navegacion;
    harness.detectChanges();
    return harness;
  }

  it('un cliente entra en "Mis direcciones" y la página pide sus direcciones', async () => {
    iniciarSesion('CLIENTE');
    const harness = await abrirRuta('/perfil/direcciones', 'CLIENTE');

    expect(TestBed.inject(Router).url).toBe('/perfil/direcciones');
    TestBed.inject(HttpTestingController).expectOne(URL_DIRECCIONES).flush([]);
    harness.detectChanges();
    expect(harness.routeNativeElement?.querySelector('h1')?.textContent).toContain('Mis direcciones');
  });

  it('un vendedor no puede entrar: vuelve al inicio', async () => {
    iniciarSesion('VENDEDOR');
    await abrirRuta('/perfil/direcciones', 'VENDEDOR');

    expect(TestBed.inject(Router).url).toBe('/');
    TestBed.inject(HttpTestingController).expectNone(URL_DIRECCIONES);
  });

  it('sin sesión tampoco se puede entrar: va al inicio de sesión', async () => {
    await abrirRuta('/perfil/direcciones');

    expect(TestBed.inject(Router).url).toBe('/iniciar-sesion');
    TestBed.inject(HttpTestingController).expectNone(URL_DIRECCIONES);
  });

  // ---- HU-10: "Mis métodos de pago" ----

  it('HU-10: un cliente entra en "Mis métodos de pago" y la página pide sus métodos', async () => {
    iniciarSesion('CLIENTE');
    const harness = await abrirRuta('/perfil/metodos-pago', 'CLIENTE');

    expect(TestBed.inject(Router).url).toBe('/perfil/metodos-pago');
    TestBed.inject(HttpTestingController).expectOne(URL_METODOS_PAGO).flush([]);
    harness.detectChanges();
    expect(harness.routeNativeElement?.querySelector('h1')?.textContent).toContain('Mis métodos de pago');
  });

  it('HU-10: un administrador no puede entrar en "Mis métodos de pago": vuelve al inicio', async () => {
    iniciarSesion('ADMIN');
    await abrirRuta('/perfil/metodos-pago', 'ADMIN');

    expect(TestBed.inject(Router).url).toBe('/');
    TestBed.inject(HttpTestingController).expectNone(URL_METODOS_PAGO);
  });

  it('HU-10: sin sesión tampoco se puede entrar en "Mis métodos de pago"', async () => {
    await abrirRuta('/perfil/metodos-pago');

    expect(TestBed.inject(Router).url).toBe('/iniciar-sesion');
    TestBed.inject(HttpTestingController).expectNone(URL_METODOS_PAGO);
  });

  // ---- HDU 292: "Mis alertas" ----

  it('HDU 292: un cliente entra en "Mis alertas" y la página pide sus alertas', async () => {
    iniciarSesion('CLIENTE');
    const harness = await abrirRuta('/perfil/alertas', 'CLIENTE');

    expect(TestBed.inject(Router).url).toBe('/perfil/alertas');
    TestBed.inject(HttpTestingController).expectOne(URL_ALERTAS).flush([]);
    harness.detectChanges();
    expect(harness.routeNativeElement?.querySelector('h1')?.textContent).toContain('Mis alertas');
  });

  it('HDU 292: un vendedor no puede entrar en "Mis alertas": vuelve al inicio', async () => {
    iniciarSesion('VENDEDOR');
    await abrirRuta('/perfil/alertas', 'VENDEDOR');

    expect(TestBed.inject(Router).url).toBe('/');
    TestBed.inject(HttpTestingController).expectNone(URL_ALERTAS);
  });

  it('HDU 292: sin sesión tampoco se puede entrar en "Mis alertas"', async () => {
    await abrirRuta('/perfil/alertas');

    expect(TestBed.inject(Router).url).toBe('/iniciar-sesion');
    TestBed.inject(HttpTestingController).expectNone(URL_ALERTAS);
  });
});

describe('Rutas del cliente: ubicación en la cabecera', () => {
  it('todas las páginas cuelgan de "Mi perfil" ("Inicio / Mi perfil / Mis direcciones")', () => {
    for (const ruta of RUTAS_CLIENTE) {
      expect(ruta.data?.['padre']).toEqual({ menu: 'Mi perfil', ruta: '/perfil' });
    }
  });
});
