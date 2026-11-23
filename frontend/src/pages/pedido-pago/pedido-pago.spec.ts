import { registerLocaleData } from '@angular/common';
import localeEs from '@angular/common/locales/es';
import { provideRouter } from '@angular/router';
import { ActivatedRoute } from '@angular/router';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, Subject, throwError } from 'rxjs';
import { HttpErrorResponse } from '@angular/common/http';
import { PedidoPago } from './pedido-pago';
import {
  CLAVE_EVENTO_PAGO_PEDIDO,
  PedidoRespuesta,
  PedidoService,
} from '../../services/tienda/pedido.service';

const ID_PEDIDO = '673a00000000000000000001';

const PEDIDO: PedidoRespuesta = {
  id: ID_PEDIDO,
  estado: 'EN_PROCESO',
  lineas: [],
  total: 0,
  direccionEnvio: { descripcion: 'Calle Mayor, 1' },
  metodoPago: 'Visa terminada en 4242',
  fechaCreacion: '2026-11-22T10:00:00Z',
  fechaFinalizacion: null,
  fechaCancelacion: null,
};

registerLocaleData(localeEs);

describe('PedidoPago', () => {
  let fixture: ComponentFixture<PedidoPago>;
  let elemento: HTMLElement;
  let service: {
    obtenerPedido: ReturnType<typeof vi.fn>;
    pagarPedido: ReturnType<typeof vi.fn>;
    notificarPagoCompletado: ReturnType<typeof vi.fn>;
  };

  beforeEach(async () => {
    service = {
      obtenerPedido: vi.fn().mockReturnValue(of(PEDIDO)),
      pagarPedido: vi.fn(),
      notificarPagoCompletado: vi.fn().mockReturnValue(true),
    };

    await TestBed.configureTestingModule({
      imports: [PedidoPago],
      providers: [
        provideRouter([]),
        {
          provide: ActivatedRoute,
          useValue: { snapshot: { paramMap: { get: () => ID_PEDIDO } } },
        },
        { provide: PedidoService, useValue: service },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(PedidoPago);
    elemento = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
  });

  it('bloquea el botón y evita llamadas repetidas mientras el pago está pendiente', () => {
    const respuestaPago = new Subject<PedidoRespuesta>();
    service.pagarPedido.mockReturnValue(respuestaPago);
    const boton = elemento.querySelector<HTMLButtonElement>('.boton-pagar')!;

    boton.click();
    fixture.detectChanges();
    fixture.componentInstance.pagar();

    expect(service.pagarPedido).toHaveBeenCalledTimes(1);
    expect(boton.disabled).toBe(true);

    respuestaPago.next({ ...PEDIDO, estado: 'PAGADO' });
    respuestaPago.complete();
    fixture.detectChanges();

    expect(service.notificarPagoCompletado).toHaveBeenCalledWith(ID_PEDIDO);
    expect(elemento.textContent).toContain('Pago completado');
  });

  it('actualiza el estado al recibir el pago de otra pestaña para el mismo pedido', () => {
    window.dispatchEvent(
      new StorageEvent('storage', {
        key: CLAVE_EVENTO_PAGO_PEDIDO,
        newValue: `${ID_PEDIDO}|1732269600000`,
      }),
    );
    fixture.detectChanges();

    expect(fixture.componentInstance.pagado()).toBe(true);
    expect(elemento.textContent).toContain('Este pedido ya está pagado');
    expect(elemento.querySelector('.boton-pagar')).toBeNull();
    expect(service.pagarPedido).not.toHaveBeenCalled();
  });

  it('refresca el pedido después de un conflicto y avisa si ya se pagó', () => {
    service.pagarPedido.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 409 })),
    );
    service.obtenerPedido.mockReturnValue(of({ ...PEDIDO, estado: 'PAGADO' }));

    elemento.querySelector<HTMLButtonElement>('.boton-pagar')!.click();
    fixture.detectChanges();

    expect(service.obtenerPedido).toHaveBeenCalledTimes(2);
    expect(fixture.componentInstance.pagado()).toBe(true);
    expect(elemento.textContent).toContain('No necesitas volver a pagar');
  });

  it('mantiene el pedido pendiente y permite reintentar si el conflicto era por stock', () => {
    service.pagarPedido.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 409 })),
    );
    service.obtenerPedido.mockReturnValue(of(PEDIDO));

    elemento.querySelector<HTMLButtonElement>('.boton-pagar')!.click();
    fixture.detectChanges();

    expect(fixture.componentInstance.pagado()).toBe(false);
    expect(elemento.textContent).toContain('Puede haberse abonado en otra pestaña');
    expect(elemento.querySelector<HTMLButtonElement>('.boton-pagar')?.disabled).toBe(false);
  });
});
