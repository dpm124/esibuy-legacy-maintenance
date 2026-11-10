import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { URL_API } from '../comunes/api.config';
import { SesionService } from './sesion.service';
import { autenticacionInterceptor } from './autenticacion.interceptor';

describe('autenticacionInterceptor', () => {
  let http: HttpClient;
  let backend: HttpTestingController;
  let sesionService: SesionService;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(withInterceptors([autenticacionInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpClient);
    backend = TestBed.inject(HttpTestingController);
    sesionService = TestBed.inject(SesionService);
    sesionService.guardarSesion({ email: 'a@esibuy.es', nombre: 'Ana', rol: 'ADMIN', token: 'token-ana' });
  });

  afterEach(() => backend.verify());

  it('envía el token de la sesión en las peticiones a la API', () => {
    http.get(`${URL_API}/categorias`).subscribe();

    expect(backend.expectOne(`${URL_API}/categorias`).request.headers.get('Authorization')).toBe('Bearer token-ana');
  });

  it('no envía el token a otras direcciones', () => {
    http.get('https://fonts.googleapis.com/css2').subscribe();

    expect(backend.expectOne('https://fonts.googleapis.com/css2').request.headers.has('Authorization')).toBe(false);
  });

  it('si la API dice que la sesión ya no vale (401), borra la sesión y lleva al login', () => {
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);

    http.get(`${URL_API}/categorias`).subscribe({ error: () => undefined });
    backend.expectOne(`${URL_API}/categorias`).flush(null, { status: 401, statusText: 'Unauthorized' });

    expect(sesionService.estaAutenticado()).toBe(false);
    expect(navegar).toHaveBeenCalledWith(['/iniciar-sesion']);
  });

  it('un 401 del propio login (contraseña incorrecta) no toca la sesión', () => {
    http.post(`${URL_API}/usuarios/iniciar-sesion`, {}).subscribe({ error: () => undefined });
    backend.expectOne(`${URL_API}/usuarios/iniciar-sesion`).flush(null, { status: 401, statusText: 'Unauthorized' });

    expect(sesionService.estaAutenticado()).toBe(true);
  });
});
