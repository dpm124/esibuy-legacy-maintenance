import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from '../../app/app.routes';
import { AppShell } from '../../components/app-shell/app-shell';
import { SesionService } from '../../services/identidad/sesion.service';
import { HomeComponent } from './home.component';
import { RUTAS_HOME } from './home.routes';

// Angular exige un componente en cada ruta: basta una página vacía para todos los destinos de la Home.
// Se usa una sola porque dos componentes de prueba sin selector generan el mismo identificador (aviso NG0912).
@Component({ template: '' })
class PaginaDestino {}

describe('HomeComponent (HU-00)', () => {
  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([
          ...RUTAS_HOME,
          { path: 'catalogo', component: PaginaDestino },
          { path: 'panel-admin', component: PaginaDestino },
        ]),
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    });
  });

  async function abrir(): Promise<HTMLElement> {
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/', HomeComponent);
    harness.detectChanges();
    return harness.routeNativeElement as HTMLElement;
  }

  function destinos(home: HTMLElement, selector: string): (string | null)[] {
    return Array.from(home.querySelectorAll(selector)).map((enlace) => enlace.getAttribute('href'));
  }

  it('es la página de la ruta raíz y muestra el mensaje principal de ESIBuy', async () => {
    const titulo = (await abrir()).querySelector('h1')?.textContent ?? '';

    expect(titulo).toContain('Compra mejor.');
    expect(titulo).toContain('Vende más.');
    expect(titulo).toContain('Todo en ESIBuy.');
  });

  it('sitúa la Home fuera del contenedor limitado de las demás páginas', () => {
    const rutaHome = routes.find((ruta) => ruta.component === HomeComponent);
    const shell = routes.find((ruta) => ruta.component === AppShell);

    expect(rutaHome?.path).toBe('');
    expect(rutaHome?.pathMatch).toBe('full');
    expect(shell?.children?.some((ruta) => ruta.component === HomeComponent)).toBe(false);
  });

  it('muestra la marca ESIBuy en la barra superior y enlaza con el inicio', async () => {
    const marca = (await abrir()).querySelector('.barra-home .marca');

    expect(marca?.textContent).toContain('ESIBuy');
    expect(marca?.getAttribute('href')).toBe('/');
  });

  it('ofrece los accesos a login y registro a un visitante desde la barra superior', async () => {
    expect(destinos(await abrir(), '.barra-acciones a')).toEqual(['/iniciar-sesion', '/registro']);
  });

  it('la portada invita a crear una cuenta y da acceso a quien ya la tiene', async () => {
    const home = await abrir();

    expect(destinos(home, '.hero-acciones a')).toEqual(['/registro', '/iniciar-sesion']);
    expect(home.querySelector('.hero-acciones .primary-button')?.textContent).toContain(
      'Crear una cuenta',
    );
  });

  it('todos los enlaces llevan a una página: no hay botones sin uso', async () => {
    const enlaces = Array.from((await abrir()).querySelectorAll('a'));

    expect(enlaces.length).toBe(5);
    enlaces.forEach((enlace) =>
      expect(enlace.getAttribute('href')).toMatch(/^\/(iniciar-sesion|registro)?$/),
    );
  });

  it('explica qué se puede hacer en ESIBuy', async () => {
    expect((await abrir()).querySelectorAll('.ventaja').length).toBe(3);
  });

  it('explica cómo empezar en tres pasos numerados', async () => {
    const pasos = (await abrir()).querySelectorAll('app-pasos-home .paso');

    expect(pasos.length).toBe(3);
    expect(
      Array.from(pasos).map((paso) => paso.querySelector('.numero-paso')?.textContent?.trim()),
    ).toEqual(['01', '02', '03']);
  });

  it('la ilustración es decorativa y los lectores de pantalla la ignoran', async () => {
    expect((await abrir()).querySelector('.hero-visual')?.getAttribute('aria-hidden')).toBe('true');
  });

  it('a quien ya ha iniciado sesión lo lleva a su página principal en lugar de mostrar la Home', async () => {
    TestBed.inject(SesionService).guardarSesion({
      email: 'a@esibuy.es',
      nombre: 'Ana',
      rol: 'CLIENTE',
    });
    const harness = await RouterTestingHarness.create();

    await harness.navigateByUrl('/');

    expect(TestBed.inject(Router).url).toBe('/catalogo');
  });
});
