import { registerLocaleData } from '@angular/common';
import localeEs from '@angular/common/locales/es';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { PaginaRespuesta } from '../../../types/pagina-respuesta';
import { ProductoAdminResumen, TAMANO_PAGINA_CATALOGO } from '../../../services/tienda/producto';
import { URL_API } from '../../../services/comunes/api.config';
import { PanelProductosAdminComponent } from './panel-productos-admin.component';

const URL_PRODUCTOS = `${URL_API}/admin/productos`;

const PRODUCTO: ProductoAdminResumen = {
  id: 'producto-1',
  nombre: 'Teclado',
  precio: 25,
  stock: 5,
  disponible: true,
  imagen: null,
  vendedorId: 'vendedor-1',
  nombreVendedor: 'Ana',
  emailVendedor: 'ana@example.com',
  estadoVendedor: 'ACTIVO',
};

describe('PanelProductosAdminComponent', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    registerLocaleData(localeEs);
    TestBed.configureTestingModule({
      imports: [PanelProductosAdminComponent],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  function pagina(
    content: ProductoAdminResumen[],
    number: number,
    totalElements: number,
    totalPages: number,
  ): PaginaRespuesta<ProductoAdminResumen> {
    return {
      content,
      totalElements,
      totalPages,
      number,
      size: TAMANO_PAGINA_CATALOGO,
      first: number === 0,
      last: number >= totalPages - 1,
    };
  }

  function crearPanel(): {
    fixture: ComponentFixture<PanelProductosAdminComponent>;
    elemento: HTMLElement;
  } {
    const fixture = TestBed.createComponent(PanelProductosAdminComponent);
    fixture.detectChanges();

    const peticion = http.expectOne((request) => request.url === URL_PRODUCTOS);
    expect(peticion.request.params.get('page')).toBe('0');
    expect(peticion.request.params.get('size')).toBe(String(TAMANO_PAGINA_CATALOGO));
    expect(peticion.request.params.get('sort')).toBe('producto,asc');
    peticion.flush(pagina([PRODUCTO], 0, 30, 3));
    fixture.detectChanges();

    return { fixture, elemento: fixture.nativeElement as HTMLElement };
  }

  it('muestra el total y los controles de navegación de la página del servidor', () => {
    const { fixture, elemento } = crearPanel();

    expect(elemento.querySelector('.result-count')?.textContent).toContain('30 productos');
    expect(elemento.querySelectorAll('.products-table tbody tr')).toHaveLength(1);
    expect(elemento.querySelector('.table-pagination')?.textContent).toContain('Página 1 de 3');

    elemento.querySelectorAll<HTMLButtonElement>('.pagination-nav')[1].click();
    fixture.detectChanges();
    const segundaPagina = http.expectOne((request) => request.url === URL_PRODUCTOS);
    expect(segundaPagina.request.params.get('page')).toBe('1');
    segundaPagina.flush(pagina([PRODUCTO], 1, 30, 3));
    fixture.detectChanges();
    expect(elemento.querySelector('.pagination-summary')?.textContent).toContain('Página 2 de 3');
  });

  it('aplica los filtros sobre el servidor y los resultados vuelven a la primera página', () => {
    const { fixture, elemento } = crearPanel();
    elemento.querySelectorAll<HTMLButtonElement>('.pagination-nav')[1].click();
    fixture.detectChanges();
    http.expectOne((request) => request.url === URL_PRODUCTOS).flush(pagina([PRODUCTO], 1, 30, 3));
    fixture.detectChanges();

    const filtroDisponibilidad = elemento.querySelector('select') as HTMLSelectElement;
    filtroDisponibilidad.value = 'DISPONIBLE';
    filtroDisponibilidad.dispatchEvent(new Event('change'));
    fixture.detectChanges();

    const resultadosFiltrados = http.expectOne((request) => request.url === URL_PRODUCTOS);
    expect(resultadosFiltrados.request.params.get('page')).toBe('0');
    expect(resultadosFiltrados.request.params.get('disponible')).toBe('true');
    expect(resultadosFiltrados.request.params.get('estadoVendedor')).toBeNull();
    resultadosFiltrados.flush(pagina([PRODUCTO], 0, 1, 1));
    fixture.detectChanges();

    expect(elemento.querySelector('.table-pagination')).toBeNull();
    expect(elemento.querySelectorAll('.products-table tbody tr')).toHaveLength(1);
  });

  it('envía la búsqueda al backend y vuelve a la primera página', async () => {
    const { fixture, elemento } = crearPanel();
    const buscador = elemento.querySelector('input[type="search"]') as HTMLInputElement;
    buscador.value = 'teclado';
    buscador.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    await new Promise((resolve) => setTimeout(resolve, 300));
    fixture.detectChanges();

    const resultados = http.expectOne((request) => request.url === URL_PRODUCTOS);
    expect(resultados.request.params.get('page')).toBe('0');
    expect(resultados.request.params.get('busqueda')).toBe('teclado');
    resultados.flush(pagina([PRODUCTO], 0, 1, 1));
    fixture.detectChanges();
    expect(elemento.querySelectorAll('.products-table tbody tr')).toHaveLength(1);
  });
});
