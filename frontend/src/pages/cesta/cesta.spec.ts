import { registerLocaleData } from '@angular/common';
import localeEs from '@angular/common/locales/es';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { URL_API } from '../../services/comunes/api.config';
import { CestaRespuesta } from '../../services/tienda/cesta.service';
import { Cesta } from './cesta';

registerLocaleData(localeEs);

const URL_CESTA = `${URL_API}/cesta`;

describe('Cesta', () => {
  let fixture: ComponentFixture<Cesta>;
  let http: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Cesta],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    fixture = TestBed.createComponent(Cesta);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  function respuestaCesta(stockDisponible: number): CestaRespuesta {
    return {
      numeroArticulos: 1,
      tiendas: [
        {
          pedidoId: 'pedido-1',
          vendedorId: 'vendedor-1',
          nombreTienda: 'Tienda',
          lineas: [
            {
              productoId: 'producto-1',
              nombre: 'Teclado',
              imagen: null,
              precioUnitario: 10,
              descuentoAplicado: 0,
              cantidad: 1,
              stockDisponible,
              bloqueadoPorPremium: false,
              subtotal: 10,
            },
          ],
          total: 10,
          numeroArticulos: 1,
        },
      ],
    };
  }

  function cargarCesta(stockDisponible: number): void {
    fixture.detectChanges();
    http.expectOne(URL_CESTA).flush(respuestaCesta(stockDisponible));
    fixture.detectChanges();
  }

  it('bloquea la compra y ofrece quitar un artículo agotado', () => {
    cargarCesta(0);

    const pagina = fixture.nativeElement as HTMLElement;
    expect(pagina.querySelector('.linea-aviso')?.textContent).toContain('se ha agotado');
    expect((pagina.querySelector('.resumen > button') as HTMLButtonElement).disabled).toBe(true);
  });

  it('avisa y bloquea la compra cuando hay un producto exclusivo para Premium', () => {
    fixture.detectChanges();
    http.expectOne(URL_CESTA).flush({
      ...respuestaCesta(5),
      tiendas: respuestaCesta(5).tiendas.map((tienda) => ({
        ...tienda,
        lineas: tienda.lineas.map((linea) => ({ ...linea, bloqueadoPorPremium: true })),
      })),
    });
    fixture.detectChanges();

    const pagina = fixture.nativeElement as HTMLElement;
    expect(pagina.querySelector('.linea-aviso')?.textContent)
      .toContain('exclusivo para clientes Premium');
    expect((pagina.querySelector('.resumen > button') as HTMLButtonElement).disabled).toBe(true);
  });

  it('actualiza la cesta si el stock cambia durante una operación', () => {
    cargarCesta(5);

    const botonesCantidad = (fixture.nativeElement as HTMLElement)
      .querySelectorAll<HTMLButtonElement>('.selector-cantidad button');
    botonesCantidad[1].click();
    http.expectOne(`${URL_API}/cesta/lineas/producto-1`).flush(
      { mensaje: 'Sin stock' },
      { status: 409, statusText: 'Conflict' },
    );
    http.expectOne(URL_CESTA).flush(respuestaCesta(0));
    fixture.detectChanges();

    const pagina = fixture.nativeElement as HTMLElement;
    expect(pagina.querySelector('.cesta > .state-message')?.textContent)
      .toContain('se ha agotado');
    expect(pagina.querySelector('.linea-aviso')?.textContent).toContain('se ha agotado');
    expect((pagina.querySelector('.resumen > button') as HTMLButtonElement).disabled).toBe(true);
  });
});
