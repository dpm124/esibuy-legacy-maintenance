import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { EstadisticaProducto } from '../../types/estadistica-producto';
import { ProductoValorado } from '../../types/valoracion-vendedor';
import { VendedorValorado } from '../../types/vendedor-valorado';
import {
  EstadisticaAdminService,
  URL_PRODUCTOS_MEJOR_VALORADOS_GLOBAL,
  URL_PRODUCTOS_MAS_VENDIDOS_GLOBAL,
  URL_VENDEDORES_MEJOR_VALORADOS_GLOBAL,
} from './estadistica-admin.service';

describe('EstadisticaAdminService', () => {
  let servicio: EstadisticaAdminService;
  let backend: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    servicio = TestBed.inject(EstadisticaAdminService);
    backend = TestBed.inject(HttpTestingController);
  });

  afterEach(() => backend.verify());

  it('consulta mediante GET el endpoint global de productos más vendidos', () => {
    servicio.obtenerMasVendidosGlobales().subscribe();

    const peticion = backend.expectOne(URL_PRODUCTOS_MAS_VENDIDOS_GLOBAL);
    expect(peticion.request.method).toBe('GET');
    expect(URL_PRODUCTOS_MAS_VENDIDOS_GLOBAL).toBe(
      'https://localhost:8081/api/admin/estadisticas/productos/mas-vendidos',
    );
    peticion.flush([]);
  });

  it('devuelve los productos recibidos del endpoint', () => {
    const respuesta: EstadisticaProducto[] = [{
      productoId: 'producto-1',
      nombre: 'Teclado',
      imagen: null,
      unidadesVendidas: 4,
      importeTotalCentimos: 5996,
    }];
    let recibida: EstadisticaProducto[] | undefined;

    servicio.obtenerMasVendidosGlobales().subscribe((productos) => (recibida = productos));
    backend.expectOne(URL_PRODUCTOS_MAS_VENDIDOS_GLOBAL).flush(respuesta);

    expect(recibida).toEqual(respuesta);
  });

  it('consulta mediante GET el endpoint global de productos mejor valorados', () => {
    servicio.obtenerMejorValoradosGlobales().subscribe();

    const peticion = backend.expectOne(URL_PRODUCTOS_MEJOR_VALORADOS_GLOBAL);
    expect(peticion.request.method).toBe('GET');
    expect(URL_PRODUCTOS_MEJOR_VALORADOS_GLOBAL).toBe(
      'https://localhost:8081/api/admin/estadisticas/productos/mejor-valorados',
    );
    peticion.flush([]);
  });

  it('devuelve los productos mejor valorados recibidos del endpoint', () => {
    const respuesta: ProductoValorado[] = [{
      id: 'producto-1',
      nombre: 'Teclado',
      imagen: null,
      media: 4.7,
      total: 3,
    }];
    let recibida: ProductoValorado[] | undefined;

    servicio.obtenerMejorValoradosGlobales().subscribe((productos) => (recibida = productos));
    backend.expectOne(URL_PRODUCTOS_MEJOR_VALORADOS_GLOBAL).flush(respuesta);

    expect(recibida).toEqual(respuesta);
  });

  it('consulta mediante GET el endpoint global de vendedores mejor valorados', () => {
    servicio.obtenerVendedoresMejorValoradosGlobales().subscribe();

    const peticion = backend.expectOne(URL_VENDEDORES_MEJOR_VALORADOS_GLOBAL);
    expect(peticion.request.method).toBe('GET');
    expect(URL_VENDEDORES_MEJOR_VALORADOS_GLOBAL).toBe(
      'https://localhost:8081/api/admin/estadisticas/vendedores/mejor-valorados',
    );
    peticion.flush([]);
  });

  it('devuelve los vendedores mejor valorados recibidos del endpoint', () => {
    const respuesta: VendedorValorado[] = [{
      id: 'vendedor-1',
      nombreComercial: 'Tienda',
      media: 4.8,
      total: 12,
    }];
    let recibida: VendedorValorado[] | undefined;

    servicio.obtenerVendedoresMejorValoradosGlobales()
      .subscribe((vendedores) => (recibida = vendedores));
    backend.expectOne(URL_VENDEDORES_MEJOR_VALORADOS_GLOBAL).flush(respuesta);

    expect(recibida).toEqual(respuesta);
  });
});
