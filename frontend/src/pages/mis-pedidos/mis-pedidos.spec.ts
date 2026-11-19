import { registerLocaleData } from '@angular/common';
import localeEs from '@angular/common/locales/es';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { URL_API, URL_BACKEND } from '../../services/comunes/api.config';
import { PedidoRespuesta } from '../../services/tienda/pedido.service';
import { urlValoracion } from '../../services/tienda/valoracion.service';
import { ValoracionProducto } from '../../types/valoracion';
import { MisPedidos } from './mis-pedidos';

registerLocaleData(localeEs);

const URL_PEDIDOS = `${URL_API}/pedidos`;

const PEDIDOS_MOCK: PedidoRespuesta[] = [
  {
    id: '673a00000000000000000001',
    estado: 'PAGADO',
    lineas: [
      {
        productoId: 'prod1',
        nombre: 'Auriculares inalámbricos',
        imagen: null,
        precioUnitario: 50.0,
        descuentoAplicado: 0,
        cantidad: 1,
        subtotal: 50.0,
      },
    ],
    total: 50.0,
    direccionEnvio: { descripcion: 'Calle Mayor, 1' },
    metodoPago: 'Visa 4242',
    fechaCreacion: '2026-11-17T10:00:00Z',
    fechaFinalizacion: null,
    fechaCancelacion: null,
  },
  {
    id: '673a00000000000000000002',
    estado: 'TRAMITADO',
    lineas: [
      {
        productoId: 'prod2',
        nombre: 'Teclado mecánico',
        imagen: null,
        precioUnitario: 80.0,
        descuentoAplicado: 0,
        cantidad: 1,
        subtotal: 80.0,
      },
    ],
    total: 80.0,
    direccionEnvio: { descripcion: 'Calle Mayor, 1' },
    metodoPago: 'PayPal',
    fechaCreacion: '2026-11-16T10:00:00Z',
    fechaFinalizacion: null,
    fechaCancelacion: null,
  },
  {
    id: '673a00000000000000000003',
    estado: 'FINALIZADO',
    lineas: [
      {
        productoId: 'prod3',
        nombre: 'Ratón óptico',
        imagen: '/imagenes/productos/raton.jpg',
        precioUnitario: 25.0,
        descuentoAplicado: 0,
        cantidad: 1,
        subtotal: 25.0,
        yaValorado: false,
      },
      {
        productoId: 'prod5',
        nombre: 'Alfombrilla',
        imagen: null,
        precioUnitario: 10.0,
        descuentoAplicado: 0,
        cantidad: 1,
        subtotal: 10.0,
        yaValorado: true,
      },
    ],
    total: 25.0,
    direccionEnvio: { descripcion: 'Calle Mayor, 1' },
    metodoPago: 'Bizum',
    fechaCreacion: '2026-11-10T10:00:00Z',
    fechaFinalizacion: '2026-11-12T10:00:00Z',
    fechaCancelacion: null,
  },
  {
    id: '673a00000000000000000004',
    estado: 'EN_PROCESO',
    lineas: [
      {
        productoId: 'prod4',
        nombre: 'Monitor 27',
        imagen: null,
        precioUnitario: 200.0,
        descuentoAplicado: 0,
        cantidad: 1,
        subtotal: 200.0,
      },
    ],
    total: 200.0,
    direccionEnvio: { descripcion: 'Calle Mayor, 1' },
    metodoPago: 'Visa 4242',
    fechaCreacion: '2026-11-17T11:00:00Z',
    fechaFinalizacion: null,
    fechaCancelacion: null,
  },
];

function datosValoracion(cambios: Partial<ValoracionProducto> = {}): ValoracionProducto {
  return { media: 4, numeroValoraciones: 2, puedeValorar: false, miPuntuacion: null, motivo: null, ...cambios };
}

