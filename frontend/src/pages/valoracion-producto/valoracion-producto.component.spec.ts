import { registerLocaleData } from '@angular/common';
import localeEs from '@angular/common/locales/es';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { urlValoracion } from '../../services/tienda/valoracion.service';
import { ValoracionProducto } from '../../types/valoracion';
import { ValoracionProductoComponent } from './valoracion-producto.component';

registerLocaleData(localeEs);

const URL = urlValoracion('producto-1');

function datos(cambios: Partial<ValoracionProducto> = {}): ValoracionProducto {
  return { media: 4.5, numeroValoraciones: 12, puedeValorar: false, miPuntuacion: null, motivo: null, ...cambios };
}

describe('ValoracionProductoComponent (HU-19)', () => {
  let fixture: ComponentFixture<ValoracionProductoComponent>;
  let http: HttpTestingController;
  let elemento: HTMLElement;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ValoracionProductoComponent],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    fixture = TestBed.createComponent(ValoracionProductoComponent);
    fixture.componentRef.setInput('idProducto', 'producto-1');
    http = TestBed.inject(HttpTestingController);
    elemento = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  function cargar(respuesta: ValoracionProducto): void {
    http.expectOne(URL).flush(respuesta);
    fixture.detectChanges();
  }

  function pulsar(selector: string): void {
    (elemento.querySelector(selector) as HTMLElement).click();
    fixture.detectChanges();
  }

  // Las estrellas editables son <input type="radio" class="estrella-input"> del componente hijo app-estrellas.
  function elegirEstrella(numero: number): void {
    const radios = elemento.querySelectorAll<HTMLInputElement>('input.estrella-input');
    radios[numero - 1].click();
    fixture.detectChanges();
  }

  it('muestra un aviso de carga mientras llega la respuesta', () => {
    expect(elemento.querySelector('.valoracion-mensaje')?.textContent).toContain('Cargando valoraciones');
    http.expectOne(URL).flush(datos());
  });

  it('muestra la media con coma decimal y el número de valoraciones', () => {
    cargar(datos());

    expect(elemento.querySelector('.valoracion-media')?.textContent).toContain('4,5');
    expect(elemento.querySelector('.valoracion-media')?.textContent).toContain('12 valoraciones');
  });

  it('avisa cuando todavía no hay valoraciones', () => {
    cargar(datos({ media: null, numeroValoraciones: 0 }));

    expect(elemento.querySelector('.valoracion-media')?.textContent).toContain('Todavía no hay valoraciones');
  });

  it('explica por qué no puede valorar quien no ha recibido el producto', () => {
    cargar(datos({ motivo: 'Solo puedes valorar productos de pedidos cuya recepción hayas confirmado' }));

    expect(elemento.querySelector('.valoracion-motivo')?.textContent).toContain('recepción hayas confirmado');
    expect(elemento.querySelector('input.estrella-input')).toBeNull();
  });

  it('quien ya valoró ve su puntuación y no el selector', () => {
    cargar(datos({ miPuntuacion: 5, motivo: 'Ya has valorado este producto' }));

    expect(elemento.querySelector('.valoracion-propia')?.textContent).toContain('5 estrellas');
    expect(elemento.querySelector('input.estrella-input')).toBeNull();
  });

  it('el botón de publicar está desactivado hasta elegir estrellas', () => {
    cargar(datos({ puedeValorar: true }));

    expect((elemento.querySelector('.boton-publicar') as HTMLButtonElement).disabled).toBe(true);
    elegirEstrella(4);
    expect((elemento.querySelector('.boton-publicar') as HTMLButtonElement).disabled).toBe(false);
  });

  it('pide confirmación, publica la valoración y muestra la propia al recargar', () => {
    cargar(datos({ puedeValorar: true }));
    elegirEstrella(4);

    pulsar('.boton-publicar');
    expect(elemento.querySelector('app-dialogo-confirmacion')?.textContent).toContain('4 estrellas');
    expect(elemento.querySelector('app-dialogo-confirmacion')?.textContent).toContain('no podrás modificarla');

    pulsar('.boton-confirmar');
    const peticion = http.expectOne((p) => p.method === 'POST' && p.url === URL);
    expect(peticion.request.body).toEqual({ puntuacion: 4 });
    peticion.flush({ productoId: 'producto-1', puntuacion: 4, fecha: '2026-11-04T10:00:00Z' });
    fixture.detectChanges();

    http.expectOne((p) => p.method === 'GET' && p.url === URL)
      .flush(datos({ media: 4.4, numeroValoraciones: 13, miPuntuacion: 4, motivo: 'Ya has valorado este producto' }));
    fixture.detectChanges();

    expect(elemento.querySelector('app-dialogo-confirmacion')).toBeNull();
    expect(elemento.querySelector('.aviso-exito')?.textContent).toContain('tu valoración se ha publicado');
    expect(elemento.querySelector('.valoracion-propia')?.textContent).toContain('4 estrellas');
  });

  it('al cancelar la confirmación no se envía nada', () => {
    cargar(datos({ puedeValorar: true }));
    elegirEstrella(2);
    pulsar('.boton-publicar');

    pulsar('app-dialogo-confirmacion .secondary-button');

    expect(elemento.querySelector('app-dialogo-confirmacion')).toBeNull();
    http.expectNone((p) => p.method === 'POST');
  });

  it('si el servidor dice que ya estaba valorado, muestra el motivo y recarga', () => {
    cargar(datos({ puedeValorar: true }));
    elegirEstrella(5);
    pulsar('.boton-publicar');
    pulsar('.boton-confirmar');

    http.expectOne((p) => p.method === 'POST').flush(
      { estado: 409, mensaje: 'Ya has valorado este producto' },
      { status: 409, statusText: 'Conflict' },
    );
    fixture.detectChanges();
    http.expectOne((p) => p.method === 'GET' && p.url === URL)
      .flush(datos({ miPuntuacion: 5, motivo: 'Ya has valorado este producto' }));
    fixture.detectChanges();

    expect(elemento.querySelector('.aviso-error')?.textContent).toContain('Ya has valorado este producto');
    expect(elemento.querySelector('.valoracion-propia')).not.toBeNull();
  });

  it('si no se pueden cargar las valoraciones ofrece reintentar', () => {
    http.expectOne(URL).flush(null, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();

    expect(elemento.querySelector('.valoracion-error')?.textContent).toContain('No se pudieron cargar');
    pulsar('.valoracion-error button');
    http.expectOne(URL).flush(datos());
  });
});
