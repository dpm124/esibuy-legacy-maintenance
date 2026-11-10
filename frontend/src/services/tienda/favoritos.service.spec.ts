import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { ListaProductos } from '../../types/lista-productos';
import { URL_API } from '../comunes/api.config';
import { FavoritosService } from './favoritos.service';

const URL_FAVORITOS = `${URL_API}/listas/favoritos`;

const FAVORITOS: ListaProductos = {
  id: 'lista-favoritos',
  usuarioId: 'usuario-1',
  nombre: 'Favoritos',
  esFavoritos: true,
  productosId: [],
};

describe('FavoritosService', () => {
  let servicio: FavoritosService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    servicio = TestBed.inject(FavoritosService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('carga la lista de favoritos y conoce sus productos', () => {
    servicio.cargar().subscribe();

    http.expectOne(URL_FAVORITOS).flush({ ...FAVORITOS, productosId: ['producto-1'] });

    expect(servicio.favoritos()).toEqual({ ...FAVORITOS, productosId: ['producto-1'] });
    expect(servicio.estaEnFavoritos('producto-1')).toBe(true);
    expect(servicio.estaEnFavoritos('producto-2')).toBe(false);
  });

  it('añade un producto que no estaba en favoritos', () => {
    servicio.cargar().subscribe();
    http.expectOne(URL_FAVORITOS).flush(FAVORITOS);

    let anadido: boolean | null = null;
    servicio.alternar('producto-1').subscribe((resultado) => {
      anadido = resultado.anadido;
    });

    const peticion = http.expectOne(`${URL_API}/listas/lista-favoritos/productos/producto-1`);
    expect(peticion.request.method).toBe('POST');
    peticion.flush({ ...FAVORITOS, productosId: ['producto-1'] });

    expect(anadido).toBe(true);
    expect(servicio.estaEnFavoritos('producto-1')).toBe(true);
  });

  it('quita un producto que ya estaba en favoritos', () => {
    servicio.cargar().subscribe();
    http.expectOne(URL_FAVORITOS).flush({ ...FAVORITOS, productosId: ['producto-1'] });

    let anadido: boolean | null = null;
    servicio.alternar('producto-1').subscribe((resultado) => {
      anadido = resultado.anadido;
    });

    const peticion = http.expectOne(`${URL_API}/listas/lista-favoritos/productos/producto-1`);
    expect(peticion.request.method).toBe('DELETE');
    peticion.flush(FAVORITOS);

    expect(anadido).toBe(false);
    expect(servicio.estaEnFavoritos('producto-1')).toBe(false);
  });
});
