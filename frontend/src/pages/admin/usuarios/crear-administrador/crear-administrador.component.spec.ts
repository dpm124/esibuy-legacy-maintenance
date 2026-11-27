import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Usuario } from '../../../../types/usuario';
import { CrearAdministradorComponent } from './crear-administrador.component';

const URL_ADMINISTRADORES = 'https://localhost:8081/api/usuarios/administradores';

describe('CrearAdministradorComponent', () => {
  let fixture: ComponentFixture<CrearAdministradorComponent>;
  let http: HttpTestingController;
  let elemento: HTMLElement;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [CrearAdministradorComponent],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    fixture = TestBed.createComponent(CrearAdministradorComponent);
    http = TestBed.inject(HttpTestingController);
    elemento = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  function escribir(selector: string, valor: string): void {
    const control = elemento.querySelector(selector) as HTMLInputElement;
    control.value = valor;
    control.dispatchEvent(new Event('input'));
    fixture.detectChanges();
  }

  function rellenarFormularioValido(): void {
    escribir('#admin-nombre', 'Ana');
    escribir('#admin-apellidos', 'Pérez Ruiz');
    escribir('#admin-email', 'ana@esibuy.com');
    escribir('#admin-sede', ' Ciudad Real ');
    escribir('#admin-password', 'ClaveSegura1!');
  }

  function enviar(): void {
    (elemento.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    fixture.detectChanges();
  }

  it('no envía el formulario vacío y muestra los errores junto a cada campo', () => {
    enviar();

    http.expectNone(URL_ADMINISTRADORES);
    expect(elemento.querySelectorAll('.error-campo').length).toBeGreaterThanOrEqual(3);
  });

  it('muestra qué requisitos de la contraseña se cumplen mientras se escribe', () => {
    escribir('#admin-password', 'abc');

    expect(elemento.querySelectorAll('.requisitos li').length).toBe(5);
    expect(elemento.querySelectorAll('.requisitos li.cumple').length).toBe(1);
  });

  it('envía los datos limpios y avisa al panel cuando el administrador se crea', () => {
    const creado = vi.fn();
    fixture.componentInstance.creado.subscribe(creado);
    rellenarFormularioValido();

    enviar();

    const peticion = http.expectOne(URL_ADMINISTRADORES);
    expect(peticion.request.method).toBe('POST');
    expect(peticion.request.body).toEqual({
      nombre: 'Ana',
      apellidos: 'Pérez Ruiz',
      email: 'ana@esibuy.com',
      password: 'ClaveSegura1!',
      sede: 'Ciudad Real',
    });
    const usuario: Usuario = {
      id: 'a-1',
      nombre: 'Ana',
      apellidos: 'Pérez Ruiz',
      email: 'ana@esibuy.com',
      rol: 'ADMIN',
      estado: 'ACTIVO',
      fechaRegistro: '2026-10-26T10:00:00Z',
    };
    peticion.flush(usuario);
    expect(creado).toHaveBeenCalledWith(usuario);
  });

  it('muestra el mensaje del servidor si el correo ya está registrado', () => {
    rellenarFormularioValido();
    enviar();

    http
      .expectOne(URL_ADMINISTRADORES)
      .flush(
        { estado: 409, mensaje: 'El email ya está registrado' },
        { status: 409, statusText: 'Conflict' },
      );
    fixture.detectChanges();

    expect(elemento.querySelector('.aviso-error')?.textContent).toContain(
      'El email ya está registrado',
    );
  });
});
