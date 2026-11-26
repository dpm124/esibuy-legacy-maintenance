import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ValoracionService, urlValoracion } from './valoracion.service';

describe('ValoracionService (HU-19)', () => {
  let servicio: ValoracionService;
  let backend: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    servicio = TestBed.inject(ValoracionService);
    backend = TestBed.inject(HttpTestingController);
  });

  afterEach(() => backend.verify());

  it('consulta las valoraciones del producto en el backend', () => {
    servicio.consultarValoracion('producto-1').subscribe();

    const peticion = backend.expectOne('https://localhost:8081/api/productos/catalogo/producto-1/valoracion');
    expect(peticion.request.method).toBe('GET');
  });

  it('publica la puntuación con POST', () => {
    servicio.valorarProducto('producto-1', 4).subscribe();

    const peticion = backend.expectOne(urlValoracion('producto-1'));
    expect(peticion.request.method).toBe('POST');
    expect(peticion.request.body).toEqual({ puntuacion: 4 });
  });
});
