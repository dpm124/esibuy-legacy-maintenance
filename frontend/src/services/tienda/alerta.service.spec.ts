import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AlertaProductoNuevo } from '../../types/alerta';
import { AlertaService, URL_ALERTAS } from './alerta.service';

const ALERTAS: AlertaProductoNuevo[] = [
  {
    id: 'a1',
    productoId: 'p1',
    nombreProducto: 'Auriculares Bluetooth',
    categoria: 'Informática',
    fecha: '2026-11-18T10:00:00Z',
    leida: false,
  },
  {
    id: 'a2',
    productoId: 'p2',
    nombreProducto: 'Teclado mecánico',
    categoria: 'Informática',
    fecha: '2026-11-17T09:30:00Z',
    leida: true,
  },
];

describe('AlertaService (HDU 292)', () => {
  let servicio: AlertaService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    servicio = TestBed.inject(AlertaService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('empieza sin alertas y sin ninguna pendiente', () => {
    expect(servicio.alertas()).toEqual([]);
    expect(servicio.noLeidas()).toBe(0);
  });

  it('obtenerAlertas pide GET /api/alertas, guarda la lista y cuenta las no leídas', () => {
    let recibidas: AlertaProductoNuevo[] | undefined;
    servicio.obtenerAlertas().subscribe((alertas) => (recibidas = alertas));

    const peticion = http.expectOne(URL_ALERTAS);
    expect(peticion.request.method).toBe('GET');
    peticion.flush(ALERTAS);

    expect(recibidas).toEqual(ALERTAS);
    expect(servicio.alertas()).toEqual(ALERTAS);
    expect(servicio.noLeidas()).toBe(1);
  });

  it('actualizarContador vuelve a leer las alertas', () => {
    servicio.actualizarContador();

    http.expectOne(URL_ALERTAS).flush(ALERTAS);

    expect(servicio.noLeidas()).toBe(1);
  });

  it('si actualizarContador falla no rompe nada y deja las alertas como estaban', () => {
    servicio.obtenerAlertas().subscribe();
    http.expectOne(URL_ALERTAS).flush(ALERTAS);

    servicio.actualizarContador();
    http.expectOne(URL_ALERTAS).flush('fallo', { status: 500, statusText: 'Internal Server Error' });

    expect(servicio.alertas()).toEqual(ALERTAS);
  });

  it('marcarLeida envía PUT a /api/alertas/{id}/leida y baja el contador al confirmarlo el servidor', () => {
    servicio.obtenerAlertas().subscribe();
    http.expectOne(URL_ALERTAS).flush(ALERTAS);

    servicio.marcarLeida('a1').subscribe();

    const peticion = http.expectOne(`${URL_ALERTAS}/a1/leida`);
    expect(peticion.request.method).toBe('PUT');
    // Mientras el servidor no responde, la alerta sigue pendiente
    expect(servicio.noLeidas()).toBe(1);
    peticion.flush(null, { status: 204, statusText: 'No Content' });

    expect(servicio.noLeidas()).toBe(0);
    expect(servicio.alertas().find((alerta) => alerta.id === 'a1')?.leida).toBe(true);
  });

  it('si el servidor rechaza marcar la alerta, sigue pendiente', () => {
    servicio.obtenerAlertas().subscribe();
    http.expectOne(URL_ALERTAS).flush(ALERTAS);
    let fallo = false;

    servicio.marcarLeida('a1').subscribe({ error: () => (fallo = true) });
    http.expectOne(`${URL_ALERTAS}/a1/leida`).flush('no existe', { status: 404, statusText: 'Not Found' });

    expect(fallo).toBe(true);
    expect(servicio.noLeidas()).toBe(1);
  });

  it('eliminarAlerta envía DELETE a /api/alertas/{id} y retira la alerta de la lista al confirmarlo el servidor', () => {
    servicio.obtenerAlertas().subscribe();
    http.expectOne(URL_ALERTAS).flush(ALERTAS);

    servicio.eliminarAlerta('a1').subscribe();

    const peticion = http.expectOne(`${URL_ALERTAS}/a1`);
    expect(peticion.request.method).toBe('DELETE');
    peticion.flush(null, { status: 204, statusText: 'No Content' });

    expect(servicio.alertas().length).toBe(1);
    expect(servicio.alertas().find((a) => a.id === 'a1')).toBeUndefined();
    expect(servicio.noLeidas()).toBe(0);
  });

  it('si el servidor rechaza eliminar la alerta, no se retira de la lista', () => {
    servicio.obtenerAlertas().subscribe();
    http.expectOne(URL_ALERTAS).flush(ALERTAS);
    let fallo = false;

    servicio.eliminarAlerta('a1').subscribe({ error: () => (fallo = true) });
    http.expectOne(`${URL_ALERTAS}/a1`).flush('error', { status: 404, statusText: 'Not Found' });

    expect(fallo).toBe(true);
    expect(servicio.alertas().length).toBe(2);
  });

  it('eliminarTodas envía DELETE a /api/alertas y vacía toda la lista al confirmarlo el servidor', () => {
    servicio.obtenerAlertas().subscribe();
    http.expectOne(URL_ALERTAS).flush(ALERTAS);

    servicio.eliminarTodas().subscribe();

    const peticion = http.expectOne(URL_ALERTAS);
    expect(peticion.request.method).toBe('DELETE');
    peticion.flush(null, { status: 204, statusText: 'No Content' });

    expect(servicio.alertas()).toEqual([]);
    expect(servicio.noLeidas()).toBe(0);
  });

  it('si el servidor rechaza eliminar todas, se mantienen las alertas', () => {
    servicio.obtenerAlertas().subscribe();
    http.expectOne(URL_ALERTAS).flush(ALERTAS);
    let fallo = false;

    servicio.eliminarTodas().subscribe({ error: () => (fallo = true) });
    http.expectOne(URL_ALERTAS).flush('error', { status: 500, statusText: 'Server Error' });

    expect(fallo).toBe(true);
    expect(servicio.alertas()).toEqual(ALERTAS);
  });

  it('limpiar vacía las alertas guardadas', () => {
    servicio.obtenerAlertas().subscribe();
    http.expectOne(URL_ALERTAS).flush(ALERTAS);

    servicio.limpiar();

    expect(servicio.alertas()).toEqual([]);
    expect(servicio.noLeidas()).toBe(0);
  });
});
