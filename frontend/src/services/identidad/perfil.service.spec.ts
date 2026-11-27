import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ConfiguracionSeguridad } from '../../types/perfil';
import { PerfilService, URL_PERFIL } from './perfil.service';

describe('PerfilService', () => {
  let servicio: PerfilService;
  let httpTesting: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [PerfilService, provideHttpClient(), provideHttpClientTesting()],
    });
    servicio = inject(PerfilService);
    httpTesting = inject(HttpTestingController);
  });

  afterEach(() => {
    httpTesting.verify();
  });

  it('HDU 367 / Tarea 373: obtiene la configuración de seguridad del cliente autenticado', () => {
    const respuestaMock: ConfiguracionSeguridad = {
      segundoFactorHabilitado: true,
      tercerFactorHabilitado: false,
      totpConfigurado: true,
    };

    servicio.obtenerConfiguracionSeguridad().subscribe((res) => {
      expect(res).toEqual(respuestaMock);
    });

    const peticion = httpTesting.expectOne(`${URL_PERFIL}/seguridad`);
    expect(peticion.request.method).toBe('GET');
    peticion.flush(respuestaMock);
  });

  it('HDU 367 / Tarea 373: conmuta el segundo factor mediante PATCH', () => {
    const respuestaMock: ConfiguracionSeguridad = {
      segundoFactorHabilitado: true,
      tercerFactorHabilitado: false,
      totpConfigurado: true,
    };

    servicio.conmutarSegundoFactor(true).subscribe((res) => {
      expect(res.segundoFactorHabilitado).toBe(true);
    });

    const peticion = httpTesting.expectOne(`${URL_PERFIL}/seguridad/2fa`);
    expect(peticion.request.method).toBe('PATCH');
    expect(peticion.request.body).toEqual({ activo: true });
    peticion.flush(respuestaMock);
  });

  it('HDU 367 / Tarea 373: conmuta el tercer factor mediante PATCH', () => {
    const respuestaMock: ConfiguracionSeguridad = {
      segundoFactorHabilitado: true,
      tercerFactorHabilitado: true,
      totpConfigurado: true,
    };

    servicio.conmutarTercerFactor(true).subscribe((res) => {
      expect(res.tercerFactorHabilitado).toBe(true);
    });

    const peticion = httpTesting.expectOne(`${URL_PERFIL}/seguridad/3fa`);
    expect(peticion.request.method).toBe('PATCH');
    expect(peticion.request.body).toEqual({ activo: true });
    peticion.flush(respuestaMock);
  });

  it('HDU 367 / HM-02: conmuta el segundo factor desactivando con contraseña', () => {
    const respuestaMock: ConfiguracionSeguridad = {
      segundoFactorHabilitado: false,
      tercerFactorHabilitado: false,
      totpConfigurado: true,
    };

    servicio.conmutarSegundoFactor(false, 'MiClaveActual123!').subscribe((res) => {
      expect(res.segundoFactorHabilitado).toBe(false);
    });

    const peticion = httpTesting.expectOne(`${URL_PERFIL}/seguridad/2fa`);
    expect(peticion.request.method).toBe('PATCH');
    expect(peticion.request.body).toEqual({ activo: false, contrasenaActual: 'MiClaveActual123!' });
    peticion.flush(respuestaMock);
  });
});
function inject<T>(token: unknown): T {
  return TestBed.inject(token as any);
}
