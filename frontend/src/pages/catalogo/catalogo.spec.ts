import { registerLocaleData } from '@angular/common';
import localeEs from '@angular/common/locales/es';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import {
  PaginaRespuesta,
  ProductoCatalogo,
  TAMANO_PAGINA_CATALOGO,
} from '../../services/tienda/producto';
import { URL_API } from '../../services/comunes/api.config';
import { SesionService } from '../../services/identidad/sesion.service';
import { NotificacionService } from '../../services/comunes/notificacion.service';
import { ListaProductos } from '../../types/lista-productos';
import { CategoriaOpcion } from '../../types/categoria';
import { Catalogo } from './catalogo';

// HU-16: el catálogo se carga por el endpoint de búsqueda; sin filtros, sin parámetros en la URL.
const URL_BUSCAR = `${URL_API}/productos/catalogo/buscar`;
const URL_CATEGORIAS_PUBLICAS = `${URL_API}/categorias/publicas`;
const URL_LISTAS = `${URL_API}/listas`;
const URL_FAVORITOS = `${URL_API}/listas/favoritos`;

const CATEGORIAS: CategoriaOpcion[] = [
  { id: 'cat-1', nombre: 'Informática' },
  { id: 'cat-2', nombre: 'Hogar' },
];

const PRODUCTOS: ProductoCatalogo[] = [
  {
    id: 'producto-1',
    nombre: 'Portátil de prueba',
    precio: 49.99,
    imagen: 'portatil.png',
    categorias: ['Informática'],
    pocoStock: true,
    requierePremium: false,
    mediaValoracion: null,
  },
  {
    id: 'producto-2',
    nombre: 'Teclado de prueba',
    precio: 19.5,
    imagen: null,
    categorias: [],
    pocoStock: false,
    requierePremium: false,
    mediaValoracion: null,
  },
];

const FAVORITOS: ListaProductos = {
  id: 'lista-favoritos',
  usuarioId: 'usuario-1',
  nombre: 'Favoritos',
  esFavoritos: true,
  productosId: [],
};

