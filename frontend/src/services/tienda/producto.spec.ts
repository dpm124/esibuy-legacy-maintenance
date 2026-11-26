import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import {
  PaginaRespuesta,
  ProductoCatalogo,
  ProductoResumen,
  ProductoService,
  TAMANO_PAGINA_CATALOGO,
} from './producto';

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

    backend.expectOne('https://localhost:8081/api/productos/mis-productos');
    backend.verify();
  });

  it('marca como no disponibles los productos agotados o desactivados', () => {
    let productos: ProductoResumen[] = [];
    service.obtenerMisProductos().subscribe((respuesta) => (productos = respuesta));

    backend.expectOne('https://localhost:8081/api/productos/mis-productos').flush([
      { id: 'agotado', nombre: 'Agotado', precio: 10, stock: 0, disponible: true, imagen: null },
      { id: 'desactivado', nombre: 'Desactivado', precio: 10, stock: 5, disponible: false, imagen: null },
      { id: 'disponible', nombre: 'Disponible', precio: 10, stock: 5, disponible: true, imagen: null },
    ]);

    expect(productos.map((producto) => producto.disponible)).toEqual([false, false, true]);
  });

  it('envía al backend el nuevo estado de disponibilidad', () => {
    service.cambiarDisponibilidad('producto/1', false).subscribe();

    const peticion = backend.expectOne(
      'https://localhost:8081/api/productos/mis-productos/producto%2F1/disponibilidad'
    );
    expect(peticion.request.method).toBe('PATCH');
    expect(peticion.request.body).toEqual({ disponible: false });
    peticion.flush(null);
    backend.verify();
  });

  it('solicita el catálogo paginado con page y size por defecto', () => {
    const respuestaEsperada: PaginaRespuesta<ProductoCatalogo> = {
      content: [],
      totalElements: 0,
      totalPages: 0,
      number: 0,
      size: TAMANO_PAGINA_CATALOGO,
      first: true,
      last: true,
    };

    let respuesta: PaginaRespuesta<ProductoCatalogo> | undefined;
    service.obtenerCatalogo().subscribe((r) => (respuesta = r));

    const peticion = backend.expectOne(
      (req) => req.url === 'https://localhost:8081/api/productos/catalogo',
    );
    expect(peticion.request.params.get('page')).toBe('0');
    expect(peticion.request.params.get('size')).toBe(String(TAMANO_PAGINA_CATALOGO));
    peticion.flush(respuestaEsperada);
    expect(respuesta).toEqual(respuestaEsperada);
    backend.verify();
  });

  it('envía los filtros y los parámetros de paginación al buscar en el catálogo', () => {
    service
      .buscarEnCatalogo(
        {
          nombre: '  Café  ',
          categoria: 'Hogar',
          precioMin: 5,
          precioMax: 30,
          valoracionMin: 4,
          disponibilidad: 'HOLGADO',
          soloFavoritos: true,
        },
        2,
        24,
      )
      .subscribe();

    const peticion = backend.expectOne(
      (req) => req.url === 'https://localhost:8081/api/productos/catalogo/buscar',
    );
    expect(peticion.request.params.get('page')).toBe('2');
    expect(peticion.request.params.get('size')).toBe('24');
    expect(peticion.request.params.get('nombre')).toBe('Café');
    expect(peticion.request.params.get('categoria')).toBe('Hogar');
    expect(peticion.request.params.get('precioMin')).toBe('5');
    expect(peticion.request.params.get('precioMax')).toBe('30');
    expect(peticion.request.params.get('valoracionMin')).toBe('4');
    expect(peticion.request.params.get('disponibilidad')).toBe('HOLGADO');
    expect(peticion.request.params.get('soloFavoritos')).toBe('true');
    peticion.flush({
      content: [],
      totalElements: 0,
      totalPages: 0,
      number: 2,
      size: 24,
      first: false,
      last: true,
    });
    backend.verify();
  });

  it('usa la primera página si el índice solicitado no es un número finito', () => {
    service.buscarEnCatalogo({}, Number.NaN).subscribe();

    const peticion = backend.expectOne(
      (req) => req.url === 'https://localhost:8081/api/productos/catalogo/buscar',
    );
    expect(peticion.request.params.get('page')).toBe('0');
    peticion.flush({
      content: [],
      totalElements: 0,
      totalPages: 0,
      number: 0,
      size: TAMANO_PAGINA_CATALOGO,
      first: true,
      last: true,
    });
    backend.verify();
  });
});
