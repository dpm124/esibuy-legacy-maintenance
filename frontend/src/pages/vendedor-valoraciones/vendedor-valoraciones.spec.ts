import { registerLocaleData } from '@angular/common';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import localeEs from '@angular/common/locales/es';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { By } from '@angular/platform-browser';
import { RouterLink, provideRouter } from '@angular/router';

import { URL_VALORACIONES_VENDEDOR } from '../../services/tienda/valoracion-vendedor.service';
import { ValoracionesVendedor } from '../../types/valoracion-vendedor';
import { VendedorValoraciones } from './vendedor-valoraciones';

// La nota media se muestra con coma decimal (en la aplicación el idioma lo registra app.config.ts)
registerLocaleData(localeEs);

const VALORACIONES: ValoracionesVendedor = {
  notaMedia: 4.2,
  totalValoraciones: 15,
  mejorValorados: [
    { id: 'p1', nombre: 'Teclado mecánico', imagen: '/imagenes/productos/teclado.jpg', media: 4.8, total: 9 },
    { id: 'p2', nombre: 'Auriculares', imagen: null, media: 4.5, total: 1 },
  ],
  peorValorados: [{ id: 'p3', nombre: 'Ratón básico', imagen: null, media: 2.5, total: 6 }],
};

describe('VendedorValoraciones (PBI 286)', () => {
  let fixture: ComponentFixture<VendedorValoraciones>;
  let backend: HttpTestingController;

  const elemento = () => fixture.nativeElement as HTMLElement;

  function responder(valoraciones: ValoracionesVendedor): void {
    backend.expectOne(URL_VALORACIONES_VENDEDOR).flush(valoraciones);
    fixture.detectChanges();
  }

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [VendedorValoraciones],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    backend = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(VendedorValoraciones);
    fixture.detectChanges();
  });

  afterEach(() => backend.verify());

  it('muestra un indicador de carga mientras llega la respuesta', () => {
    expect(elemento().querySelector('[aria-label="Cargando las valoraciones"]')).not.toBeNull();

    responder(VALORACIONES);

    expect(elemento().querySelector('[aria-label="Cargando las valoraciones"]')).toBeNull();
  });

  it('muestra la nota media con un decimal y el total de valoraciones', () => {
    responder(VALORACIONES);

    expect(elemento().querySelector('.nota-valor strong')?.textContent?.trim()).toBe('4,2');
    expect(elemento().querySelector('.nota-detalle')?.textContent).toContain('15 valoraciones');
  });

  it('usa el singular cuando solo hay una valoración', () => {
    responder({ ...VALORACIONES, totalValoraciones: 1 });

    expect(elemento().querySelector('.nota-detalle')?.textContent).toContain('1 valoración ');
  });

  it('lista los productos mejor y peor valorados con su media y su número de valoraciones', () => {
    responder(VALORACIONES);

    const mejores = elemento().querySelectorAll('.ranking-mejor .ranking-item');
    expect(mejores.length).toBe(2);
    expect(mejores[0].textContent).toContain('Teclado mecánico');
    expect(mejores[0].textContent).toContain('4,8');
    expect(mejores[0].textContent).toContain('9 valoraciones');
    expect(mejores[1].textContent).toContain('1 valoración');

    const peores = elemento().querySelectorAll('.ranking-peor .ranking-item');
    expect(peores.length).toBe(1);
    expect(peores[0].textContent).toContain('Ratón básico');
    expect(peores[0].textContent).toContain('2,5');
  });

  it('numera los productos según el orden recibido', () => {
    responder(VALORACIONES);

    const posiciones = Array.from(elemento().querySelectorAll('.ranking-mejor .posicion'))
      .map((posicion) => posicion.textContent?.trim());
    expect(posiciones).toEqual(['1', '2']);
  });

  it('enlaza cada producto con su detalle', () => {
    responder(VALORACIONES);

    const enlace = fixture.debugElement.query(By.css('.ranking-mejor .producto-nombre')).injector.get(RouterLink);
    expect(enlace.urlTree?.toString()).toBe('/vendedor/productos/p1');
  });

  it('muestra la imagen del producto o un hueco si no tiene', () => {
    responder(VALORACIONES);

    const imagen = elemento().querySelector<HTMLImageElement>('.ranking-mejor .ranking-item img');
    expect(imagen?.getAttribute('src')).toBe('https://localhost:8081/imagenes/productos/teclado.jpg');
    expect(elemento().querySelectorAll('.producto-sin-imagen').length).toBe(2);
  });

  it('avisa de que todavía no hay valoraciones y no pinta rankings', () => {
    responder({ notaMedia: null, totalValoraciones: 0, mejorValorados: [], peorValorados: [] });

    expect(elemento().textContent).toContain('Todavía no tienes valoraciones');
    expect(elemento().querySelector('.nota-media')).toBeNull();
    expect(elemento().querySelector('.ranking')).toBeNull();
  });

  it('muestra un error con opción de reintentar y vuelve a cargar al pulsarla', () => {
    backend.expectOne(URL_VALORACIONES_VENDEDOR).flush(null, { status: 500, statusText: 'Error' });
    fixture.detectChanges();

    expect(elemento().querySelector('[role="alert"]')?.textContent).toContain('No se pudieron cargar las valoraciones.');

    elemento().querySelector<HTMLButtonElement>('.secondary-button')?.click();
    responder(VALORACIONES);

    expect(elemento().querySelector('[role="alert"]')).toBeNull();
    expect(elemento().querySelector('.nota-valor strong')?.textContent?.trim()).toBe('4,2');
  });

  it('avisa de que no hay permisos cuando el backend responde 403', () => {
    backend.expectOne(URL_VALORACIONES_VENDEDOR).flush(null, { status: 403, statusText: 'Forbidden' });
    fixture.detectChanges();

    expect(elemento().querySelector('[role="alert"]')?.textContent).toContain('No tienes permisos para ver esta sección.');
    expect(elemento().querySelector('.nota-media')).toBeNull();
  });
});
