import { registerLocaleData } from '@angular/common';
import localeEs from '@angular/common/locales/es';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Catalogo } from './catalogo';

describe('Catálogo de productos Premium para clientes estándar', () => {
  beforeEach(async () => {
    registerLocaleData(localeEs);
    await TestBed.configureTestingModule({
      imports: [Catalogo],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
  });

  it('muestra una invitación animada en lugar de añadir al carrito', () => {
    const fixture = TestBed.createComponent(Catalogo);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    // HU-16: el catálogo carga categorías y usa el endpoint de búsqueda; también carga los favoritos.
    http.expectOne('https://localhost:8081/api/categorias/publicas').flush([]);
    http
      .expectOne((req) => req.url === 'https://localhost:8081/api/productos/catalogo/buscar')
      .flush({
        content: [
          {
            id: 'producto-premium',
            nombre: 'Producto exclusivo',
            precio: 79.9,
            imagen: null,
            categorias: ['Informática'],
            pocoStock: false,
            requierePremium: true,
            mediaValoracion: null,
          },
        ],
        totalElements: 1,
        totalPages: 1,
        number: 0,
        size: 12,
        first: true,
        last: true,
      });
    http.expectOne('https://localhost:8081/api/listas/favoritos').flush({
      id: 'lista-favoritos',
      usuarioId: 'usuario-1',
      nombre: 'Favoritos',
      esFavoritos: true,
      productosId: [],
    });
    fixture.detectChanges();

    const pagina = fixture.nativeElement as HTMLElement;
    expect(pagina.querySelector('.premium-cta')?.textContent).toContain('Exclusivo');
    expect(pagina.querySelector('.cart-button')).toBeNull();
    expect(pagina.querySelector('.premium-cta')?.getAttribute('role')).toBe('note');
  });
});
