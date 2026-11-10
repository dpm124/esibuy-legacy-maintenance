import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { URL_API } from '../comunes/api.config';
import { CestaService } from './cesta.service';

describe('CestaService', () => {
  let servicio: CestaService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    servicio = TestBed.inject(CestaService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('carga la cesta desde el backend configurado para el entorno', () => {
    const respuesta = { tiendas: [], numeroArticulos: 0 };

    servicio.obtenerCesta().subscribe((cesta) => expect(cesta).toEqual(respuesta));

    http.expectOne(`${URL_API}/cesta`).flush(respuesta);
    expect(servicio.numeroArticulos()).toBe(0);
  });

  it('añade productos a la cesta del backend configurado para el entorno', () => {
    const respuesta = { tiendas: [], numeroArticulos: 1 };

    servicio.anadirProducto('producto-1').subscribe((cesta) => expect(cesta).toEqual(respuesta));

    const peticion = http.expectOne(`${URL_API}/cesta/lineas`);
    expect(peticion.request.method).toBe('POST');
    expect(peticion.request.body).toEqual({ productoId: 'producto-1', cantidad: 1 });
    peticion.flush(respuesta);
    expect(servicio.numeroArticulos()).toBe(1);
  });
});
