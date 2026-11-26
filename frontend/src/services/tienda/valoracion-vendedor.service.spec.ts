import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { ValoracionesVendedor } from '../../types/valoracion-vendedor';
import { URL_VALORACIONES_VENDEDOR, ValoracionVendedorService } from './valoracion-vendedor.service';

describe('ValoracionVendedorService (PBI 286)', () => {
  let servicio: ValoracionVendedorService;
  let backend: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    servicio = TestBed.inject(ValoracionVendedorService);
    backend = TestBed.inject(HttpTestingController);
  });

  afterEach(() => backend.verify());

  it('consulta las valoraciones de la tienda con GET en el endpoint del vendedor', () => {
    servicio.consultarValoraciones().subscribe();

    const peticion = backend.expectOne('https://localhost:8081/api/vendedor/valoraciones');
    expect(peticion.request.method).toBe('GET');
    expect(URL_VALORACIONES_VENDEDOR).toBe('https://localhost:8081/api/vendedor/valoraciones');
  });

  it('devuelve la nota media y los rankings que responde el backend', () => {
    const respuesta: ValoracionesVendedor = {
      notaMedia: 4.2,
      totalValoraciones: 15,
      mejorValorados: [{ id: 'p1', nombre: 'Teclado', imagen: null, media: 4.8, total: 9 }],
      peorValorados: [{ id: 'p2', nombre: 'Ratón', imagen: '/imagenes/productos/raton.jpg', media: 3.1, total: 6 }],
    };
    let recibida: ValoracionesVendedor | undefined;

    servicio.consultarValoraciones().subscribe((valoraciones) => (recibida = valoraciones));
    backend.expectOne(URL_VALORACIONES_VENDEDOR).flush(respuesta);

    expect(recibida).toEqual(respuesta);
  });
});
