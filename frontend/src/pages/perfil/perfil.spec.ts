import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { URL_PERFIL } from '../../services/identidad/perfil.service';
import { SesionService } from '../../services/identidad/sesion.service';
import { AlertaService, URL_ALERTAS } from '../../services/tienda/alerta.service';
import { URL_CATEGORIAS } from '../../services/tienda/categoria.service';
import { PerfilCliente } from '../../types/perfil';
import { Perfil } from './perfil';

const PERFIL: PerfilCliente = {
  nombre: 'Laura',
  apellidos: 'García López',
  email: 'laura@esibuy.com',
  dni: '12345678Z',
  telefono: '612345678',
  fechaNacimiento: '1998-05-14',
  tipoCliente: 'NORMAL',
  imagen: '/imagenes/usuarios/default-avatar-user.jpg',
  fechaRegistro: '2026-01-01T00:00:00Z',
  categoriasFavoritas: ['Tecnología'],
};

const CATEGORIAS_MOCK = [
  { id: 'cat-1', nombre: 'Tecnología' },
  { id: 'cat-2', nombre: 'Hogar' },
  { id: 'cat-3', nombre: 'Deportes' },
];

describe('Perfil (HU-03 y HU-35)', () => {
  let fixture: ComponentFixture<Perfil>;
  let http: HttpTestingController;
  let elemento: HTMLElement;

  beforeEach(async () => {
    localStorage.clear();
    await TestBed.configureTestingModule({
      imports: [Perfil],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    TestBed.inject(SesionService).guardarSesion({
      email: PERFIL.email,
      nombre: 'Laura',
      rol: 'CLIENTE',
    });
    fixture = TestBed.createComponent(Perfil);
    http = TestBed.inject(HttpTestingController);
    elemento = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
    http.expectOne(URL_PERFIL).flush(PERFIL);
    http.expectOne(`${URL_CATEGORIAS}/publicas`).flush(CATEGORIAS_MOCK);
    http.expectOne(`${URL_PERFIL}/seguridad`).flush({
      segundoFactorHabilitado: false,
      tercerFactorHabilitado: false,
      totpConfigurado: false,
    });
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  const campo = (selector: string) => elemento.querySelector(selector) as HTMLInputElement;

  function pulsar(selector: string): void {
    campo(selector).click();
    fixture.detectChanges();
  }

  function escribir(selector: string, valor: string): void {
    const control = campo(selector);
    control.value = valor;
    control.dispatchEvent(new Event('input'));
    fixture.detectChanges();
  }

  function enviar(): void {
    (elemento.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    fixture.detectChanges();
  }

  it('muestra los datos del cliente en modo consulta, con los campos deshabilitados', () => {
    expect(campo('#perfil-nombre').value).toBe('Laura');
    expect(campo('#perfil-telefono').value).toBe('612345678');
    expect(campo('#perfil-nombre').disabled).toBe(true);
    expect(campo('#perfil-email').value).toBe('laura@esibuy.com');
    expect(elemento.querySelector('.perfil-tipo')?.textContent).toContain('Cliente Normal');
    expect(elemento.querySelector('.perfil-tipo-premium')).toBeNull();
  });

  it('ofrece los accesos a "Mis direcciones" y "Mis métodos de pago"', () => {
    expect(elemento.querySelector('.enlace-direcciones')?.getAttribute('href')).toBe(
      '/perfil/direcciones',
    );
    expect(elemento.querySelector('.enlace-metodos-pago')?.getAttribute('href')).toBe(
      '/perfil/metodos-pago',
    );
  });

  it('HDU 292: ofrece el acceso a "Mis alertas", sin número mientras no haya alertas sin leer', () => {
    const enlace = elemento.querySelector('.enlace-alertas');

    expect(enlace?.getAttribute('href')).toBe('/perfil/alertas');
    expect(enlace?.textContent).toContain('Mis alertas');
    expect(enlace?.classList).toContain('primary-button');
    expect(elemento.querySelector('.contador-alertas')).toBeNull();
  });

  it('HDU 292: el acceso a "Mis alertas" enseña cuántas alertas hay sin leer', () => {
    const alertas = TestBed.inject(AlertaService);
    alertas.obtenerAlertas().subscribe();
    http.expectOne(URL_ALERTAS).flush([
      { id: 'a1', productoId: 'p1', nombreProducto: 'Auriculares', categoria: 'Audio', fecha: '2026-11-18T12:00:00Z', leida: false },
      { id: 'a2', productoId: 'p2', nombreProducto: 'Teclado', categoria: 'Informática', fecha: '2026-11-17T12:00:00Z', leida: true },
    ]);
    fixture.detectChanges();

    expect(elemento.querySelector('.contador-alertas')?.textContent?.replace(/\s+/g, ' ').trim()).toBe('1 sin leer');
  });

  it('HDU 292: mientras se editan los datos, el acceso a "Mis alertas" también se desactiva', () => {
    pulsar('.boton-modificar');

    const alertas = elemento.querySelector('.enlace-alertas') as HTMLAnchorElement;
    expect(alertas.getAttribute('href')).toBeNull();
    expect(alertas.getAttribute('aria-disabled')).toBe('true');

    pulsar('.boton-cancelar');
    expect(alertas.getAttribute('href')).toBe('/perfil/alertas');
  });

  it('los accesos a direcciones y métodos de pago van en la misma fila que "Editar" y con su mismo estilo', () => {
    const fila = elemento.querySelector('.perfil-acciones') as HTMLElement;

    expect(fila.querySelector('.enlace-direcciones')?.classList).toContain('primary-button');
    expect(fila.querySelector('.enlace-metodos-pago')?.classList).toContain('primary-button');
    const editar = fila.querySelector('.boton-modificar');
    expect(editar?.textContent?.replace(/\s+/g, ' ').trim()).toBe('edit Editar');
  });

  it('mientras se editan los datos, los accesos a direcciones y métodos de pago se desactivan', () => {
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigateByUrl');
    const direcciones = () => elemento.querySelector('.enlace-direcciones') as HTMLAnchorElement;
    const metodosPago = () => elemento.querySelector('.enlace-metodos-pago') as HTMLAnchorElement;

    pulsar('.boton-modificar');

    // Sin href no son enlaces: no navegan ni se llega a ellos con el tabulador
    for (const enlace of [direcciones(), metodosPago()]) {
      expect(enlace.getAttribute('href')).toBeNull();
      expect(enlace.getAttribute('aria-disabled')).toBe('true');
      expect(enlace.getAttribute('title')).toBe('Guarda o cancela los cambios para salir del perfil');
    }
    pulsar('.enlace-direcciones');
    pulsar('.enlace-metodos-pago');
    expect(navegar).not.toHaveBeenCalled();

    // Al cancelar (o al guardar) vuelven a funcionar
    pulsar('.boton-cancelar');
    expect(direcciones().getAttribute('href')).toBe('/perfil/direcciones');
    expect(metodosPago().getAttribute('href')).toBe('/perfil/metodos-pago');
    expect(direcciones().hasAttribute('aria-disabled')).toBe(false);
    expect(direcciones().hasAttribute('title')).toBe(false);
  });

  it('"Editar" habilita el formulario y guarda los cambios sin tocar el email', () => {
    pulsar('.boton-modificar');
    expect(campo('#perfil-nombre').disabled).toBe(false);
    expect(campo('#perfil-email').disabled).toBe(true);

    escribir('#perfil-nombre', 'Laura María');
    enviar();

    const peticion = http.expectOne(URL_PERFIL);
    expect(peticion.request.method).toBe('PUT');
    expect(peticion.request.body).toEqual({
      nombre: 'Laura María',
      apellidos: 'García López',
      dni: '12345678Z',
      telefono: '612345678',
      fechaNacimiento: '1998-05-14',
    });
    peticion.flush({ ...PERFIL, nombre: 'Laura María' });
    fixture.detectChanges();

    expect(elemento.querySelector('.aviso-exito')?.textContent).toContain('guardado correctamente');
    expect(campo('#perfil-nombre').disabled).toBe(true);
    expect(TestBed.inject(SesionService).usuario()?.nombre).toBe('Laura María');
  });

  it('el aviso de datos guardados se puede cerrar con la ✕', () => {
    pulsar('.boton-modificar');
    escribir('#perfil-telefono', '699111222');
    enviar();
    http.expectOne(URL_PERFIL).flush({ ...PERFIL, telefono: '699111222' });
    fixture.detectChanges();

    pulsar('.aviso-exito .cerrar-aviso');

    expect(elemento.querySelector('.aviso-exito')).toBeNull();
  });

  it('el formulario de edición no permite manipular el tipo de cliente y no envía el campo', () => {
    pulsar('.boton-modificar');
    expect(campo('#perfil-tipo').disabled).toBe(true);
    expect(campo('#perfil-tipo').value).toBe('Normal');

    escribir('#perfil-nombre', 'Laura Modificada');
    enviar();

    const peticion = http.expectOne(URL_PERFIL);
    expect(peticion.request.body.tipoCliente).toBeUndefined();
    peticion.flush({ ...PERFIL, nombre: 'Laura Modificada' });
    fixture.detectChanges();

    expect(elemento.querySelector('.perfil-tipo')?.textContent).toContain('Cliente Normal');
  });

  it('HDU 329 / Tarea 331: permite tramitar el alta oficial a Premium y actualiza la vista con el nuevo estado', () => {
    pulsar('.boton-alta-premium');
    expect(elemento.querySelector('app-dialogo-confirmacion')?.textContent).toContain(
      'Alta en suscripción Premium',
    );

    pulsar('.boton-confirmar');
    const peticion = http.expectOne(`${URL_PERFIL}/suscripcion`);
    expect(peticion.request.method).toBe('POST');
    peticion.flush({ ...PERFIL, tipoCliente: 'PREMIUM' });
    fixture.detectChanges();

    expect(elemento.querySelector('.perfil-tipo')?.textContent).toContain('Cliente Premium');
    expect(elemento.querySelector('.perfil-tipo-premium')).not.toBeNull();
  });

  it('TASK 409: Premium puede cancelar tras confirmar y su perfil pasa a cliente normal', () => {
    pulsar('.boton-alta-premium');
    pulsar('.boton-confirmar');
    http.expectOne(`${URL_PERFIL}/suscripcion`).flush({ ...PERFIL, tipoCliente: 'PREMIUM' });
    fixture.detectChanges();

    expect(elemento.querySelector('.boton-cancelar-premium')).not.toBeNull();
    pulsar('.boton-cancelar-premium');
    const dialogo = elemento.querySelector('app-dialogo-confirmacion');
    expect(dialogo?.textContent).toContain('Nos gustaría que siguieras disfrutando de todas las ventajas de tu suscripción Premium');
    expect(dialogo?.textContent).toContain('Si cancelas, perderás estas ventajas y tu cuenta volverá a ser una cuenta estándar.');
    expect(dialogo?.textContent).toContain('No, conservar mis ventajas');
    expect(dialogo?.querySelectorAll('.mensaje-cancelacion-premium p')).toHaveLength(2);
    expect(dialogo?.querySelector('.mensaje-cancelacion-premium strong')?.textContent).toBe('descuentos exclusivos');
    http.expectNone(`${URL_PERFIL}/suscripcion`);

    pulsar('app-dialogo-confirmacion .secondary-button');
    http.expectNone(`${URL_PERFIL}/suscripcion`);
    pulsar('.boton-cancelar-premium');
    pulsar('.boton-confirmar');

    const peticion = http.expectOne(`${URL_PERFIL}/suscripcion`);
    expect(peticion.request.method).toBe('DELETE');
    peticion.flush({ ...PERFIL, tipoCliente: 'NORMAL' });
    fixture.detectChanges();

    expect(elemento.querySelector('.perfil-tipo')?.textContent).toContain('Cliente Normal');
    expect(elemento.querySelector('.boton-cancelar-premium')).toBeNull();
    expect(elemento.querySelector('.boton-alta-premium')).not.toBeNull();
  });

  it('TASK 409: el perfil normal no muestra la opción de cancelar Premium', () => {
    expect(elemento.querySelector('.boton-cancelar-premium')).toBeNull();
  });

  it('HDU 329 / Tarea 331: muestra aviso amigable si el servidor rechaza con 403 y mantiene visible el estado normal', () => {
    pulsar('.boton-modificar');
    escribir('#perfil-nombre', 'Intento Invalido');
    enviar();

    const peticion = http.expectOne(URL_PERFIL);
    peticion.flush(
      { estado: 403, mensaje: 'No está autorizado a modificar directamente el estado Premium. Debe completar el proceso de alta oficial.' },
      { status: 403, statusText: 'Forbidden' },
    );
    fixture.detectChanges();

    expect(elemento.querySelector('.aviso-error')?.textContent).toContain('No está autorizado');
    expect(elemento.querySelector('.perfil-tipo')?.textContent).toContain('Cliente Normal');
  });

  it('no envía el formulario si hay datos inválidos y los explica', () => {
    pulsar('.boton-modificar');
    escribir('#perfil-telefono', '123');
    enviar();

    http.expectNone(URL_PERFIL);
    expect(elemento.querySelector('.error-campo')?.textContent).toContain('9 dígitos');
  });

  it('cancelar la edición restaura los datos y vuelve al modo consulta', () => {
    pulsar('.boton-modificar');
    escribir('#perfil-nombre', 'Otro nombre');
    pulsar('.boton-cancelar');

    expect(campo('#perfil-nombre').value).toBe('Laura');
    expect(campo('#perfil-nombre').disabled).toBe(true);
  });

  it('muestra las categorías favoritas en el panel derecho (activas) y las disponibles en el panel izquierdo (HDU 48.3)', () => {
    const panelDisponibles = elemento.querySelector('.panel-disponibles') as HTMLElement;
    const panelFavoritas = elemento.querySelector('.panel-favoritas') as HTMLElement;

    // Panel izquierdo (disponibles para añadir)
    const chipsDisponibles = panelDisponibles.querySelectorAll('.chip-disponible');
    expect(chipsDisponibles.length).toBe(2);
    expect(chipsDisponibles[0].textContent).toContain('Hogar');
    expect(chipsDisponibles[1].textContent).toContain('Deportes');
    expect(panelDisponibles.querySelector('.insignia-conteo')?.textContent).toBe('2');

    // Panel derecho (favoritas activas)
    const chipsFavoritas = panelFavoritas.querySelectorAll('.chip-favorita');
    expect(chipsFavoritas.length).toBe(1);
    expect(chipsFavoritas[0].textContent).toContain('Tecnología');
    expect(chipsFavoritas[0].classList).toContain('chip-seleccionado');
    expect(panelFavoritas.querySelector('.insignia-conteo')?.textContent).toBe('1');

    // Contador de favoritas activas
    expect(elemento.querySelector('.contador-seleccion')?.textContent).toContain('1 favorita activa');
  });

  it('permite transferir una categoría disponible a favoritas al hacer clic (HDU 48.3)', () => {
    const panelDisponibles = elemento.querySelector('.panel-disponibles') as HTMLElement;
    const panelFavoritas = elemento.querySelector('.panel-favoritas') as HTMLElement;

    const primerChipDisponible = panelDisponibles.querySelector('.chip-disponible') as HTMLButtonElement;
    expect(primerChipDisponible.textContent).toContain('Hogar');

    // Transferir "Hogar" a favoritas
    primerChipDisponible.click();
    fixture.detectChanges();

    // Ahora Hogar está en favoritas y quedan solo 1 disponible
    const chipsDisponiblesDespues = panelDisponibles.querySelectorAll('.chip-disponible');
    expect(chipsDisponiblesDespues.length).toBe(1);
    expect(chipsDisponiblesDespues[0].textContent).toContain('Deportes');

    const chipsFavoritasDespues = panelFavoritas.querySelectorAll('.chip-favorita');
    expect(chipsFavoritasDespues.length).toBe(2);
    expect(chipsFavoritasDespues[0].textContent).toContain('Tecnología');
    expect(chipsFavoritasDespues[1].textContent).toContain('Hogar');

    expect(elemento.querySelector('.contador-seleccion')?.textContent).toContain('2 favoritas activas');
  });

  it('permite quitar una categoría favorita al hacer clic sobre ella y la devuelve a disponibles (HDU 48.3)', () => {
    const panelDisponibles = elemento.querySelector('.panel-disponibles') as HTMLElement;
    const panelFavoritas = elemento.querySelector('.panel-favoritas') as HTMLElement;

    const chipFavorita = panelFavoritas.querySelector('.chip-favorita') as HTMLButtonElement;
    expect(chipFavorita.textContent).toContain('Tecnología');

    // Quitar de favoritas
    chipFavorita.click();
    fixture.detectChanges();

    // Ya no está en favoritas
    const chipsFavoritasDespues = panelFavoritas.querySelectorAll('.chip-favorita');
    expect(chipsFavoritasDespues.length).toBe(0);

    // Ahora está en disponibles
    const chipsDisponiblesDespues = panelDisponibles.querySelectorAll('.chip-disponible');
    expect(chipsDisponiblesDespues.length).toBe(3);
    expect(panelDisponibles.textContent).toContain('Tecnología');

    // El contador de activas ya no se muestra al estar vacío
    expect(elemento.querySelector('.contador-seleccion')).toBeNull();
  });

  it('guarda las categorías favoritas y muestra aviso amigable de confirmación (HDU 48.3)', () => {
    const panelDisponibles = elemento.querySelector('.panel-disponibles') as HTMLElement;
    const chipHogar = panelDisponibles.querySelector('.chip-disponible') as HTMLButtonElement;
    chipHogar.click();
    fixture.detectChanges();

    const botonGuardar = elemento.querySelector('.boton-guardar-categorias') as HTMLButtonElement;
    botonGuardar.click();
    fixture.detectChanges();

    const peticion = http.expectOne(`${URL_PERFIL}/categorias-favoritas`);
    expect(peticion.request.method).toBe('PUT');
    expect(peticion.request.body).toEqual({
      categoriasFavoritas: ['Tecnología', 'Hogar'],
    });

    peticion.flush(['Tecnología', 'Hogar']);
    fixture.detectChanges();

    expect(elemento.querySelector('.perfil-categorias .aviso-exito')?.textContent).toContain(
      'Tus categorías favoritas se han guardado correctamente.',
    );
  });

  it('muestra aviso amigable de error si la petición de guardado falla por red (HDU 48.3)', () => {
    const botonGuardar = elemento.querySelector('.boton-guardar-categorias') as HTMLButtonElement;
    botonGuardar.click();
    fixture.detectChanges();

    const peticion = http.expectOne(`${URL_PERFIL}/categorias-favoritas`);
    peticion.flush(null, { status: 0, statusText: 'Unknown Error' });
    fixture.detectChanges();

    expect(elemento.querySelector('.perfil-categorias .aviso-error')?.textContent).toContain(
      'No se pudo conectar con ESIBuy',
    );
  });

  it('HDU 367 / Tarea 373: presenta los controles de seguridad de la cuenta con 2FA y 3FA', () => {
    expect(elemento.querySelector('.perfil-seguridad')).toBeTruthy();
    expect(elemento.querySelector('#switch-2fa')).toBeTruthy();
    expect(elemento.querySelector('#switch-3fa')).toBeTruthy();

    const switch3fa = elemento.querySelector('#switch-3fa') as HTMLInputElement;
    expect(switch3fa.disabled).toBe(true);
    expect(elemento.querySelector('.factor-advertencia')?.textContent).toContain(
      'Debes activar el segundo factor (2FA)',
    );
  });

  it('HDU 367 / Tarea 373: conmutar 2FA realiza petición PATCH y actualiza la vista', () => {
    const switch2fa = elemento.querySelector('#switch-2fa') as HTMLInputElement;
    switch2fa.click();
    fixture.detectChanges();

    const peticion = http.expectOne(`${URL_PERFIL}/seguridad/2fa`);
    expect(peticion.request.method).toBe('PATCH');
    expect(peticion.request.body).toEqual({ activo: true });

    peticion.flush({
      segundoFactorHabilitado: true,
      tercerFactorHabilitado: false,
      totpConfigurado: true,
    });
    fixture.detectChanges();

    expect(switch2fa.checked).toBe(true);
    expect(elemento.querySelector('.perfil-seguridad .aviso-exito')?.textContent).toContain(
      'Segundo factor (2FA) activado correctamente.',
    );

    const switch3fa = elemento.querySelector('#switch-3fa') as HTMLInputElement;
    expect(switch3fa.disabled).toBe(false);
  });

  it('HDU 367 / Tarea 373: conmutar 3FA cuando 2FA está activo realiza petición PATCH', () => {
    const componente = fixture.componentInstance;
    (componente as any).configuracionSeguridad.set({
      segundoFactorHabilitado: true,
      tercerFactorHabilitado: false,
      totpConfigurado: true,
    });
    fixture.detectChanges();

    const switch3fa = elemento.querySelector('#switch-3fa') as HTMLInputElement;
    expect(switch3fa.disabled).toBe(false);

    switch3fa.click();
    fixture.detectChanges();

    const peticion = http.expectOne(`${URL_PERFIL}/seguridad/3fa`);
    expect(peticion.request.method).toBe('PATCH');
    expect(peticion.request.body).toEqual({ activo: true });

    peticion.flush({
      segundoFactorHabilitado: true,
      tercerFactorHabilitado: true,
      totpConfigurado: true,
    });
    fixture.detectChanges();

    expect(switch3fa.checked).toBe(true);
    expect(elemento.querySelector('.perfil-seguridad .aviso-exito')?.textContent).toContain(
      'Tercer factor (3FA) por correo electrónico activado correctamente.',
    );
  });

  it('HDU 367 / HM-02: al desactivar 2FA abre diálogo pidiendo contraseña actual para confirmar', () => {
    const componente = fixture.componentInstance;
    (componente as any).configuracionSeguridad.set({
      segundoFactorHabilitado: true,
      tercerFactorHabilitado: false,
      totpConfigurado: true,
    });
    fixture.detectChanges();

    const switch2fa = elemento.querySelector('#switch-2fa') as HTMLInputElement;
    expect(switch2fa.checked).toBe(true);

    // Usuario desmarca el switch
    switch2fa.click();
    fixture.detectChanges();

    // El switch permanece visualmente activo mientras no se confirme
    expect(switch2fa.checked).toBe(true);
    // Aparece el modal de confirmación con el campo de contraseña
    const inputPass = elemento.querySelector('#input-contrasena-factor') as HTMLInputElement;
    expect(inputPass).toBeTruthy();

    // Escribir la contraseña
    inputPass.value = 'MiClave123!';
    inputPass.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    // Confirmar en el modal
    const botonConfirmar = elemento.querySelector('.campo-confirmacion-seguridad')
      ?.closest('app-dialogo-confirmacion')
      ?.querySelector('.boton-confirmar') as HTMLButtonElement;
    botonConfirmar.click();
    fixture.detectChanges();

    const peticion = http.expectOne(`${URL_PERFIL}/seguridad/2fa`);
    expect(peticion.request.method).toBe('PATCH');
    expect(peticion.request.body).toEqual({ activo: false, contrasenaActual: 'MiClave123!' });

    peticion.flush({
      segundoFactorHabilitado: false,
      tercerFactorHabilitado: false,
      totpConfigurado: true,
    });
    fixture.detectChanges();

    expect(switch2fa.checked).toBe(false);
    expect(elemento.querySelector('.perfil-seguridad .aviso-exito')?.textContent).toContain(
      'Segundo factor (2FA) desactivado.',
    );
  });
});
