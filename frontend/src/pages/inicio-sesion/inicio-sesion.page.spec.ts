import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import QRCode from 'qrcode';
import { of, throwError } from 'rxjs';

import { AutenticacionService } from '../../services/identidad/autenticacion.service';
import { SesionService } from '../../services/identidad/sesion.service';
import { InicioSesionPage } from './inicio-sesion.page';

describe('InicioSesionPage', () => {
  it('genera el QR y la clave manual al preparar la vinculación TOTP', async () => {
    const uri = 'otpauth://totp/ESIBuy:prueba?secret=SECRETODEPRUEBA&issuer=ESIBuy';
    const generarQr = vi.spyOn(QRCode, 'toDataURL')
      .mockImplementation(() => Promise.resolve('data:image/png;base64,qr'));
    const prepararVinculacionTotp = vi.fn().mockReturnValue(of({
      uriConfiguracion: uri,
      fechaExpiracion: '2030-01-01T00:00:00Z',
    }));

    TestBed.configureTestingModule({
      imports: [InicioSesionPage],
      providers: [
        provideRouter([]),
        { provide: AutenticacionService, useValue: { prepararVinculacionTotp } },
        { provide: SesionService, useValue: {} },
      ],
    });

    const pagina = TestBed.createComponent(InicioSesionPage).componentInstance;
    pagina.procesoMfa = {
      tokenProceso: 'token-de-prueba',
      estado: 'CONFIGURACION_TOTP_PENDIENTE',
      fechaExpiracion: '2030-01-01T00:00:00Z',
    };

    await pagina.prepararTotp();

    expect(prepararVinculacionTotp).toHaveBeenCalledWith('token-de-prueba');
    expect(generarQr).toHaveBeenCalledWith(uri, {
      width: 240,
      margin: 2,
      errorCorrectionLevel: 'M',
    });
    expect(pagina.codigoQrTotp).toBe('data:image/png;base64,qr');
    expect(pagina.claveManualTotp).toBe('SECRETODEPRUEBA');
    expect(pagina.mensajeErrorCodigo).toBe('');
    expect(pagina.cargando).toBe(false);
    generarQr.mockRestore();
  });

  it('muestra los códigos de respaldo tras confirmar la vinculación TOTP', () => {
    const backupCodes = ['12345678', '87654321'];
    const confirmarVinculacionTotp = vi.fn().mockReturnValue(of({
      backupCodes,
      mensaje: 'MFA configurado con éxito'
    }));

    TestBed.configureTestingModule({
      imports: [InicioSesionPage],
      providers: [
        provideRouter([]),
        { provide: AutenticacionService, useValue: { confirmarVinculacionTotp } },
        { provide: SesionService, useValue: {} },
      ],
    });

    const pagina = TestBed.createComponent(InicioSesionPage).componentInstance;
    pagina.procesoMfa = {
      tokenProceso: 'token-de-prueba',
      estado: 'CONFIGURACION_TOTP_PENDIENTE',
      fechaExpiracion: '2030-01-01T00:00:00Z',
    };
    pagina.codigoTotp = '123456';

    pagina.confirmarTotp();

    expect(confirmarVinculacionTotp).toHaveBeenCalledWith('token-de-prueba', '123456');
    expect(pagina.mostrarCodigosRespaldo).toBe(true);
    expect(pagina.codigosRespaldo).toEqual(backupCodes);
    expect(pagina.procesoMfa.estado).toBe('SEGUNDO_FACTOR_VERIFICADO');
    expect(pagina.descripcionPasoMfa).toBe('Guarda tus códigos de respaldo en un lugar seguro.');
  });

  it('valida códigos de 6 y 8 dígitos para el segundo factor', () => {
    TestBed.configureTestingModule({
      imports: [InicioSesionPage],
      providers: [
        provideRouter([]),
        { provide: AutenticacionService, useValue: {} },
        { provide: SesionService, useValue: {} },
      ],
    });

    const pagina = TestBed.createComponent(InicioSesionPage).componentInstance;

    pagina.codigoTotp = '123456';
    expect(pagina.codigoTotpValido).toBe(true);

    pagina.codigoTotp = '12345678';
    expect(pagina.codigoTotpValido).toBe(true);

    pagina.codigoTotp = '12345';
    expect(pagina.codigoTotpValido).toBe(false);

    pagina.codigoTotp = '1234567';
    expect(pagina.codigoTotpValido).toBe(false);

    pagina.codigoTotp = '123456789';
    expect(pagina.codigoTotpValido).toBe(false);

    pagina.codigoTotp = 'abcdef';
    expect(pagina.codigoTotpValido).toBe(false);
  });

  it('permite continuar después de mostrar los códigos de respaldo', () => {
    const continuarMfa = vi.fn().mockReturnValue(of({ resultado: 'LISTO_PARA_FINALIZAR' }));
    const finalizarMfa = vi.fn().mockReturnValue(of({
      tokenAcceso: 'token',
      rol: 'CLIENTE',
      email: 'a@a.es',
      nombre: 'A',
      imagen: null,
    }));

    TestBed.configureTestingModule({
      imports: [InicioSesionPage],
      providers: [
        provideRouter([]),
        { provide: AutenticacionService, useValue: { continuarMfa, finalizarMfa } },
        { provide: SesionService, useValue: { guardarSesion: vi.fn() } },
      ],
    });

    const pagina = TestBed.createComponent(InicioSesionPage).componentInstance;
    pagina.mostrarCodigosRespaldo = true;
    pagina.procesoMfa = {
      tokenProceso: 'token-de-prueba',
      estado: 'SEGUNDO_FACTOR_VERIFICADO',
      fechaExpiracion: '2030-01-01T00:00:00Z',
    };

    pagina.finalizarRespaldoYContinuar();

    expect(pagina.mostrarCodigosRespaldo).toBe(false);
    expect(continuarMfa).toHaveBeenCalledWith('token-de-prueba');
  });

  it('reinicia los códigos de respaldo al reiniciar el flujo', () => {
    TestBed.configureTestingModule({
      imports: [InicioSesionPage],
      providers: [
        provideRouter([]),
        { provide: AutenticacionService, useValue: {} },
        { provide: SesionService, useValue: {} },
      ],
    });

    const pagina = TestBed.createComponent(InicioSesionPage).componentInstance;
    pagina.codigosRespaldo = ['12345678'];
    pagina.mostrarCodigosRespaldo = true;
    pagina.codigosCopiados = true;

    pagina.reiniciarInicioMfa();

    expect(pagina.codigosRespaldo).toEqual([]);
    expect(pagina.mostrarCodigosRespaldo).toBe(false);
    expect(pagina.codigosCopiados).toBe(false);
  });

  it.each([
    {
      tipoLimite: 'POR_HORA',
      mensajeLimite: 'Has alcanzado el límite de 3 correos por hora.',
    },
    {
      tipoLimite: 'POR_DIA',
      mensajeLimite: 'Has alcanzado el límite de 10 correos en 24 horas.',
    },
    {
      tipoLimite: 'AMBOS',
      mensajeLimite: 'Has alcanzado los límites de 3 correos por hora y 10 en 24 horas.',
    },
  ])('muestra el límite de correos y permite reintentar ($tipoLimite)', ({
    tipoLimite,
    mensajeLimite,
  }) => {
    const disponibleDesde = '2030-01-01T01:00:00Z';
    const continuarMfa = vi.fn().mockReturnValue(throwError(() =>
      new HttpErrorResponse({
        status: 429,
        error: {
          estado: 429,
          mensaje: 'Se ha alcanzado el límite de envíos de códigos',
          disponibleDesde,
          tipoLimite,
        },
      })
    ));

    TestBed.configureTestingModule({
      imports: [InicioSesionPage],
      providers: [
        provideRouter([]),
        { provide: AutenticacionService, useValue: { continuarMfa } },
        { provide: SesionService, useValue: {} },
      ],
    });

    const fixture = TestBed.createComponent(InicioSesionPage);
    const pagina = fixture.componentInstance;
    pagina.procesoMfa = {
      tokenProceso: 'token-de-prueba',
      estado: 'SEGUNDO_FACTOR_VERIFICADO',
      fechaExpiracion: '2030-01-01T00:00:00Z',
    };

    pagina.continuarMfa();
    fixture.detectChanges();

    const alerta = fixture.nativeElement.querySelector(
      '.acciones-mfa [role="alert"]'
    ) as HTMLElement;
    const botonReintento = fixture.nativeElement.querySelector(
      '.acciones-mfa button'
    ) as HTMLButtonElement;

    expect(continuarMfa).toHaveBeenCalledWith('token-de-prueba');
    expect(alerta.textContent).toContain(mensajeLimite);
    expect(alerta.textContent).toContain(
      new Date(disponibleDesde).toLocaleString('es-ES', {
        dateStyle: 'medium',
        timeStyle: 'short',
      })
    );
    expect(alerta.textContent).toContain('Podrás volver a intentarlo el');
    expect(botonReintento.textContent).toContain('Reintentar envío del código');
    expect(pagina.mostrarReintentoTercerFactor).toBe(true);
  });

  it('HDU 367 / Tarea 373: inicia sesión directamente cuando los factores adicionales están desactivados', () => {
    const guardarSesion = vi.fn();
    const iniciarMfa = vi.fn().mockReturnValue(of({
      tokenAcceso: 'jwt-directo-123',
      rol: 'CLIENTE',
      email: 'cliente@esibuy.com',
      nombre: 'Laura',
      imagen: null,
    }));

    TestBed.configureTestingModule({
      imports: [InicioSesionPage],
      providers: [
        provideRouter([]),
        { provide: AutenticacionService, useValue: { iniciarMfa } },
        { provide: SesionService, useValue: { guardarSesion } },
      ],
    });

    const pagina = TestBed.createComponent(InicioSesionPage).componentInstance;
    pagina.correo = 'cliente@esibuy.com';
    pagina.contrasena = 'Password123!';

    const formMock = {
      invalid: false,
      control: { markAllAsTouched: vi.fn() },
      controls: { contrasena: { invalid: false, touched: false } },
    } as any;

    pagina.iniciarSesion(formMock);

    expect(iniciarMfa).toHaveBeenCalledWith({
      correo: 'cliente@esibuy.com',
      contrasena: 'Password123!',
    });
    expect(guardarSesion).toHaveBeenCalledWith({
      email: 'cliente@esibuy.com',
      nombre: 'Laura',
      rol: 'CLIENTE',
      token: 'jwt-directo-123',
      imagen: null,
    });
    expect(pagina.procesoMfa).toBeNull();
  });

  it('HDU 367 / Tarea 373: establece el proceso MFA cuando el usuario tiene factores activos', () => {
    const guardarSesion = vi.fn();
    const iniciarMfa = vi.fn().mockReturnValue(of({
      tokenProceso: 'token-proceso-456',
      estado: 'SEGUNDO_FACTOR_PENDIENTE',
      fechaExpiracion: '2030-01-01T00:00:00Z',
    }));

    TestBed.configureTestingModule({
      imports: [InicioSesionPage],
      providers: [
        provideRouter([]),
        { provide: AutenticacionService, useValue: { iniciarMfa } },
        { provide: SesionService, useValue: { guardarSesion } },
      ],
    });

    const pagina = TestBed.createComponent(InicioSesionPage).componentInstance;
    pagina.correo = 'cliente@esibuy.com';
    pagina.contrasena = 'Password123!';

    const formMock = {
      invalid: false,
      control: { markAllAsTouched: vi.fn() },
      controls: { contrasena: { invalid: false, touched: false } },
    } as any;

    pagina.iniciarSesion(formMock);

    expect(iniciarMfa).toHaveBeenCalled();
    expect(guardarSesion).not.toHaveBeenCalled();
    expect(pagina.procesoMfa).toEqual({
      tokenProceso: 'token-proceso-456',
      estado: 'SEGUNDO_FACTOR_PENDIENTE',
      fechaExpiracion: '2030-01-01T00:00:00Z',
    });
  });

  it('muestra la verificación por correo tras aceptar el segundo factor', () => {
    const tokenProceso = 'token-vendedor';
    const verificarSegundoFactor = vi.fn().mockReturnValue(of(void 0));
    const continuarMfa = vi.fn().mockReturnValue(of({
      resultado: 'TERCER_FACTOR_REQUERIDO',
    }));
    const guardarSesion = vi.fn();

    TestBed.configureTestingModule({
      imports: [InicioSesionPage],
      providers: [
        provideRouter([]),
        {
          provide: AutenticacionService,
          useValue: { verificarSegundoFactor, continuarMfa },
        },
        { provide: SesionService, useValue: { guardarSesion } },
      ],
    });

    const fixture = TestBed.createComponent(InicioSesionPage);
    const pagina = fixture.componentInstance;
    pagina.procesoMfa = {
      tokenProceso,
      estado: 'SEGUNDO_FACTOR_PENDIENTE',
      fechaExpiracion: '2030-01-01T00:00:00Z',
    };
    pagina.codigoTotp = '123456';

    pagina.verificarSegundoFactor();
    fixture.detectChanges();

    expect(verificarSegundoFactor).toHaveBeenCalledWith(tokenProceso, '123456');
    expect(continuarMfa).toHaveBeenCalledWith(tokenProceso);
    expect(pagina.procesoMfa?.estado).toBe('TERCER_FACTOR_PENDIENTE');
    expect(fixture.nativeElement.querySelector('#codigo-tercer-factor')).not.toBeNull();
    expect(guardarSesion).not.toHaveBeenCalled();
  });
});
