import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, Router, RouterStateSnapshot, UrlTree, provideRouter } from '@angular/router';
import { SesionService } from '../../services/identidad/sesion.service';
import { adminGuard, soloVisitantesGuard } from './admin.guard';

describe('adminGuard', () => {
  const ejecutarGuard = () =>
    TestBed.runInInjectionContext(() => adminGuard({} as ActivatedRouteSnapshot, {} as RouterStateSnapshot));

  beforeEach(() => {
    localStorage.clear();
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({ providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()] });
  });

  it('deja pasar a un administrador', () => {
    TestBed.inject(SesionService).guardarSesion({ email: 'a@esibuy.es', nombre: 'Ana', rol: 'ADMIN' });
    expect(ejecutarGuard()).toBe(true);
  });

  it('manda a la Home a un usuario que no es administrador', () => {
    TestBed.inject(SesionService).guardarSesion({ email: 'v@esibuy.es', nombre: 'Victor', rol: 'VENDEDOR' });
    const resultado = ejecutarGuard() as UrlTree;
    expect(TestBed.inject(Router).serializeUrl(resultado)).toBe('/');
  });

  it('manda a la Home a quien ha cerrado sesión', () => {
    const resultado = ejecutarGuard() as UrlTree;
    expect(TestBed.inject(Router).serializeUrl(resultado)).toBe('/');
  });
});

describe('soloVisitantesGuard (Home, login y registro)', () => {
  const ejecutarGuard = () =>
    TestBed.runInInjectionContext(() => soloVisitantesGuard({} as ActivatedRouteSnapshot, {} as RouterStateSnapshot));

  beforeEach(() => {
    localStorage.clear();
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({ providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()] });
  });

  it('deja ver la página a quien no ha iniciado sesión', () => {
    expect(ejecutarGuard()).toBe(true);
  });

  it('lleva a cada rol a su página principal', () => {
    TestBed.inject(SesionService).guardarSesion({ email: 'v@esibuy.es', nombre: 'Victor', rol: 'VENDEDOR' });
    const resultado = ejecutarGuard() as UrlTree;
    expect(TestBed.inject(Router).serializeUrl(resultado)).toBe('/vendedor/productos');
  });
});
