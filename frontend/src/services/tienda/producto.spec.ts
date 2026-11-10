import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ProductoService } from './producto';

describe('ProductoService', () => {
  let service: ProductoService;
  let backend: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(ProductoService);
    backend = TestBed.inject(HttpTestingController);
  });

  it('pide los productos del vendedor al backend (no al servidor de Angular)', () => {
    service.obtenerMisProductos().subscribe();

    backend.expectOne('http://localhost:8081/api/productos/mis-productos');
    backend.verify();
  });

  it('envía al backend el nuevo estado de disponibilidad', () => {
    service.cambiarDisponibilidad('producto/1', false).subscribe();

    const peticion = backend.expectOne(
      'http://localhost:8081/api/productos/mis-productos/producto%2F1/disponibilidad'
    );
    expect(peticion.request.method).toBe('PATCH');
    expect(peticion.request.body).toEqual({ disponible: false });
    peticion.flush(null);
    backend.verify();
  });
});
