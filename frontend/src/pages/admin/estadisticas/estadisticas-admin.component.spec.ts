import { registerLocaleData } from '@angular/common';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import localeEs from '@angular/common/locales/es';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import {
  URL_PRODUCTOS_MEJOR_VALORADOS_GLOBAL,
  URL_PRODUCTOS_MAS_VENDIDOS_GLOBAL,
  URL_VENDEDORES_MEJOR_VALORADOS_GLOBAL,
} from '../../../services/tienda/estadistica-admin.service';
import { EstadisticaProducto } from '../../../types/estadistica-producto';
import { ProductoValorado } from '../../../types/valoracion-vendedor';
import { VendedorValorado } from '../../../types/vendedor-valorado';
import { EstadisticasAdminComponent } from './estadisticas-admin.component';

registerLocaleData(localeEs);

const PRODUCTOS: EstadisticaProducto[] = [
  {
    productoId: 'producto-1',
    nombre: 'Teclado',
    imagen: null,
    unidadesVendidas: 4,
    importeTotalCentimos: 5996,
  },
  {
    productoId: 'producto-2',
    nombre: 'Ratón',
    imagen: null,
    unidadesVendidas: 2,
    importeTotalCentimos: 2500,
  },
];

const PRODUCTOS_MEJOR_VALORADOS: ProductoValorado[] = [
  { id: 'producto-1', nombre: 'Teclado', imagen: null, media: 4.7, total: 3 },
  { id: 'producto-2', nombre: 'Ratón', imagen: null, media: 4.2, total: 5 },
];

const VENDEDORES_MEJOR_VALORADOS: VendedorValorado[] = [
  { id: 'vendedor-1', nombreComercial: 'Tienda Norte', media: 4.8, total: 12 },
  { id: 'vendedor-2', nombreComercial: 'Tienda Sur', media: 4.5, total: 7 },
];

