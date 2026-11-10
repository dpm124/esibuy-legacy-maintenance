
import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting
} from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { AutenticacionService } from './autenticacion.service';

describe('AutenticacionService', () => {
  let service: AutenticacionService;
  let httpTestingController: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        AutenticacionService,
        provideHttpClient(),
        provideHttpClientTesting()
      ]
    });

    service = TestBed.inject(AutenticacionService);
    httpTestingController = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpTestingController.verify();
  });

  it('debe iniciar MFA sin conceder una sesión definitiva', () => {
    const credenciales = {
      correo: 'persona@esibuy.es',
      contrasena: 'clave-segura'
    };

    const respuestaMfa = {
      tokenProceso: 'token-temporal-de-prueba',
      estado: 'SEGUNDO_FACTOR_PENDIENTE',
      fechaExpiracion: '2026-11-05T01:30:00Z'
    };

    let respuestaRecibida: unknown = null;

    service.iniciarMfa(credenciales).subscribe((respuesta) => {
      respuestaRecibida = respuesta;
    });

    const solicitud = httpTestingController.expectOne(
      (peticion) =>
        peticion.url.endsWith('/api/autenticacion-mfa/iniciar')
    );

    expect(solicitud.request.method).toBe('POST');
    expect(solicitud.request.body).toEqual(credenciales);

    solicitud.flush(respuestaMfa);

    expect(respuestaRecibida).toEqual(respuestaMfa);
    expect(respuestaRecibida).not.toHaveProperty('tokenAcceso');
  });
});
