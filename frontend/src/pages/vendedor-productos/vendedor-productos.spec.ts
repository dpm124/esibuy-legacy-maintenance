import { registerLocaleData } from '@angular/common';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { RouterLink, provideRouter } from '@angular/router';
import { By } from '@angular/platform-browser';

import localeEs from '@angular/common/locales/es';
import { URL_CATEGORIAS } from '../../services/tienda/categoria.service';
import { VendedorProductos } from './vendedor-productos';

// La tabla muestra los precios en euros con formato español (en la aplicación lo registra app.config.ts)
registerLocaleData(localeEs);

describe('VendedorProductos', () => {
  let fixture: ComponentFixture<VendedorProductos>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [VendedorProductos],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    fixture = TestBed.createComponent(VendedorProductos);
    fixture.detectChanges();
  });

  it('muestra los productos del vendedor que devuelve el backend', () => {
    TestBed.inject(HttpTestingController)
      .expectOne('https://localhost:8081/api/productos/mis-productos')
      .flush([{ id: '1', nombre: 'Teclado mecánico', precio: 74.5, stock: 12, disponible: true, imagen: null }]);
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).querySelector('.product-name')?.textContent).toContain('Teclado mecánico');
    const botonVer = (fixture.nativeElement as HTMLElement).querySelector<HTMLButtonElement>('[title="Ver producto"]');
    expect(botonVer?.disabled).toBe(false);
    const enlaceDetalle = fixture.debugElement.query(By.css('[title="Ver producto"]')).injector.get(RouterLink);
    expect(enlaceDetalle.urlTree?.toString()).toBe('/vendedor/productos/1');
    const enlaceEdicion = fixture.debugElement.query(By.css('[title="Editar producto"]')).injector.get(RouterLink);
    expect(enlaceEdicion.urlTree?.toString()).toBe('/vendedor/productos/1/editar');
  });

  it('muestra sin disponibilidad y bloquea la activación cuando el stock es cero', () => {
    TestBed.inject(HttpTestingController)
      .expectOne('https://localhost:8081/api/productos/mis-productos')
      .flush([{ id: '1', nombre: 'Teclado mecánico', precio: 74.5, stock: 0, disponible: true, imagen: null }]);
    fixture.detectChanges();

    const elemento = fixture.nativeElement as HTMLElement;
    expect(elemento.querySelector('.status-inactive')?.textContent).toContain('No disponible');
    const botonActivar = elemento.querySelector<HTMLButtonElement>('[aria-label="Activar Teclado mecánico"]');
    expect(botonActivar?.disabled).toBe(true);
    expect(botonActivar?.title).toContain('sin stock');
  });

  it('acorta los nombres largos en la tabla y conserva el nombre completo accesible', () => {
    const nombreLargo = 'Alfombrilla XL para escritorio'.repeat(3);
    TestBed.inject(HttpTestingController)
      .expectOne('https://localhost:8081/api/productos/mis-productos')
      .flush([{ id: '1', nombre: nombreLargo, precio: 74.5, stock: 12, disponible: true, imagen: null }]);
    fixture.detectChanges();

    const nombre = (fixture.nativeElement as HTMLElement).querySelector('.product-name');
    expect(nombre?.textContent?.trim()).toBe(`${Array.from(nombreLargo).slice(0, 35).join('')}...`);
    expect(nombre?.getAttribute('title')).toBe(nombreLargo);
    expect(nombre?.getAttribute('aria-label')).toBe(nombreLargo);
  });

  it('abre el formulario sobre el listado de productos', () => {
    const http = TestBed.inject(HttpTestingController);
    http.expectOne('https://localhost:8081/api/productos/mis-productos').flush([]);
    fixture.detectChanges();

    (fixture.nativeElement as HTMLElement).querySelector<HTMLButtonElement>('.heading-actions .primary-button')?.click();
    fixture.detectChanges();
    http.expectOne(`${URL_CATEGORIAS}/publicas`).flush([
      { id: 'abcdef0123456789abcdef01', nombre: 'Informática' }
    ]);
    fixture.detectChanges();

    const elemento = fixture.nativeElement as HTMLElement;
    expect(elemento.querySelector('app-crear-producto')).not.toBeNull();
    expect(elemento.querySelector('#page-title')?.textContent).toContain('Mis productos');
    expect(elemento.querySelector('.products-table')).not.toBeNull();
  });

  it('ordena los productos por precio en ambos sentidos', () => {
    TestBed.inject(HttpTestingController)
      .expectOne('https://localhost:8081/api/productos/mis-productos')
      .flush([
        { id: '1', nombre: 'Teclado mecánico', precio: 74.5, stock: 12, disponible: true, imagen: null },
        { id: '2', nombre: 'Auriculares', precio: 39.9, stock: 24, disponible: true, imagen: null },
        { id: '3', nombre: 'Monitor', precio: 149, stock: 3, disponible: false, imagen: null }
      ]);
    fixture.detectChanges();

    const elemento = fixture.nativeElement as HTMLElement;
    const nombres = () => Array.from(elemento.querySelectorAll('.product-name'))
      .map((producto) => producto.textContent?.trim());
    const botonPrecio = elemento.querySelector('[aria-label="Ordenar por precio"]') as HTMLButtonElement;

    botonPrecio.click();
    fixture.detectChanges();
    expect(nombres()).toEqual(['Auriculares', 'Teclado mecánico', 'Monitor']);

    botonPrecio.click();
    fixture.detectChanges();
    expect(nombres()).toEqual(['Monitor', 'Teclado mecánico', 'Auriculares']);
  });

  it('pide confirmación y refleja el nuevo estado al desactivar un producto', () => {
    const http = TestBed.inject(HttpTestingController);
    http.expectOne('https://localhost:8081/api/productos/mis-productos')
      .flush([{ id: '1', nombre: 'Teclado mecánico', precio: 74.5, stock: 12, disponible: true, imagen: null }]);
    fixture.detectChanges();

    (fixture.nativeElement as HTMLElement)
      .querySelector<HTMLButtonElement>('[aria-label="Desactivar Teclado mecánico"]')
      ?.click();
    fixture.detectChanges();
    expect((fixture.nativeElement as HTMLElement).querySelector('dialog')?.textContent)
      .toContain('¿Seguro que quieres desactivar «Teclado mecánico»?');

    (fixture.nativeElement as HTMLElement).querySelector<HTMLButtonElement>('.boton-confirmar')?.click();
    const peticion = http.expectOne(
      'https://localhost:8081/api/productos/mis-productos/1/disponibilidad'
    );
    expect(peticion.request.method).toBe('PATCH');
    expect(peticion.request.body).toEqual({ disponible: false });
    peticion.flush(null);
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).querySelector('.status-inactive')?.textContent)
      .toContain('No disponible');
    expect((fixture.nativeElement as HTMLElement).querySelector('output.data-success')?.textContent)
      .toContain('desactivado correctamente');
    expect((fixture.nativeElement as HTMLElement).querySelector('app-dialogo-confirmacion')).toBeNull();
  });

  it('muestra el error del backend y mantiene el estado si falla el cambio', () => {
    const http = TestBed.inject(HttpTestingController);
    http.expectOne('https://localhost:8081/api/productos/mis-productos')
      .flush([{ id: '1', nombre: 'Teclado mecánico', precio: 74.5, stock: 12, disponible: true, imagen: null }]);
    fixture.detectChanges();

    (fixture.nativeElement as HTMLElement)
      .querySelector<HTMLButtonElement>('[aria-label="Desactivar Teclado mecánico"]')
      ?.click();
    fixture.detectChanges();
    (fixture.nativeElement as HTMLElement).querySelector<HTMLButtonElement>('.boton-confirmar')?.click();
    http.expectOne('https://localhost:8081/api/productos/mis-productos/1/disponibilidad')
      .flush({ mensaje: 'No se pudo guardar el cambio.' }, { status: 500, statusText: 'Error' });
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).querySelector('.status-active')?.textContent)
      .toContain('Disponible');
    expect((fixture.nativeElement as HTMLElement).querySelector('[role="alert"]')?.textContent)
      .toContain('No se pudo guardar el cambio.');
    expect((fixture.nativeElement as HTMLElement).querySelector('app-dialogo-confirmacion')).not.toBeNull();
  });

  it('ofrece en el menú lateral el acceso a las valoraciones (PBI 286)', () => {
    TestBed.inject(HttpTestingController).expectOne('https://localhost:8081/api/productos/mis-productos').flush([]);
    fixture.detectChanges();

    const enlace = (fixture.nativeElement as HTMLElement).querySelector('a.sidebar-link[href="/vendedor/valoraciones"]');
    expect(enlace?.textContent).toContain('Valoraciones');
  });
});
