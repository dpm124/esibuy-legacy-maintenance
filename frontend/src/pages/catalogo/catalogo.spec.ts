import { registerLocaleData } from '@angular/common';
import localeEs from '@angular/common/locales/es';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { ProductoCatalogo } from '../../services/tienda/producto';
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

  /** Crea el catálogo y responde a sus tres peticiones iniciales: categorías, catálogo y Favoritos. */
  function cargarCatalogo(productos: ProductoCatalogo[] = []): {
    fixture: ComponentFixture<Catalogo>;
    pagina: HTMLElement;
  } {
    const fixture = TestBed.createComponent(Catalogo);
    fixture.detectChanges();
    http.expectOne(URL_CATEGORIAS_PUBLICAS).flush(CATEGORIAS);
    http.expectOne(URL_BUSCAR).flush(productos);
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
    peticion.flush([PRODUCTOS[1]]);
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
    peticion.flush([PRODUCTOS[0]]);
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
    primera.flush(PRODUCTOS);
    fixture.detectChanges();

    // Segundo filtro: al elegir disponibilidad se busca con los dos a la vez.
    const disponibilidad = pagina.querySelector('#filtro-disponibilidad') as HTMLSelectElement;
    disponibilidad.value = 'HOLGADO';
    disponibilidad.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    const segunda = http.expectOne((req) => req.url === URL_BUSCAR);
    expect(segunda.request.params.get('soloFavoritos')).toBe('true');
    expect(segunda.request.params.get('disponibilidad')).toBe('HOLGADO');
    segunda.flush([PRODUCTOS[1]]);
    fixture.detectChanges();

    expect(pagina.querySelectorAll('.product-card')).toHaveLength(1);
  });

  it('HU-16: muestra un mensaje informativo cuando ningún producto cumple los filtros', () => {
    const { fixture, pagina } = cargarCatalogo(PRODUCTOS);

    const disponibilidad = pagina.querySelector('#filtro-disponibilidad') as HTMLSelectElement;
    disponibilidad.value = 'POCO';
    disponibilidad.dispatchEvent(new Event('change'));
    fixture.detectChanges();

    http.expectOne((req) => req.url === URL_BUSCAR).flush([]);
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
    http.expectOne((req) => req.url === URL_BUSCAR).flush([PRODUCTOS[0]]);
    fixture.detectChanges();

    (botonQuitar as HTMLButtonElement).click();
    fixture.detectChanges();

    const peticion = http.expectOne((req) => req.url === URL_BUSCAR);
    expect(peticion.request.params.keys()).toHaveLength(0);
    peticion.flush(PRODUCTOS);
    fixture.detectChanges();

    expect(pagina.querySelectorAll('.product-card')).toHaveLength(2);
  });

  it('HU-16: el corazón de un producto favorito se marca como activo (rojo)', () => {
    const favoritoConProducto: ListaProductos = { ...FAVORITOS, productosId: ['producto-1'] };
    const fixture = TestBed.createComponent(Catalogo);
    fixture.detectChanges();
    http.expectOne(URL_CATEGORIAS_PUBLICAS).flush(CATEGORIAS);
    http.expectOne(URL_BUSCAR).flush(PRODUCTOS);
    http.expectOne(URL_FAVORITOS).flush(favoritoConProducto);
    fixture.detectChanges();

    const pagina = fixture.nativeElement as HTMLElement;
    const corazon = pagina.querySelector('.favorite-button') as HTMLButtonElement;
    expect(corazon.classList.contains('favorite-active')).toBe(true);
    expect(corazon.getAttribute('aria-pressed')).toBe('true');
    expect(corazon.querySelector('.material-symbols-outlined')?.textContent?.trim()).toBe('favorite');
  });
});