import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, Router, RouterStateSnapshot, UrlTree, provideRouter } from '@angular/router';
import { Observable } from 'rxjs';
import { CLAVE_SESION, SesionService, URL_SESION_ACTUAL } from '../../services/identidad/sesion.service';
import { adminGuard, soloVisitantesGuard } from './admin.guard';

describe('adminGuard', () => {
  const ejecutarGuard = () =>
    TestBed.runInInjectionContext(() =>
      adminGuard({} as ActivatedRouteSnapshot, {} as RouterStateSnapshot),
    ) as Observable<boolean | UrlTree>;
  const ruta = (r: boolean | UrlTree | undefined) => TestBed.inject(Router).serializeUrl(r as UrlTree);

  beforeEach(() => {
    localStorage.clear();
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({ providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()] });
  });

  it('deja pasar a un administrador cuyo token valida el servidor', () => {
    TestBed.inject(SesionService).guardarSesion({
      email: 'a@esibuy.es',
      nombre: 'Ana',
      rol: 'ADMIN',
      token: 'token-valido',
    });
    let resultado: boolean | UrlTree | undefined;

    ejecutarGuard().subscribe((v) => (resultado = v));
    const peticion = TestBed.inject(HttpTestingController).expectOne(URL_SESION_ACTUAL);
    expect(peticion.request.headers.get('Authorization')).toBe('Bearer token-valido');
    peticion.flush({ usuarioId: 'u-1', rol: 'ADMIN', fechaExpiracion: '2030-01-01T00:00:00Z' });

    expect(resultado).toBe(true);
  });

  it('manda a la Home a un usuario con sesión real que no es administrador', () => {
    TestBed.inject(SesionService).guardarSesion({
      email: 'v@esibuy.es',
      nombre: 'Victor',
      rol: 'VENDEDOR',
      token: 'token-vendedor',
    });
    let resultado: boolean | UrlTree | undefined;

    ejecutarGuard().subscribe((v) => (resultado = v));
    TestBed.inject(HttpTestingController)
      .expectOne(URL_SESION_ACTUAL)
      .flush({ usuarioId: 'u-2', rol: 'VENDEDOR', fechaExpiracion: '2030-01-01T00:00:00Z' });

    expect(ruta(resultado)).toBe('/');
    expect(TestBed.inject(SesionService).estaAutenticado()).toBe(true);
  });

  it('manda al inicio de sesión a quien no tiene sesión', () => {
    let resultado: boolean | UrlTree | undefined;

    ejecutarGuard().subscribe((v) => (resultado = v));

    TestBed.inject(HttpTestingController).expectNone(URL_SESION_ACTUAL);
    expect(ruta(resultado)).toBe('/iniciar-sesion');
  });

  it('bloquea a quien se asigna el rol ADMIN en el navegador sin un token válido (PBI 362)', () => {
    localStorage.setItem(
      CLAVE_SESION,
      JSON.stringify({ email: 'hacker@esibuy.com', nombre: 'Atacante Admin', rol: 'ADMIN' }),
    );
    let resultado: boolean | UrlTree | undefined;

    ejecutarGuard().subscribe((v) => (resultado = v));

    TestBed.inject(HttpTestingController).expectNone(URL_SESION_ACTUAL);
    expect(ruta(resultado)).toBe('/iniciar-sesion');
    expect(localStorage.getItem(CLAVE_SESION)).toBeNull();
  });

  it('bloquea un token inventado aunque el navegador diga que es ADMIN (PBI 362)', () => {
    localStorage.setItem(
      CLAVE_SESION,
      JSON.stringify({ email: 'hacker@esibuy.com', nombre: 'Atacante', rol: 'ADMIN', token: 'token-falso' }),
    );
    let resultado: boolean | UrlTree | undefined;

    ejecutarGuard().subscribe((v) => (resultado = v));
    TestBed.inject(HttpTestingController)
      .expectOne(URL_SESION_ACTUAL)
      .flush({ estado: 401, mensaje: 'La sesión ha terminado' }, { status: 401, statusText: 'Unauthorized' });

    expect(ruta(resultado)).toBe('/iniciar-sesion');
    expect(localStorage.getItem(CLAVE_SESION)).toBeNull();
  });

  it('bloquea un token real de cliente con el rol cambiado a ADMIN en el navegador (PBI 362)', () => {
    localStorage.setItem(
      CLAVE_SESION,
      JSON.stringify({ email: 'c@esibuy.es', nombre: 'Carla', rol: 'ADMIN', token: 'token-de-cliente' }),
    );
    let resultado: boolean | UrlTree | undefined;

    ejecutarGuard().subscribe((v) => (resultado = v));
    TestBed.inject(HttpTestingController)
      .expectOne(URL_SESION_ACTUAL)
      .flush({ usuarioId: 'u-3', rol: 'CLIENTE', fechaExpiracion: '2030-01-01T00:00:00Z' });

    expect(ruta(resultado)).toBe('/iniciar-sesion');
    expect(localStorage.getItem(CLAVE_SESION)).toBeNull();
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
