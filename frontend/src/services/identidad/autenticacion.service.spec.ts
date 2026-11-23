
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

  it('debe confirmar vinculación TOTP y recibir códigos de respaldo', () => {
    const respuestaRespaldo = {
      backupCodes: ['12345678', '87654321'],
      mensaje: 'MFA configurado con éxito'
    };

    let respuestaRecibida: unknown = null;

    service.confirmarVinculacionTotp('token-test', '123456').subscribe((respuesta) => {
      respuestaRecibida = respuesta;
    });

    const solicitud = httpTestingController.expectOne(
      (peticion) => peticion.url.endsWith('/api/autenticacion-mfa/totp/confirmar')
    );

    expect(solicitud.request.method).toBe('POST');
    expect(solicitud.request.body).toEqual({
      tokenProceso: 'token-test',
      codigo: '123456'
    });

    solicitud.flush(respuestaRespaldo);

    expect(respuestaRecibida).toEqual(respuestaRespaldo);
  });
});
