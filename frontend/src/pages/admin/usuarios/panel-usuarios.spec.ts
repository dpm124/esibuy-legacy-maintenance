import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { PaginaRespuesta } from '../../../types/pagina-respuesta';
import { Usuario } from '../../../types/usuario';
import { URL_API } from '../../../services/comunes/api.config';
import { TAMANO_PAGINA_USUARIOS } from '../../../services/identidad/usuario.service';
import {
  URL_PRODUCTOS_MEJOR_VALORADOS_GLOBAL,
  URL_PRODUCTOS_MAS_VENDIDOS_GLOBAL,
  URL_VENDEDORES_MEJOR_VALORADOS_GLOBAL,
} from '../../../services/tienda/estadistica-admin.service';
import { PanelUsuarios } from './panel-usuarios';

const URL_USUARIOS = `${URL_API}/usuarios`;

const USUARIOS: Usuario[] = [
  {
    id: 'usuario-1',
    nombre: 'Ana',
    apellidos: 'Pérez',
    email: 'ana@example.com',
    rol: 'CLIENTE',
    estado: 'ACTIVO',
    fechaRegistro: '2025-01-01',
  },
  {
    id: 'usuario-2',
    nombre: 'Luis',
    apellidos: 'Gómez',
    email: 'luis@example.com',
    rol: 'CLIENTE',
    estado: 'ACTIVO',
    fechaRegistro: '2025-01-02',
  },
];

describe('PanelUsuarios', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      imports: [PanelUsuarios],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  function pagina(
    content: Usuario[],
    number: number,
    totalElements: number,
    totalPages: number,
  ): PaginaRespuesta<Usuario> {
    return {
      content,
      totalElements,
      totalPages,
      number,
      size: TAMANO_PAGINA_USUARIOS,
      first: number === 0,
      last: number >= totalPages - 1,
    };
  }

  function crearPanel(
    totalElements = 30,
    totalPages = 3,
  ): { fixture: ComponentFixture<PanelUsuarios>; pagina: HTMLElement } {
    const fixture = TestBed.createComponent(PanelUsuarios);
    fixture.detectChanges();

    const peticion = http.expectOne((request) => request.url === URL_USUARIOS);
    expect(peticion.request.params.get('page')).toBe('0');
    expect(peticion.request.params.get('size')).toBe(String(TAMANO_PAGINA_USUARIOS));
    expect(peticion.request.params.get('sort')).toBe('nombre,asc');
    peticion.flush(pagina(USUARIOS, 0, totalElements, totalPages));
    fixture.detectChanges();

    return { fixture, pagina: fixture.nativeElement as HTMLElement };
  }

  it('muestra el total de registros y la página recibida sin exponer identificadores', () => {
    const { pagina } = crearPanel();

    expect(pagina.querySelector('.result-count')?.textContent).toContain('30 usuarios');
    expect(pagina.querySelectorAll('.users-table tbody tr')).toHaveLength(2);
    expect(pagina.querySelector('.users-table')?.textContent).not.toContain('usuario-1');
    expect(pagina.querySelector('.table-pagination')?.textContent).toContain('Página 1 de 3');
  });

  it('abre la pestaña protegida de estadísticas globales desde la navegación del panel', () => {
    const { fixture, pagina: elemento } = crearPanel();
    const pestana = elemento.querySelector<HTMLButtonElement>('#estadisticas-tab');
    expect(pestana).not.toBeNull();

    pestana?.click();
    fixture.detectChanges();
    http.expectOne(URL_PRODUCTOS_MAS_VENDIDOS_GLOBAL).flush([]);
    http.expectOne(URL_PRODUCTOS_MEJOR_VALORADOS_GLOBAL).flush([]);
    http.expectOne(URL_VENDEDORES_MEJOR_VALORADOS_GLOBAL).flush([]);
    fixture.detectChanges();

    expect(pestana?.getAttribute('aria-selected')).toBe('true');
    expect(elemento.querySelector('#estadisticas-panel')).not.toBeNull();
    expect(elemento.querySelector('#estadisticas-panel')?.textContent)
      .toContain('Aún no hay ventas registradas.');
    expect(elemento.querySelector('#estadisticas-panel')?.textContent)
      .toContain('Aún no hay vendedores con valoraciones registradas.');
  });

  it('avanza de página y reinicia a la primera al cambiar un filtro', () => {
    const { fixture, pagina: elemento } = crearPanel();
    const controles = elemento.querySelectorAll<HTMLButtonElement>('.pagination-nav');
    controles[1].click();
    fixture.detectChanges();

    const segundaPagina = http.expectOne((request) => request.url === URL_USUARIOS);
    expect(segundaPagina.request.params.get('page')).toBe('1');
    segundaPagina.flush(pagina([USUARIOS[1]], 1, 30, 3));
    fixture.detectChanges();
    expect(elemento.querySelector('.pagination-summary')?.textContent).toContain('Página 2 de 3');

    const filtroRol = elemento.querySelector('select') as HTMLSelectElement;
    filtroRol.value = 'CLIENTE';
    filtroRol.dispatchEvent(new Event('change'));
    fixture.detectChanges();

    const resultadosFiltrados = http.expectOne((request) => request.url === URL_USUARIOS);
    expect(resultadosFiltrados.request.params.get('page')).toBe('0');
    expect(resultadosFiltrados.request.params.get('rol')).toBe('CLIENTE');
    resultadosFiltrados.flush(pagina([USUARIOS[0]], 0, 1, 1));
    fixture.detectChanges();

    expect(elemento.querySelector('.table-pagination')).toBeNull();
    expect(elemento.querySelectorAll('.users-table tbody tr')).toHaveLength(1);
  });

  it('envía la búsqueda al backend y vuelve a la primera página', async () => {
    const { fixture, pagina: elemento } = crearPanel();
    const buscador = elemento.querySelector('input[type="search"]') as HTMLInputElement;
    buscador.value = '  ana  ';
    buscador.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    await new Promise((resolve) => setTimeout(resolve, 300));
    fixture.detectChanges();

    const resultados = http.expectOne((request) => request.url === URL_USUARIOS);
    expect(resultados.request.params.get('page')).toBe('0');
    expect(resultados.request.params.get('busqueda')).toBe('ana');
    resultados.flush(pagina([USUARIOS[0]], 0, 1, 1));
    fixture.detectChanges();

    expect(elemento.querySelectorAll('.users-table tbody tr')).toHaveLength(1);
  });
});
