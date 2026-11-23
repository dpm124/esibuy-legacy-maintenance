import { registerLocaleData } from '@angular/common';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import localeEs from '@angular/common/locales/es';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import {
  URL_PRODUCTOS_MAS_VENDIDOS_GLOBAL,
} from '../../../services/tienda/estadistica-admin.service';
import { EstadisticaProducto } from '../../../types/estadistica-producto';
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

  it('muestra la carga hasta recibir el ranking global', () => {
    expect(elemento().querySelector('[aria-label="Cargando las estadísticas"]')).not.toBeNull();
    const peticion = backend.expectOne(URL_PRODUCTOS_MAS_VENDIDOS_GLOBAL);
    expect(peticion.request.method).toBe('GET');
    peticion.flush(PRODUCTOS);
    fixture.detectChanges();

    expect(elemento().querySelector('[aria-label="Cargando las estadísticas"]')).toBeNull();
  });

  it('muestra posición, referencia, unidades e importe convertido a euros', () => {
    backend.expectOne(URL_PRODUCTOS_MAS_VENDIDOS_GLOBAL).flush(PRODUCTOS);
    fixture.detectChanges();

    const filas = elemento().querySelectorAll('.statistics-table tbody tr');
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
    fixture.detectChanges();

    expect(elemento().textContent).toContain('Aún no hay ventas registradas.');
    expect(elemento().querySelector('.statistics-table')).toBeNull();
  });

  it('muestra un error neutro y permite reintentar', () => {
    backend.expectOne(URL_PRODUCTOS_MAS_VENDIDOS_GLOBAL)
      .flush({ mensaje: 'detalle interno' }, { status: 500, statusText: 'Error' });
    fixture.detectChanges();

    expect(elemento().querySelector('[role="alert"]')?.textContent)
      .toContain('No se pudieron cargar las estadísticas.');
    expect(elemento().textContent).not.toContain('detalle interno');

    elemento().querySelector<HTMLButtonElement>('.secondary-button')?.click();
    fixture.detectChanges();
    backend.expectOne(URL_PRODUCTOS_MAS_VENDIDOS_GLOBAL).flush(PRODUCTOS);
    fixture.detectChanges();

    expect(elemento().querySelector('[role="alert"]')).toBeNull();
    expect(elemento().querySelectorAll('.statistics-table tbody tr')).toHaveLength(2);
  });
});