describe('EstadisticasAdminComponent', () => {
  let fixture: ComponentFixture<EstadisticasAdminComponent>;
  let backend: HttpTestingController;

  const elemento = () => fixture.nativeElement as HTMLElement;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [EstadisticasAdminComponent],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    backend = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(EstadisticasAdminComponent);
    fixture.detectChanges();
  });

  afterEach(() => backend.verify());

  it('muestra la carga de ambos rankings hasta recibir las respuestas', () => {
    expect(elemento().querySelector('[aria-label="Cargando las estadísticas"]')).not.toBeNull();
    expect(elemento().querySelector('[aria-label="Cargando los productos mejor valorados"]')).not.toBeNull();
    expect(elemento().querySelector('[aria-label="Cargando vendedores mejor valorados"]')).not.toBeNull();
    const peticionVentas = backend.expectOne(URL_PRODUCTOS_MAS_VENDIDOS_GLOBAL);
    const peticionValoraciones = backend.expectOne(URL_PRODUCTOS_MEJOR_VALORADOS_GLOBAL);
    const peticionVendedores = backend.expectOne(URL_VENDEDORES_MEJOR_VALORADOS_GLOBAL);
    expect(peticionVentas.request.method).toBe('GET');
    expect(peticionValoraciones.request.method).toBe('GET');
    expect(peticionVendedores.request.method).toBe('GET');
    peticionVentas.flush(PRODUCTOS);
    peticionValoraciones.flush(PRODUCTOS_MEJOR_VALORADOS);
    peticionVendedores.flush(VENDEDORES_MEJOR_VALORADOS);
    fixture.detectChanges();

    expect(elemento().querySelector('[aria-label="Cargando las estadísticas"]')).toBeNull();
    expect(elemento().querySelector('[aria-label="Cargando los productos mejor valorados"]')).toBeNull();
    expect(elemento().querySelector('[aria-label="Cargando vendedores mejor valorados"]')).toBeNull();
  });

  it('muestra posición, referencia, unidades e importe convertido a euros', () => {
    backend.expectOne(URL_PRODUCTOS_MAS_VENDIDOS_GLOBAL).flush(PRODUCTOS);
    backend.expectOne(URL_PRODUCTOS_MEJOR_VALORADOS_GLOBAL).flush([]);
    backend.expectOne(URL_VENDEDORES_MEJOR_VALORADOS_GLOBAL).flush([]);
    fixture.detectChanges();

    const filas = elemento().querySelectorAll('.sales-table tbody tr');
    expect(filas).toHaveLength(2);
    expect(filas[0].textContent).toContain('1');
    expect(filas[0].textContent).toContain('Teclado');
    expect(filas[0].textContent).toContain('producto-1');
    expect(filas[0].textContent).toContain('4');
    expect(filas[0].textContent).toContain('59,96');
    expect(filas[1].textContent).toContain('2');
    expect(filas[1].textContent).toContain('25,00');
  });

  it('muestra un aviso amigable cuando todavía no hay ventas', () => {
    backend.expectOne(URL_PRODUCTOS_MAS_VENDIDOS_GLOBAL).flush([]);
    backend.expectOne(URL_PRODUCTOS_MEJOR_VALORADOS_GLOBAL).flush([]);
    backend.expectOne(URL_VENDEDORES_MEJOR_VALORADOS_GLOBAL).flush([]);
    fixture.detectChanges();

    expect(elemento().textContent).toContain('Aún no hay ventas registradas.');
    expect(elemento().textContent).toContain('Aún no hay valoraciones registradas.');
    expect(elemento().textContent).toContain('Aún no hay vendedores con valoraciones registradas.');
    expect(elemento().querySelector('.statistics-table')).toBeNull();
  });

  it('muestra la nota media y el total de reseñas en la tabla de mejor valorados', () => {
    backend.expectOne(URL_PRODUCTOS_MAS_VENDIDOS_GLOBAL).flush([]);
    backend.expectOne(URL_PRODUCTOS_MEJOR_VALORADOS_GLOBAL).flush(PRODUCTOS_MEJOR_VALORADOS);
    backend.expectOne(URL_VENDEDORES_MEJOR_VALORADOS_GLOBAL).flush([]);
    fixture.detectChanges();

    const filas = elemento().querySelectorAll('.rating-table tbody tr');
    expect(filas).toHaveLength(2);
    expect(filas[0].textContent).toContain('Teclado');
    expect(filas[0].textContent).toContain('producto-1');
    expect(filas[0].textContent).toContain('4,7 / 5');
    expect(filas[0].textContent).toContain('3');
    expect(filas[1].textContent).toContain('4,2 / 5');
    expect(filas[1].textContent).toContain('5');
  });

  it('muestra un error neutro y permite reintentar', () => {
    backend.expectOne(URL_PRODUCTOS_MEJOR_VALORADOS_GLOBAL).flush([]);
    backend.expectOne(URL_PRODUCTOS_MAS_VENDIDOS_GLOBAL)
      .flush({ mensaje: 'detalle interno' }, { status: 500, statusText: 'Error' });
    backend.expectOne(URL_VENDEDORES_MEJOR_VALORADOS_GLOBAL).flush([]);
    fixture.detectChanges();

    expect(elemento().querySelector('[role="alert"]')?.textContent)
      .toContain('No se pudieron cargar las estadísticas.');
    expect(elemento().textContent).not.toContain('detalle interno');

    elemento().querySelector<HTMLButtonElement>('.secondary-button')?.click();
    fixture.detectChanges();
    backend.expectOne(URL_PRODUCTOS_MAS_VENDIDOS_GLOBAL).flush(PRODUCTOS);
    fixture.detectChanges();

    expect(elemento().querySelector('[role="alert"]')).toBeNull();
    expect(elemento().querySelectorAll('.sales-table tbody tr')).toHaveLength(2);
  });

  it('muestra un error neutro y permite reintentar el ranking de mejor valorados', () => {
    backend.expectOne(URL_PRODUCTOS_MAS_VENDIDOS_GLOBAL).flush([]);
    backend.expectOne(URL_PRODUCTOS_MEJOR_VALORADOS_GLOBAL)
      .flush({ mensaje: 'detalle interno' }, { status: 500, statusText: 'Error' });
    backend.expectOne(URL_VENDEDORES_MEJOR_VALORADOS_GLOBAL).flush([]);
    fixture.detectChanges();

    expect(elemento().querySelector('.rating-statistics [role="alert"]')?.textContent)
      .toContain('No se pudieron cargar los productos mejor valorados.');
    expect(elemento().textContent).not.toContain('detalle interno');

    elemento().querySelector<HTMLButtonElement>('.rating-statistics .secondary-button')?.click();
    fixture.detectChanges();
    backend.expectOne(URL_PRODUCTOS_MEJOR_VALORADOS_GLOBAL).flush(PRODUCTOS_MEJOR_VALORADOS);
    fixture.detectChanges();

    expect(elemento().querySelector('.rating-statistics [role="alert"]')).toBeNull();
    expect(elemento().querySelectorAll('.rating-table tbody tr')).toHaveLength(2);
  });

  it('muestra la tabla con posición, comercio, nota media y total de valoraciones', () => {
    backend.expectOne(URL_PRODUCTOS_MAS_VENDIDOS_GLOBAL).flush([]);
    backend.expectOne(URL_PRODUCTOS_MEJOR_VALORADOS_GLOBAL).flush([]);
    backend.expectOne(URL_VENDEDORES_MEJOR_VALORADOS_GLOBAL).flush(VENDEDORES_MEJOR_VALORADOS);
    fixture.detectChanges();

    const filas = elemento().querySelectorAll('.seller-rating-table tbody tr');
    expect(filas).toHaveLength(2);
    expect(filas[0].textContent).toContain('1');
    expect(filas[0].textContent).toContain('Tienda Norte');
    expect(filas[0].textContent).toContain('4,8 / 5');
    expect(filas[0].textContent).toContain('12');
    expect(filas[1].textContent).toContain('2');
    expect(filas[1].textContent).toContain('Tienda Sur');
    expect(filas[1].textContent).toContain('4,5 / 5');
    expect(filas[1].textContent).toContain('7');
  });

  it('muestra un error neutro y permite reintentar el ranking de vendedores', () => {
    backend.expectOne(URL_PRODUCTOS_MAS_VENDIDOS_GLOBAL).flush([]);
    backend.expectOne(URL_PRODUCTOS_MEJOR_VALORADOS_GLOBAL).flush([]);
    backend.expectOne(URL_VENDEDORES_MEJOR_VALORADOS_GLOBAL)
      .flush({ mensaje: 'detalle interno' }, { status: 500, statusText: 'Error' });
    fixture.detectChanges();

    expect(elemento().querySelector('.seller-rating-statistics [role="alert"]')?.textContent)
      .toContain('No se pudo cargar el ranking de vendedores mejor valorados.');
    expect(elemento().textContent).not.toContain('detalle interno');

    elemento().querySelector<HTMLButtonElement>(
      '.seller-rating-statistics .secondary-button',
    )?.click();
    fixture.detectChanges();
    backend.expectOne(URL_VENDEDORES_MEJOR_VALORADOS_GLOBAL).flush(VENDEDORES_MEJOR_VALORADOS);
    fixture.detectChanges();

    expect(elemento().querySelector('.seller-rating-statistics [role="alert"]')).toBeNull();
    expect(elemento().querySelectorAll('.seller-rating-table tbody tr')).toHaveLength(2);
  });
});
