import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { UsuarioSesion } from '../../types/usuario';
import { CLAVE_SESION, SesionService, URL_CERRAR_SESION, URL_SESION_ACTUAL } from './sesion.service';

const ADMIN: UsuarioSesion = { email: 'admin@esibuy.es', nombre: 'Ana', rol: 'ADMIN', token: 'token-secreto' };

describe('SesionService', () => {
  function crearServicio(): { servicio: SesionService; http: HttpTestingController } {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    return { servicio: TestBed.inject(SesionService), http: TestBed.inject(HttpTestingController) };
  }

  beforeEach(() => {
    localStorage.clear();
    TestBed.resetTestingModule();
  });

  it('no hay sesión si no hay nada guardado', () => {
    const { servicio } = crearServicio();
    expect(servicio.estaAutenticado()).toBe(false);
    expect(servicio.usuario()).toBeNull();
  });

  it('guardarSesion guarda el usuario y su token en localStorage y lo expone', () => {
    const { servicio } = crearServicio();

    servicio.guardarSesion(ADMIN);

    expect(servicio.estaAutenticado()).toBe(true);
    expect(servicio.tieneRol('ADMIN')).toBe(true);
    expect(JSON.parse(localStorage.getItem(CLAVE_SESION) ?? '{}')).toEqual(ADMIN);
  });

  it('recupera la sesión guardada al recargar la página', () => {
    localStorage.setItem(CLAVE_SESION, JSON.stringify(ADMIN));

    const { servicio } = crearServicio();

    expect(servicio.usuario()).toEqual(ADMIN);
  });

  it('cerrarSesion invalida el token en el backend y borra la sesión del navegador (HU-07)', () => {
    localStorage.setItem(CLAVE_SESION, JSON.stringify(ADMIN));
    const { servicio, http } = crearServicio();

    servicio.cerrarSesion();

    const peticion = http.expectOne(URL_CERRAR_SESION);
    expect(peticion.request.method).toBe('POST');
    expect(peticion.request.headers.get('Authorization')).toBe('Bearer token-secreto');
    peticion.flush(null, { status: 204, statusText: 'No Content' });
    expect(servicio.estaAutenticado()).toBe(false);
    expect(localStorage.getItem(CLAVE_SESION)).toBeNull();
    http.verify();
  });

  it('cierra la sesión local aunque el servidor no responda', () => {
    localStorage.setItem(CLAVE_SESION, JSON.stringify(ADMIN));
    const { servicio, http } = crearServicio();

    servicio.cerrarSesion();
    http.expectOne(URL_CERRAR_SESION).error(new ProgressEvent('error'));

    expect(servicio.estaAutenticado()).toBe(false);
  });

  it('sin token no llama al backend al cerrar sesión', () => {
    const { servicio, http } = crearServicio();
    servicio.guardarSesion({ email: 'a@esibuy.es', nombre: 'Ana', rol: 'ADMIN' });

    servicio.cerrarSesion();

    http.expectNone(URL_CERRAR_SESION);
    expect(servicio.estaAutenticado()).toBe(false);
  });

  it('ignora una sesión guardada corrupta o con un rol desconocido', () => {
    localStorage.setItem(CLAVE_SESION, '{no es json');
    expect(crearServicio().servicio.estaAutenticado()).toBe(false);

    TestBed.resetTestingModule();
    localStorage.setItem(CLAVE_SESION, JSON.stringify({ ...ADMIN, rol: 'SUPERUSUARIO' }));
    expect(crearServicio().servicio.estaAutenticado()).toBe(false);
  });

  it('ignora una sesión guardada a mano sin token, aunque diga que es ADMIN (PBI 362)', () => {
    localStorage.setItem(
      CLAVE_SESION,
      JSON.stringify({ email: 'hacker@esibuy.com', nombre: 'Atacante Admin', rol: 'ADMIN' }),
    );

    const { servicio } = crearServicio();

    expect(servicio.estaAutenticado()).toBe(false);
    expect(servicio.tieneRol('ADMIN')).toBe(false);
  });

  it('al abrir la aplicación borra la sesión guardada si el backend dice que ya no vale', () => {
    localStorage.setItem(CLAVE_SESION, JSON.stringify(ADMIN));
    const { servicio, http } = crearServicio();
    let avisado = false;

    servicio.verificarSesionGuardada(() => (avisado = true));
    const peticion = http.expectOne(URL_SESION_ACTUAL);
    expect(peticion.request.headers.get('Authorization')).toBe('Bearer token-secreto');
    peticion.flush({ estado: 401, mensaje: 'La sesión ha terminado' }, { status: 401, statusText: 'Unauthorized' });

    expect(servicio.estaAutenticado()).toBe(false);
    expect(avisado).toBe(true);
  });

  it('mantiene la sesión si el backend la da por buena', () => {
    localStorage.setItem(CLAVE_SESION, JSON.stringify(ADMIN));
    const { servicio, http } = crearServicio();

    servicio.verificarSesionGuardada(() => undefined);
    http.expectOne(URL_SESION_ACTUAL).flush({ usuarioId: 'u-1', fechaExpiracion: '2030-01-01T00:00:00Z' });

    expect(servicio.estaAutenticado()).toBe(true);
  });
});