describe('MisPedidos (HU-42 y HDU 79 / Task 345)', () => {
  let fixture: ComponentFixture<MisPedidos>;
  let component: MisPedidos;
  let http: HttpTestingController;
  let elemento: HTMLElement;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [MisPedidos],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    fixture = TestBed.createComponent(MisPedidos);
    component = fixture.componentInstance;
    http = TestBed.inject(HttpTestingController);
    elemento = fixture.nativeElement as HTMLElement;
  });

  afterEach(() => {
    http.verify();
  });

  it('excluye pedidos en estado EN_PROCESO (cestas) de la lista y no muestra botón de continuar al pago', () => {
    fixture.detectChanges();

    const peticion = http.expectOne(URL_PEDIDOS);
    expect(peticion.request.method).toBe('GET');
    peticion.flush(PEDIDOS_MOCK);

    fixture.detectChanges();

    // Solo deben figurar PAGADO y TRAMITADO en curso (no EN_PROCESO)
    expect(component.enCurso().length).toBe(2);
    expect(component.enCurso().some((p) => p.estado === 'EN_PROCESO')).toBe(false);

    // No debe existir ningún botón o enlace con "Continuar al pago"
    const enlaces = elemento.querySelectorAll('a, button');
    const textoBotones = Array.from(enlaces).map((e) => e.textContent?.trim());
    expect(textoBotones.some((t) => t?.includes('Continuar al pago'))).toBe(false);
  });

  it('muestra aviso amigable si no hay pedidos en curso', () => {
    fixture.detectChanges();

    const peticion = http.expectOne(URL_PEDIDOS);
    peticion.flush([]);

    fixture.detectChanges();

    expect(elemento.textContent).toContain('No tienes pedidos en curso');
    expect(elemento.textContent).toContain('Tus compras aparecerán aquí una vez completado el pago');
  });

  it('clasifica pedidos finalizados en la pestaña de historial', () => {
    fixture.detectChanges();

    const peticion = http.expectOne(URL_PEDIDOS);
    peticion.flush(PEDIDOS_MOCK);

    fixture.detectChanges();

    component.seleccionarPestana('historial');
    fixture.detectChanges();

    expect(component.historial().length).toBe(1);
    expect(component.historial()[0].estado).toBe('FINALIZADO');
  });

  it('abre la valoración del artículo pendiente y oculta el botón al publicarla', () => {
    fixture.detectChanges();
    http.expectOne(URL_PEDIDOS).flush(PEDIDOS_MOCK);
    fixture.detectChanges();
    component.seleccionarPestana('historial');
    fixture.detectChanges();

    const botonesValorar = elemento.querySelectorAll<HTMLButtonElement>('.boton-valorar');
    expect(botonesValorar.length).toBe(1);
    expect(botonesValorar[0].textContent).toContain('Valorar producto');
    const dialogo = elemento.querySelector<HTMLDialogElement>('.dialogo-valoracion')!;
    dialogo.showModal = () => {
      dialogo.open = true;
    };
    botonesValorar[0].click();
    fixture.detectChanges();

    const url = urlValoracion('prod3');
    http.expectOne(url).flush(datosValoracion({ puedeValorar: true }));
    fixture.detectChanges();
    expect(dialogo.open).toBe(true);
    expect(dialogo.textContent).toContain('Valorar Ratón óptico');
    const miniatura = dialogo.querySelector<HTMLImageElement>('.dialogo-valoracion-imagen');
    expect(miniatura?.getAttribute('src')).toBe(`${URL_BACKEND}/imagenes/productos/raton.jpg`);
    expect(miniatura?.getAttribute('alt')).toBe('Ratón óptico');
    expect(elemento.querySelector('app-valoracion-producto .valoracion-formulario')).not.toBeNull();

    elemento.querySelectorAll<HTMLInputElement>('input.estrella-input')[3].click();
    fixture.detectChanges();
    (elemento.querySelector('app-valoracion-producto .boton-publicar') as HTMLButtonElement).click();
    fixture.detectChanges();
    (elemento.querySelector('app-valoracion-producto .boton-confirmar') as HTMLButtonElement).click();
    fixture.detectChanges();

    http.expectOne((peticion) => peticion.method === 'POST' && peticion.url === url).flush({
      productoId: 'prod3',
      puntuacion: 4,
      fecha: '2026-11-18T10:00:00Z',
    });
    fixture.detectChanges();
    expect(
      Array.from(elemento.querySelectorAll('.boton-valorar'))
        .some((boton) => boton.textContent?.includes('Valorar producto'))
    ).toBe(false);
    expect(elemento.textContent).toContain('Tu valoración se ha publicado correctamente');

    http.expectOne((peticion) => peticion.method === 'GET' && peticion.url === url).flush(
      datosValoracion({ numeroValoraciones: 3, miPuntuacion: 4, motivo: 'Ya has valorado este producto' })
    );
    fixture.detectChanges();
  });

  it('solo permite cancelar pedidos en estado PAGADO', () => {
    const pagado = PEDIDOS_MOCK[0];
    const tramitado = PEDIDOS_MOCK[1];
    const enProceso = PEDIDOS_MOCK[3];

    expect(component.esCancelable(pagado)).toBe(true);
    expect(component.esCancelable(tramitado)).toBe(false);
    expect(component.esCancelable(enProceso)).toBe(false);
  });
});
