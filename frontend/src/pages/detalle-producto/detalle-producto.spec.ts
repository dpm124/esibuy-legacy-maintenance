import { registerLocaleData } from '@angular/common';
import localeEs from '@angular/common/locales/es';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { By } from '@angular/platform-browser';
import { RouterLink, provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { URL_API } from '../../services/comunes/api.config';
import { NotificacionService } from '../../services/comunes/notificacion.service';
import { DetalleProducto } from './detalle-producto';

registerLocaleData(localeEs);

describe('DetalleProducto para vendedor', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [DetalleProducto],
      providers: [
        provideRouter([
          {
            path: 'vendedor/productos/:id',
            component: DetalleProducto,
            data: { rol: 'VENDEDOR' },
          },
          {
            path: 'catalogo/detalle-producto/:id',
            component: DetalleProducto,
            data: { rol: 'CLIENTE' },
          },
        ]),
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    }).compileComponents();
  });

  it('carga y presenta el detalle de gestión devuelto por la API', async () => {
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/vendedor/productos/producto-1', DetalleProducto);

    TestBed.inject(HttpTestingController)
      .expectOne('https://localhost:8081/api/productos/mis-productos/producto-1')
      .flush({
        id: 'producto-1',
        nombre: 'Teclado mecánico',
        descripcion: 'Teclado compacto',
        precio: 79.9,
        imagen: '/imagenes/productos/teclado-mecanico.jpg',
        categorias: ['Informática'],
        stock: 3,
        disponible: false,
        descuento: 10,
        descuentoPremium: 15,
        fechaCreacion: '2026-10-22T12:00:00Z',
      });
    harness.detectChanges();

    const pagina = harness.routeNativeElement as HTMLElement;
    expect(pagina.querySelector('h1')?.textContent).toContain('Teclado mecánico');
    expect(pagina.querySelector('.product-description')?.textContent).toContain('Teclado compacto');
    expect(pagina.querySelector('.product-categories')?.textContent).toContain('Informática');
    expect(pagina.querySelector('.product-stock')?.textContent).toContain('3');
    expect(pagina.querySelector('.seller-product-status')?.textContent).toContain('No visible');
    expect(pagina.querySelector('.seller-product-details')?.textContent).toContain('10 %');
    expect(pagina.querySelector('.seller-product-details')?.textContent).toContain('15 %');
    expect(pagina.querySelector('.product-created')?.textContent).toContain('22/10/2026');
    expect(pagina.querySelector('.rating-placeholder')).toBeNull();
    const enlaceEditar = harness.routeDebugElement!
      .query(By.css('.edit-product-link'))
      .injector.get(RouterLink);
    expect(enlaceEditar.urlTree?.toString()).toBe('/vendedor/productos/producto-1/editar');
    TestBed.inject(HttpTestingController).verify();
  });

  it('muestra el detalle Premium a un cliente estándar con una invitación en lugar de compra', async () => {
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/catalogo/detalle-producto/producto-premium', DetalleProducto);

    TestBed.inject(HttpTestingController)
      .expectOne('https://localhost:8081/api/productos/catalogo/producto-premium')
      .flush({
        id: 'producto-premium',
        nombre: 'Producto exclusivo',
        descripcion: 'Disponible para clientes Premium',
        precio: 79.9,
        imagen: null,
        categorias: ['Informática'],
        pocoStock: false,
        requierePremium: true,
      });
    harness.detectChanges();
    TestBed.inject(HttpTestingController)
      .expectOne(`${URL_API}/listas/favoritos`)
      .flush({
        id: 'lista-favoritos',
        usuarioId: 'usuario-1',
        nombre: 'Favoritos',
        esFavoritos: true,
        productosId: [],
      });
    harness.detectChanges();

    const pagina = harness.routeNativeElement as HTMLElement;
    expect(pagina.querySelector('.premium-cta-detail')?.textContent)
      .toContain('Hazte cliente Premium para poder comprarlo.');
    expect(pagina.querySelector('.product-actions .premium-cta')).not.toBeNull();
    expect(pagina.querySelector('.product-actions .cart-button')).toBeNull();

    // HU-19: el detalle del cliente carga también las valoraciones del producto
    expect(pagina.querySelector('app-valoracion-producto')).not.toBeNull();
    TestBed.inject(HttpTestingController)
      .expectOne('https://localhost:8081/api/productos/catalogo/producto-premium/valoracion')
      .flush({
        media: null,
        numeroValoraciones: 0,
        puedeValorar: false,
        miPuntuacion: null,
        motivo: null,
      });

    // Favoritos ya se ha respondido arriba: no queda ninguna petición pendiente
    TestBed.inject(HttpTestingController).verify();
  });
});

