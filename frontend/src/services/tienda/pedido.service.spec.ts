import { provideHttpClient } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import {
  CLAVE_EVENTO_PAGO_PEDIDO,
  PedidoService,
} from './pedido.service';

describe('PedidoService', () => {
  let service: PedidoService;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideHttpClient()],
    });
    service = TestBed.inject(PedidoService);
  });

  it('publica solo el identificador del pedido para sincronizar otras pestañas', () => {
    expect(service.notificarPagoCompletado('pedido-123')).toBe(true);

    expect(localStorage.getItem(CLAVE_EVENTO_PAGO_PEDIDO)).toMatch(/^pedido-123\|\d+$/);
  });

  it('devuelve false si el navegador bloquea el almacenamiento local', () => {
    const setItem = vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => {
      throw new DOMException('Storage no disponible', 'SecurityError');
    });

    expect(service.notificarPagoCompletado('pedido-123')).toBe(false);

    setItem.mockRestore();
  });
});
