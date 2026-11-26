import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { EstadisticaProducto } from '../../types/estadistica-producto';
import {
  EstadisticaVendedorService,
  URL_PRODUCTOS_MAS_VENDIDOS,
  URL_PRODUCTOS_MENOS_VENDIDOS,
} from './estadistica-vendedor.service';

describe('EstadisticaVendedorService', () => {
  let servicio: EstadisticaVendedorService;
  let backend: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    servicio = TestBed.inject(EstadisticaVendedorService);
    backend = TestBed.inject(HttpTestingController);
  });

  afterEach(() => backend.verify());

  it('consulta los más vendidos mediante GET en el endpoint del vendedor', () => {
    servicio.obtenerMasVendidos().subscribe();

    const peticion = backend.expectOne(URL_PRODUCTOS_MAS_VENDIDOS);
    expect(peticion.request.method).toBe('GET');
    expect(URL_PRODUCTOS_MAS_VENDIDOS).toBe(
      'https://localhost:8081/api/vendedor/estadisticas/productos/mas-vendidos',
    );
    peticion.flush([]);
  });

  it('consulta los menos vendidos mediante GET en el endpoint del vendedor', () => {
    servicio.obtenerMenosVendidos().subscribe();

    const peticion = backend.expectOne(URL_PRODUCTOS_MENOS_VENDIDOS);
    expect(peticion.request.method).toBe('GET');
    expect(URL_PRODUCTOS_MENOS_VENDIDOS).toBe(
      'https://localhost:8081/api/vendedor/estadisticas/productos/menos-vendidos',
    );
    peticion.flush([]);
  });

  it('devuelve los datos de producto recibidos del backend', () => {
    const respuesta: EstadisticaProducto[] = [{
      productoId: 'producto-1',
      nombre: 'Teclado',
      imagen: null,
      unidadesVendidas: 4,
      importeTotalCentimos: 5996,
    }];
    let recibida: EstadisticaProducto[] | undefined;

    servicio.obtenerMasVendidos().subscribe((productos) => (recibida = productos));
    backend.expectOne(URL_PRODUCTOS_MAS_VENDIDOS).flush(respuesta);

    expect(recibida).toEqual(respuesta);
  });
});
