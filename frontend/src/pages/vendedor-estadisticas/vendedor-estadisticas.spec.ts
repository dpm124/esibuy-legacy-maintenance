import { registerLocaleData } from '@angular/common';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import localeEs from '@angular/common/locales/es';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import {
  URL_PRODUCTOS_MAS_VENDIDOS,
  URL_PRODUCTOS_MENOS_VENDIDOS,
} from '../../services/tienda/estadistica-vendedor.service';
import { EstadisticaProducto } from '../../types/estadistica-producto';
import { VendedorEstadisticas } from './vendedor-estadisticas';

registerLocaleData(localeEs);

const MAS_VENDIDOS: EstadisticaProducto[] = [{
  productoId: 'producto-1',
  nombre: 'Teclado',
  imagen: null,
  unidadesVendidas: 4,
  importeTotalCentimos: 5996,
}];

const MENOS_VENDIDOS: EstadisticaProducto[] = [{
  productoId: 'producto-2',
  nombre: 'Ratón',
  imagen: '/imagenes/productos/raton.jpg',
  unidadesVendidas: 0,
  importeTotalCentimos: 0,
}];

describe('VendedorEstadisticas', () => {
  let fixture: ComponentFixture<VendedorEstadisticas>;
  let backend: HttpTestingController;

  const elemento = () => fixture.nativeElement as HTMLElement;

  function responder(
    masVendidos: EstadisticaProducto[] = MAS_VENDIDOS,
    menosVendidos: EstadisticaProducto[] = MENOS_VENDIDOS,
  ): void {
    backend.expectOne(URL_PRODUCTOS_MAS_VENDIDOS).flush(masVendidos);
    backend.expectOne(URL_PRODUCTOS_MENOS_VENDIDOS).flush(menosVendidos);
    fixture.detectChanges();
  }

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [VendedorEstadisticas],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    backend = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(VendedorEstadisticas);
    fixture.detectChanges();
  });

  afterEach(() => backend.verify({ ignoreCancelled: true }));

  it('muestra el estado de carga hasta recibir ambos rankings', () => {
    expect(elemento().querySelector('[aria-label="Cargando las estadísticas"]')).not.toBeNull();

    responder();

    expect(elemento().querySelector('[aria-label="Cargando las estadísticas"]')).toBeNull();
  });

  it('muestra ambos rankings en tablas y formatea el importe en euros', () => {
    responder();

    const masVendidos = elemento().querySelector('.ranking-mejor .ranking-table');
    const menosVendidos = elemento().querySelector('.ranking-menos .ranking-table');

    expect(masVendidos?.textContent).toContain('Teclado');
    expect(masVendidos?.textContent).toContain('4');
    expect(masVendidos?.textContent).toContain('59,96');
    expect(menosVendidos?.textContent).toContain('Ratón');
    expect(menosVendidos?.textContent).toContain('0');
    expect(menosVendidos?.textContent).toContain('0,00');
  });

  it('muestra un estado vacío independiente para cada ranking', () => {
    responder([], []);

    const estadosVacios = elemento().querySelectorAll('.empty-state');
    expect(estadosVacios.length).toBe(2);
    expect(estadosVacios[0].textContent).toContain('Todavía no hay ventas finalizadas');
    expect(estadosVacios[1].textContent).toContain('Aún no tienes productos');
  });

  it('muestra un error recuperable y permite reintentar la carga', () => {
    const masVendidos = backend.expectOne(URL_PRODUCTOS_MAS_VENDIDOS);
    backend.expectOne(URL_PRODUCTOS_MENOS_VENDIDOS).flush(MENOS_VENDIDOS);
    masVendidos.flush(null, { status: 500, statusText: 'Error' });
    fixture.detectChanges();

    expect(elemento().querySelector('[role="alert"]')?.textContent)
      .toContain('No se pudieron cargar las estadísticas de ventas.');

    elemento().querySelector<HTMLButtonElement>('.secondary-button')?.click();
    fixture.detectChanges();
    responder();

    expect(elemento().querySelector('[role="alert"]')).toBeNull();
    expect(elemento().querySelector('.ranking-mejor .ranking-table')?.textContent).toContain('Teclado');
  });

  it('informa si el backend deniega el acceso', () => {
    backend.expectOne(URL_PRODUCTOS_MAS_VENDIDOS)
      .flush(null, { status: 403, statusText: 'Forbidden' });
    fixture.detectChanges();

    expect(elemento().querySelector('[role="alert"]')?.textContent)
      .toContain('No tienes permisos para ver esta sección.');
    expect(elemento().querySelector('.ranking-table')).toBeNull();
  });

  it('incluye un enlace plano a estadísticas en el menú lateral', () => {
    responder();

    const enlace = elemento().querySelector<HTMLAnchorElement>(
      '.seller-sidebar a[href="/vendedor/estadisticas"]',
    );

    expect(enlace?.textContent).toContain('Estadísticas');
    expect(enlace?.getAttribute('aria-current')).toBe('page');
  });
});