describe('DetalleProducto para cliente', () => {
  const URL_DETALLE = `${URL_API}/productos/catalogo/producto-1`;
  const URL_FAVORITOS = `${URL_API}/listas/favoritos`;

  const FAVORITOS = {
    id: 'lista-favoritos',
    usuarioId: 'usuario-1',
    nombre: 'Favoritos',
    esFavoritos: true,
    productosId: [] as string[],
  };

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [DetalleProducto],
      providers: [
        provideRouter([
          {
            path: 'catalogo/detalle-producto/:id',
            component: DetalleProducto,
            data: { rol: 'CLIENTE' },
          },
        ]),
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    }).compileComponents();
  });

  afterEach(() => {
    TestBed.inject(HttpTestingController).verify();
    TestBed.inject(NotificacionService).ocultar();
  });

  it('permite añadir a favoritos y abrir el selector de listas', async () => {
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/catalogo/detalle-producto/producto-1', DetalleProducto);

    const http = TestBed.inject(HttpTestingController);
    http.expectOne(URL_DETALLE).flush({
      id: 'producto-1',
      nombre: 'Teclado mecánico',
      descripcion: 'Teclado compacto',
      precio: 79.9,
      imagen: null,
      categorias: ['Informática'],
      pocoStock: false,
    });
    harness.detectChanges();

    http.expectOne(URL_FAVORITOS).flush(FAVORITOS);
    // HU-19: el detalle del cliente carga también las valoraciones del producto
    http.expectOne(`${URL_API}/productos/catalogo/producto-1/valoracion`).flush({
      media: null,
      numeroValoraciones: 0,
      puedeValorar: false,
      miPuntuacion: null,
      motivo: null,
    });
    harness.detectChanges();

    const pagina = harness.routeNativeElement as HTMLElement;
    const corazon = pagina.querySelector('.favorite-detail-button') as HTMLButtonElement;
    expect(corazon.getAttribute('aria-pressed')).toBe('false');
    expect(corazon.textContent).toContain('Añadir a favoritos');

    corazon.click();
    const alta = http.expectOne(`${URL_API}/listas/lista-favoritos/productos/producto-1`);
    expect(alta.request.method).toBe('POST');
    alta.flush({ ...FAVORITOS, productosId: ['producto-1'] });
    harness.detectChanges();

    expect(corazon.getAttribute('aria-pressed')).toBe('true');
    expect(corazon.textContent).toContain('Quitar de favoritos');
    expect(TestBed.inject(NotificacionService).notificacion()?.mensaje).toContain(
      'se ha añadido a Favoritos',
    );

    (pagina.querySelector('.list-detail-button') as HTMLButtonElement).click();
    harness.detectChanges();

    http.expectOne(`${URL_API}/listas`).flush([FAVORITOS]);
    harness.detectChanges();

    const modal = pagina.querySelector('app-selector-lista');
    expect(modal).not.toBeNull();
    expect(modal?.textContent).toContain('Favoritos');
  });

  it('bloquea la compra si la ficha carga un producto agotado o desactivado', async () => {
    const http = TestBed.inject(HttpTestingController);
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/catalogo/detalle-producto/producto-1', DetalleProducto);

    http.expectOne(URL_DETALLE).flush({
      id: 'producto-1',
      nombre: 'Teclado mecánico',
      descripcion: null,
      precio: 79.9,
      imagen: null,
      categorias: [],
      pocoStock: false,
      stock: 0,
      disponible: false,
    });
    harness.detectChanges();
    http.expectOne(URL_FAVORITOS).flush(FAVORITOS);
    harness.detectChanges();
    http.expectOne(`${URL_API}/productos/catalogo/producto-1/valoracion`).flush({
      media: null,
      numeroValoraciones: 0,
      puedeValorar: false,
      miPuntuacion: null,
      motivo: null,
    });
    harness.detectChanges();

    const pagina = harness.routeNativeElement as HTMLElement;
    expect(pagina.querySelector('.availability')?.textContent).toContain('No disponible');
    expect(pagina.querySelector('.add-cart-button')).toBeNull();
    expect(pagina.querySelector('.list-detail-button')).toBeNull();
  });

  it('bloquea la ficha y avisa si el producto se agota al añadirlo a la cesta', async () => {
    const http = TestBed.inject(HttpTestingController);
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/catalogo/detalle-producto/producto-1', DetalleProducto);

    http.expectOne(URL_DETALLE).flush({
      id: 'producto-1',
      nombre: 'Teclado mecánico',
      descripcion: null,
      precio: 79.9,
      imagen: null,
      categorias: [],
      pocoStock: false,
    });
    harness.detectChanges();
    http.expectOne(URL_FAVORITOS).flush(FAVORITOS);
    harness.detectChanges();
    http.expectOne(`${URL_API}/productos/catalogo/producto-1/valoracion`).flush({
      media: null,
      numeroValoraciones: 0,
      puedeValorar: false,
      miPuntuacion: null,
      motivo: null,
    });
    harness.detectChanges();

    (harness.routeNativeElement as HTMLElement).querySelector<HTMLButtonElement>('.add-cart-button')!.click();
    http.expectOne(`${URL_API}/cesta/lineas`).flush(
      { mensaje: 'Sin stock' },
      { status: 409, statusText: 'Conflict' },
    );
    harness.detectChanges();

    const pagina = harness.routeNativeElement as HTMLElement;
    expect(pagina.querySelector('.availability')?.textContent).toContain('No disponible');
    expect(pagina.querySelector('.add-cart-button')).toBeNull();
    expect(pagina.querySelector('.cart-notice-error')?.textContent).toContain('puede haberse agotado');
  });
});