describe('Catalogo', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    registerLocaleData(localeEs);
    localStorage.clear();
    TestBed.configureTestingModule({
      imports: [Catalogo],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    TestBed.inject(SesionService).guardarSesion({
      email: 'l@esibuy.com',
      nombre: 'Laura',
      rol: 'CLIENTE',
    });
  });

  afterEach(() => {
    http.verify();
    TestBed.inject(NotificacionService).ocultar();
  });

  function paginaDe(
    productos: ProductoCatalogo[] = [],
    opciones: { totalElements?: number; totalPages?: number; number?: number; size?: number } = {},
  ): PaginaRespuesta<ProductoCatalogo> {
    const size = opciones.size ?? TAMANO_PAGINA_CATALOGO;
    const totalElements = opciones.totalElements ?? productos.length;
    const totalPages =
      opciones.totalPages ?? (totalElements === 0 ? 0 : Math.ceil(totalElements / size));
    const number = opciones.number ?? 0;
    return {
      content: productos,
      totalElements,
      totalPages,
      number,
      size,
      first: number === 0,
      last: totalPages === 0 || number >= totalPages - 1,
    };
  }

  /** Crea el catálogo y responde a sus tres peticiones iniciales: categorías, catálogo paginado y Favoritos. */
  function cargarCatalogo(
    productos: ProductoCatalogo[] = [],
    opcionesPagina?: { totalElements?: number; totalPages?: number; number?: number },
  ): {
    fixture: ComponentFixture<Catalogo>;
    pagina: HTMLElement;
  } {
    const fixture = TestBed.createComponent(Catalogo);
    fixture.detectChanges();
    http.expectOne(URL_CATEGORIAS_PUBLICAS).flush(CATEGORIAS);
    const peticion = http.expectOne((req) => req.url === URL_BUSCAR);
    expect(peticion.request.params.get('page')).toBe('0');
    expect(peticion.request.params.get('size')).toBe(String(TAMANO_PAGINA_CATALOGO));
    peticion.flush(paginaDe(productos, opcionesPagina));
    http.expectOne(URL_FAVORITOS).flush(FAVORITOS);
    fixture.detectChanges();

    return { fixture, pagina: fixture.nativeElement as HTMLElement };
  }

  it('saluda al cliente por su nombre', () => {
    const { pagina } = cargarCatalogo();

    expect(pagina.querySelector('h1')?.textContent).toContain('Laura');
  });

  it('muestra las tarjetas del catálogo con precio, favoritos y aviso de poco stock', () => {
    const { pagina } = cargarCatalogo(PRODUCTOS);

    expect(pagina.querySelectorAll('.product-card')).toHaveLength(2);
    expect(pagina.querySelector('.product-price')?.textContent).toContain('49,99');
    expect(pagina.querySelector('.favorite-button')?.getAttribute('aria-pressed')).toBe('false');
    expect(pagina.querySelector('.stock-warning')?.textContent).toContain('¡Poco stock!');
    expect(pagina.querySelector('.product-image')?.getAttribute('src')).toContain(
      '/imagenes/productos/portatil.png',
    );
    expect(pagina.querySelectorAll('.list-button')).toHaveLength(2);
  });

  it('retira del catálogo un producto que se agota al intentar añadirlo a la cesta', () => {
    const { fixture, pagina } = cargarCatalogo(PRODUCTOS);

    (pagina.querySelector('.cart-button') as HTMLButtonElement).click();
    http.expectOne(`${URL_API}/cesta/lineas`).flush(
      { mensaje: 'Sin stock' },
      { status: 409, statusText: 'Conflict' },
    );
    fixture.detectChanges();

    const recarga = http.expectOne((req) => req.url === URL_BUSCAR);
    expect(recarga.request.params.get('page')).toBe('0');
    recarga.flush(paginaDe([PRODUCTOS[1]], { totalElements: 1, totalPages: 1 }));
    fixture.detectChanges();

    const tarjetas = Array.from(pagina.querySelectorAll('.product-card'));
    expect(tarjetas).toHaveLength(1);
    expect(tarjetas[0].textContent).toContain('Teclado de prueba');
    expect(tarjetas[0].textContent).not.toContain('Portátil de prueba');
    expect(pagina.querySelector('.catalog-aviso-error')?.textContent).toContain('puede haberse agotado');
  });

  it('abre el selector de listas al pulsar el botón de añadir a una lista', () => {
    const { fixture, pagina } = cargarCatalogo(PRODUCTOS);

    (pagina.querySelector('.list-button') as HTMLButtonElement).click();
    fixture.detectChanges();

    http.expectOne(URL_LISTAS).flush([FAVORITOS]);
    fixture.detectChanges();

    const modal = pagina.querySelector('app-selector-lista');
    expect(modal).not.toBeNull();
    expect(modal?.textContent).toContain('Añadir a una lista');
    expect(modal?.textContent).toContain('Favoritos');
    expect(modal?.textContent).toContain('Portátil de prueba');
  });

  it('añade y quita el producto de favoritos con el corazón y avisa al usuario', () => {
    const { fixture, pagina } = cargarCatalogo(PRODUCTOS);
    const corazon = pagina.querySelector('.favorite-button') as HTMLButtonElement;

    corazon.click();
    fixture.detectChanges();

    const alta = http.expectOne(`${URL_API}/listas/lista-favoritos/productos/producto-1`);
    expect(alta.request.method).toBe('POST');
    alta.flush({ ...FAVORITOS, productosId: ['producto-1'] });
    fixture.detectChanges();

    expect(corazon.getAttribute('aria-pressed')).toBe('true');
    expect(TestBed.inject(NotificacionService).notificacion()?.mensaje).toContain(
      'se ha añadido a Favoritos',
    );

    corazon.click();
    fixture.detectChanges();

    const baja = http.expectOne(`${URL_API}/listas/lista-favoritos/productos/producto-1`);
    expect(baja.request.method).toBe('DELETE');
    baja.flush(FAVORITOS);
    fixture.detectChanges();

    expect(corazon.getAttribute('aria-pressed')).toBe('false');
    expect(TestBed.inject(NotificacionService).notificacion()?.mensaje).toContain(
      'se ha quitado de Favoritos',
    );
  });

  // --- HU-16: buscar y filtrar en el catálogo ---

  it('HU-16: ofrece las categorías en el desplegable de filtros', () => {
    const { pagina } = cargarCatalogo(PRODUCTOS);

    const opciones = Array.from(pagina.querySelectorAll('#filtro-categoria option')).map((o) =>
      o.textContent?.trim(),
    );
    expect(opciones).toContain('Todas');
    expect(opciones).toContain('Informática');
    expect(opciones).toContain('Hogar');
  });

  it('HU-16: busca por nombre de forma dinámica al escribir (sin botón «Buscar»)', () => {
    const { fixture, pagina } = cargarCatalogo(PRODUCTOS);

    const input = pagina.querySelector('#filtro-nombre') as HTMLInputElement;
    input.value = 'tecla';
    input.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    const peticion = http.expectOne((req) => req.url === URL_BUSCAR);
    expect(peticion.request.params.get('nombre')).toBe('tecla');
    expect(peticion.request.params.get('page')).toBe('0');
    peticion.flush(paginaDe([PRODUCTOS[1]]));
    fixture.detectChanges();

    expect(pagina.querySelectorAll('.product-card')).toHaveLength(1);
    expect(pagina.querySelector('.product-name')?.textContent).toContain('Teclado de prueba');
  });

  it('HU-16: no existe el botón «Buscar»; el filtrado es dinámico', () => {
    const { pagina } = cargarCatalogo(PRODUCTOS);

    expect(pagina.querySelector('.catalog-filters button[type="submit"]')).toBeNull();
  });

  it('HU-16: filtra en cuanto se cambia un desplegable, sin pulsar nada más', () => {
    const { fixture, pagina } = cargarCatalogo(PRODUCTOS);

    const select = pagina.querySelector('#filtro-categoria') as HTMLSelectElement;
    select.value = 'Informática';
    select.dispatchEvent(new Event('change'));
    fixture.detectChanges();

    const peticion = http.expectOne((req) => req.url === URL_BUSCAR);
    expect(peticion.request.params.get('categoria')).toBe('Informática');
    peticion.flush(paginaDe([PRODUCTOS[0]]));
    fixture.detectChanges();

    expect(pagina.querySelectorAll('.product-card')).toHaveLength(1);
  });

  it('HU-16: combina varios filtros; cada cambio busca con los criterios acumulados', () => {
    const { fixture, pagina } = cargarCatalogo(PRODUCTOS);

    // Primer filtro: al marcar favoritos ya se busca con ese criterio.
    const favoritos = pagina.querySelector('.filter-favoritos input') as HTMLInputElement;
    favoritos.checked = true;
    favoritos.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    const primera = http.expectOne((req) => req.url === URL_BUSCAR);
    expect(primera.request.params.get('soloFavoritos')).toBe('true');
    primera.flush(paginaDe(PRODUCTOS));
    fixture.detectChanges();

    // Segundo filtro: al elegir disponibilidad se busca con los dos a la vez.
    const disponibilidad = pagina.querySelector('#filtro-disponibilidad') as HTMLSelectElement;
    disponibilidad.value = 'HOLGADO';
    disponibilidad.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    const segunda = http.expectOne((req) => req.url === URL_BUSCAR);
    expect(segunda.request.params.get('soloFavoritos')).toBe('true');
    expect(segunda.request.params.get('disponibilidad')).toBe('HOLGADO');
    segunda.flush(paginaDe([PRODUCTOS[1]]));
    fixture.detectChanges();

    expect(pagina.querySelectorAll('.product-card')).toHaveLength(1);
  });

  it('HU-16: muestra un mensaje informativo cuando ningún producto cumple los filtros', () => {
    const { fixture, pagina } = cargarCatalogo(PRODUCTOS);

    const disponibilidad = pagina.querySelector('#filtro-disponibilidad') as HTMLSelectElement;
    disponibilidad.value = 'POCO';
    disponibilidad.dispatchEvent(new Event('change'));
    fixture.detectChanges();

    http.expectOne((req) => req.url === URL_BUSCAR).flush(paginaDe([]));
    fixture.detectChanges();

    expect(pagina.querySelector('.catalog-message')?.textContent).toContain(
      'No hay productos que coincidan con tu búsqueda',
    );
    expect(pagina.querySelector('.catalog-message button')).not.toBeNull();
  });

  it('HU-16: «Quitar filtros» está siempre visible y limpia los filtros recargando el catálogo', () => {
    const { fixture, pagina } = cargarCatalogo(PRODUCTOS);

    // Está visible aunque no haya ningún filtro aplicado todavía.
    const botonQuitar = pagina.querySelector('.catalog-filters .secondary-button');
    expect(botonQuitar?.textContent).toContain('Quitar filtros');

    const disponibilidad = pagina.querySelector('#filtro-disponibilidad') as HTMLSelectElement;
    disponibilidad.value = 'POCO';
    disponibilidad.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    http.expectOne((req) => req.url === URL_BUSCAR).flush(paginaDe([PRODUCTOS[0]]));
    fixture.detectChanges();

    (botonQuitar as HTMLButtonElement).click();
    fixture.detectChanges();

    const peticion = http.expectOne((req) => req.url === URL_BUSCAR);
    expect(peticion.request.params.keys().sort()).toEqual(['page', 'size']);
    expect(peticion.request.params.get('page')).toBe('0');
    peticion.flush(paginaDe(PRODUCTOS));
    fixture.detectChanges();

    expect(pagina.querySelectorAll('.product-card')).toHaveLength(2);
  });

  it('HU-16: el corazón de un producto favorito se marca como activo (rojo)', () => {
    const favoritoConProducto: ListaProductos = { ...FAVORITOS, productosId: ['producto-1'] };
    const fixture = TestBed.createComponent(Catalogo);
    fixture.detectChanges();
    http.expectOne(URL_CATEGORIAS_PUBLICAS).flush(CATEGORIAS);
    http.expectOne((req) => req.url === URL_BUSCAR).flush(paginaDe(PRODUCTOS));
    http.expectOne(URL_FAVORITOS).flush(favoritoConProducto);
    fixture.detectChanges();

    const pagina = fixture.nativeElement as HTMLElement;
    const corazon = pagina.querySelector('.favorite-button') as HTMLButtonElement;
    expect(corazon.classList.contains('favorite-active')).toBe(true);
    expect(corazon.getAttribute('aria-pressed')).toBe('true');
    expect(corazon.querySelector('.material-symbols-outlined')?.textContent?.trim()).toBe('favorite');
  });

  // --- Paginación del catálogo ---

  it('muestra el total real de elementos y navega entre páginas con los controles', () => {
    const { fixture, pagina } = cargarCatalogo(PRODUCTOS, {
      totalElements: 30,
      totalPages: 3,
      number: 0,
    });

    expect(pagina.querySelector('.result-count')?.textContent?.trim()).toBe('30 productos');
    const nav = pagina.querySelector('.catalog-pagination');
    expect(nav).not.toBeNull();
    expect(pagina.querySelector('.pagination-summary')?.textContent).toContain('Página 1 de 3');

    const botonesNav = Array.from(pagina.querySelectorAll('.pagination-nav')) as HTMLButtonElement[];
    expect(botonesNav[0].disabled).toBe(true); // Anterior deshabilitado en página 0
    expect(botonesNav[1].disabled).toBe(false); // Siguiente habilitado

    botonesNav[1].click();
    fixture.detectChanges();

    const peticionPagina1 = http.expectOne((req) => req.url === URL_BUSCAR);
    expect(peticionPagina1.request.params.get('page')).toBe('1');
    peticionPagina1.flush(paginaDe([PRODUCTOS[1]], { totalElements: 30, totalPages: 3, number: 1 }));
    fixture.detectChanges();

    expect(pagina.querySelector('.pagination-summary')?.textContent).toContain('Página 2 de 3');
    expect(pagina.querySelector('.pagination-page[aria-current="page"]')?.textContent?.trim()).toBe(
      '2',
    );
  });

  it('reinicia a page = 0 al aplicar o limpiar el filtro por estrellas desde una página posterior', () => {
    const { fixture, pagina } = cargarCatalogo(PRODUCTOS, {
      totalElements: 30,
      totalPages: 3,
      number: 0,
    });

    // Avanzar a página 2 (índice 1)
    const botonSiguiente = pagina.querySelectorAll('.pagination-nav')[1] as HTMLButtonElement;
    botonSiguiente.click();
    fixture.detectChanges();
    http
      .expectOne((req) => req.url === URL_BUSCAR && req.params.get('page') === '1')
      .flush(paginaDe(PRODUCTOS, { totalElements: 30, totalPages: 3, number: 1 }));
    fixture.detectChanges();

    // Aplicar filtro de valoración mínima -> debe volver a page = 0
    const selectValoracion = pagina.querySelector('#filtro-valoracion') as HTMLSelectElement;
    selectValoracion.value = '4';
    selectValoracion.dispatchEvent(new Event('change'));
    fixture.detectChanges();

    const peticionConEstrellas = http.expectOne((req) => req.url === URL_BUSCAR);
    expect(peticionConEstrellas.request.params.get('page')).toBe('0');
    expect(peticionConEstrellas.request.params.get('valoracionMin')).toBe('4');
    peticionConEstrellas.flush(
      paginaDe([PRODUCTOS[0]], { totalElements: 20, totalPages: 2, number: 0 }),
    );
    fixture.detectChanges();

    // Ir a página 2 dentro del filtro de estrellas
    const siguienteConFiltro = pagina.querySelectorAll('.pagination-nav')[1] as HTMLButtonElement;
    siguienteConFiltro.click();
    fixture.detectChanges();
    http
      .expectOne(
        (req) =>
          req.url === URL_BUSCAR &&
          req.params.get('page') === '1' &&
          req.params.get('valoracionMin') === '4',
      )
      .flush(paginaDe([PRODUCTOS[1]], { totalElements: 20, totalPages: 2, number: 1 }));
    fixture.detectChanges();

    // Limpiar el filtro de estrellas -> debe volver a page = 0
    selectValoracion.value = '';
    selectValoracion.dispatchEvent(new Event('change'));
    fixture.detectChanges();

    const peticionSinEstrellas = http.expectOne((req) => req.url === URL_BUSCAR);
    expect(peticionSinEstrellas.request.params.get('page')).toBe('0');
    expect(peticionSinEstrellas.request.params.get('valoracionMin')).toBeNull();
    peticionSinEstrellas.flush(paginaDe(PRODUCTOS, { totalElements: 30, totalPages: 3, number: 0 }));
    fixture.detectChanges();
  });

  it('muestra un aviso amigable ante fallos de red y permite reintentar', () => {
    const fixture = TestBed.createComponent(Catalogo);
    fixture.detectChanges();
    http.expectOne(URL_CATEGORIAS_PUBLICAS).flush(CATEGORIAS);
    http
      .expectOne((req) => req.url === URL_BUSCAR)
      .error(new ProgressEvent('error'), { status: 0, statusText: 'Unknown Error' });
    http.expectOne(URL_FAVORITOS).flush(FAVORITOS);
    fixture.detectChanges();

    const pagina = fixture.nativeElement as HTMLElement;
    expect(pagina.querySelector('.catalog-error')?.textContent).toContain(
      'No se pudo conectar con ESIBuy',
    );

    const botonReintentar = pagina.querySelector('.catalog-error button') as HTMLButtonElement;
    botonReintentar.click();
    fixture.detectChanges();

    http.expectOne((req) => req.url === URL_BUSCAR).flush(paginaDe(PRODUCTOS));
    fixture.detectChanges();

    expect(pagina.querySelectorAll('.product-card')).toHaveLength(2);
  });
});