import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { DatosPerfilVendedor, PerfilVendedor } from '../../types/perfil-vendedor';
import { PerfilVendedorService, URL_PERFIL_VENDEDOR } from './perfil-vendedor.service';

const PERFIL: PerfilVendedor = {
  nombre: 'Carlos',
  apellidos: 'Martínez Ruiz',
  email: 'carlos@esibuy.com',
  nombreComercial: 'TechStore Carlos',
  categoriaId: 'cat-2',
  dni: '20000001C',
  telefono: '698765432',
  imagen: null,
  fechaRegistro: '2026-01-01T00:00:00Z',
};

const DATOS: DatosPerfilVendedor = {
  nombre: 'Carlos',
  apellidos: 'Martínez Ruiz',
  nombreComercial: 'TechStore Plus',
  categoriaId: 'cat-3',
  dni: '20000001C',
  telefono: '698765432',
};

describe('PerfilVendedorService (HDU 332)', () => {
  let servicio: PerfilVendedorService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    servicio = TestBed.inject(PerfilVendedorService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('pide el perfil con un GET a /api/vendedores/mi-cuenta', () => {
    let recibido: PerfilVendedor | undefined;
    servicio.obtenerPerfil().subscribe((perfil) => (recibido = perfil));

    const peticion = http.expectOne(URL_PERFIL_VENDEDOR);
    expect(peticion.request.method).toBe('GET');
    peticion.flush(PERFIL);

    expect(recibido).toEqual(PERFIL);
  });

  it('envía los datos con un PUT y devuelve el perfil actualizado', () => {
    let recibido: PerfilVendedor | undefined;
    servicio.modificarPerfil(DATOS).subscribe((perfil) => (recibido = perfil));

    const peticion = http.expectOne(URL_PERFIL_VENDEDOR);
    expect(peticion.request.method).toBe('PUT');
    expect(peticion.request.body).toEqual(DATOS);
    peticion.flush({ ...PERFIL, nombreComercial: 'TechStore Plus', categoriaId: 'cat-3' });

    expect(recibido?.nombreComercial).toBe('TechStore Plus');
  });

  it('propaga el 409 cuando el nombre comercial ya lo usa otro vendedor', () => {
    let estado: number | undefined;
    servicio.modificarPerfil(DATOS).subscribe({ error: (error) => (estado = error.status) });

    http
      .expectOne(URL_PERFIL_VENDEDOR)
      .flush({ mensaje: 'El nombre comercial ya está registrado' }, { status: 409, statusText: 'Conflict' });

    expect(estado).toBe(409);
  });
});
