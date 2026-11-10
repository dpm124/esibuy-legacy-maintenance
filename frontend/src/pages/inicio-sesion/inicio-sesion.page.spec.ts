import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import QRCode from 'qrcode';
import { of } from 'rxjs';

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
});
