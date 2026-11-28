import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { DialogoConfirmacionComponent } from '../../components/dialogo-confirmacion/dialogo-confirmacion.component';
import { URL_API } from '../../services/comunes/api.config';
import { NotificacionService } from '../../services/comunes/notificacion.service';
import { PerfilService } from '../../services/identidad/perfil.service';
import { SesionService } from '../../services/identidad/sesion.service';
import { AlertaService } from '../../services/tienda/alerta.service';
import { CategoriaService } from '../../services/tienda/categoria.service';
import { CategoriaOpcion } from '../../types/categoria';
import { ConfiguracionSeguridad, DatosPerfil, PerfilCliente } from '../../types/perfil';
import { TipoCliente } from '../../types/usuario';
import { PATRON_APELLIDOS, PATRON_NOMBRE, mayorDeEdad } from '../../utils/usuario.validators';
import { EnlaceVolverComponent } from '../../components/enlace-volver/enlace-volver.component';

type CampoPerfil = 'nombre' | 'apellidos' | 'dni' | 'telefono' | 'fechaNacimiento';

/** Paso en el que está la baja de la cuenta (HU-36): sin empezar, primer aviso o segundo aviso. */
type FaseBaja = 'ninguna' | 'primer-aviso' | 'segundo-aviso';

/**
 * HU-03 y HU-35: perfil del cliente. El mismo formulario sirve para consultar (campos deshabilitados)
 * y para modificar (campos habilitados). El email y la contraseña nunca se editan aquí.
 */
@Component({
  selector: 'app-perfil',
  imports: [DatePipe, ReactiveFormsModule, RouterLink, DialogoConfirmacionComponent, EnlaceVolverComponent],
  templateUrl: './perfil.html',
  styleUrl: './perfil.scss',
})
export class Perfil implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly perfilService = inject(PerfilService);
  private readonly sesionService = inject(SesionService);
  private readonly notificacionService = inject(NotificacionService);
  private readonly categoriaService = inject(CategoriaService);
  private readonly alertaService = inject(AlertaService);
  private readonly router = inject(Router);

  /** HDU 292: alertas de producto nuevo sin leer; es el número del acceso "Mis alertas". */
  protected readonly alertasNoLeidas = this.alertaService.noLeidas;

  protected readonly perfil = signal<PerfilCliente | null>(null);
  protected readonly cargando = signal(true);
  protected readonly mensajeError = signal<string | null>(null);
  protected readonly editando = signal(false);
  protected readonly guardando = signal(false);
  protected readonly errorGuardado = signal('');
  protected readonly mensajeExito = signal('');
  /** HDU 329 / Tarea 331: Estado de suscripción oficial a Premium. */
  protected readonly confirmandoAltaPremium = signal(false);
  protected readonly procesandoAltaPremium = signal(false);
  /** TASK 409: Estado de la cancelación de la suscripción Premium. */
  protected readonly confirmandoBajaPremium = signal(false);
  protected readonly procesandoBajaPremium = signal(false);

  /** HDU 48.1: Estado del selector múltiple de categorías favoritas. */
  protected readonly categoriasDisponibles = signal<CategoriaOpcion[]>([]);
  protected readonly categoriasFavoritasSeleccionadas = signal<Set<string>>(new Set());
  protected readonly guardandoCategorias = signal(false);
  protected readonly mensajeExitoCategorias = signal('');
  protected readonly errorCategorias = signal('');

  /** HDU 48.3 / Tarea 309: Categorías disponibles que aún no han sido añadidas como favoritas. */
  protected readonly categoriasDisponiblesParaAgregar = computed(() => {
    const favs = this.categoriasFavoritasSeleccionadas();
    return this.categoriasDisponibles().filter((cat) => !favs.has(cat.nombre));
  });

  /** HDU 48.3 / Tarea 309: Categorías que el cliente tiene marcadas como favoritas activas. */
  protected readonly categoriasFavoritasActivas = computed(() => {
    const favs = this.categoriasFavoritasSeleccionadas();
    return this.categoriasDisponibles().filter((cat) => favs.has(cat.nombre));
  });

  /** HU-36: estado de la baja de la cuenta. */
  protected readonly faseBaja = signal<FaseBaja>('ninguna');
  protected readonly bajaEntendida = signal(false);
  protected readonly eliminandoCuenta = signal(false);
  protected readonly errorBaja = signal('');

  /** HDU 367 / Tarea 373: Configuración de factores de seguridad 2FA y 3FA. */
  protected readonly configuracionSeguridad = signal<ConfiguracionSeguridad | null>(null);
  protected readonly guardandoSeguridad = signal(false);
  protected readonly mensajeExitoSeguridad = signal('');
  protected readonly errorSeguridad = signal('');
  protected readonly factorADesactivar = signal<'2fa' | '3fa' | null>(null);
  protected readonly contrasenaConfirmacion = signal('');
  protected readonly errorDialogoSeguridad = signal('');

  protected readonly formulario = this.fb.nonNullable.group({
    nombre: [
      '',
      [
        Validators.required,
        Validators.minLength(2),
        Validators.maxLength(100),
        Validators.pattern(PATRON_NOMBRE),
      ],
    ],
    apellidos: [
      '',
      [
        Validators.required,
        Validators.minLength(2),
        Validators.maxLength(150),
        Validators.pattern(PATRON_APELLIDOS),
      ],
    ],
    dni: ['', [Validators.required, Validators.pattern(/^\d{8}[A-Za-z]$/)]],
    telefono: ['', [Validators.required, Validators.pattern(/^\d{9}$/)]],
    fechaNacimiento: ['', [Validators.required, mayorDeEdad]],
  });

  /**
   * Qué: Arranca la página cargando el perfil y las categorías del catálogo.
   * Para qué: Que el cliente vea sus datos y pueda interactuar con el selector de favoritas nada más entrar.
   * Cómo: Llama a cargarPerfil() y cargarCategoriasDisponibles().
   */
  ngOnInit(): void {
    this.cargarPerfil();
    this.cargarCategoriasDisponibles();
    this.cargarConfiguracionSeguridad();
  }

  /**
   * Qué: Carga las categorías públicas del catálogo (HDU 48.1).
   * Para qué: Permitir al cliente elegir sus favoritas en el selector.
   */
  protected cargarCategoriasDisponibles(): void {
    this.categoriaService.listarCategoriasPublicas().subscribe({
      next: (categorias) => this.categoriasDisponibles.set(categorias),
      error: () => this.categoriasDisponibles.set([]),
    });
  }

  /**
   * Qué: Pide el perfil al backend y gestiona carga, éxito y error.
   * Para qué: Mostrar los datos (HU-03) y permitir reintentar si falla.
   * Cómo: Activa el indicador de carga, llama a PerfilService.obtenerPerfil y aplica el resultado o
   *     el mensaje de error.
   */
  protected cargarPerfil(): void {
    this.cargando.set(true);
    this.mensajeError.set(null);
    this.perfilService.obtenerPerfil().subscribe({
      next: (perfil) => {
        this.aplicarPerfil(perfil);
        this.cargando.set(false);
      },
      error: (error: HttpErrorResponse) => {
        this.mensajeError.set(
          obtenerMensajeError(error, 'No se pudo cargar tu perfil. Inténtalo de nuevo.'),
        );
        this.cargando.set(false);
      },
    });
  }

  /**
   * Qué: Pasa la pantalla de consulta a modo edición.
   * Para qué: Reutilizar el mismo formulario para consultar y modificar (HU-35).
   * Cómo: Limpia avisos anteriores, habilita el formulario y activa la señal editando.
   */
  protected iniciarEdicion(): void {
    this.mensajeExito.set('');
    this.errorGuardado.set('');
    this.formulario.enable();
    this.editando.set(true);
  }

  /**
   * Qué: Descarta los cambios y vuelve al modo consulta.
   * Para qué: Dejar que el cliente se arrepienta sin guardar nada.
   * Cómo: Vuelca de nuevo el último perfil recibido en el formulario (que lo deshabilita) y
   *     desactiva editando.
   */
  protected cancelarEdicion(): void {
    const perfil = this.perfil();
    if (perfil) {
      this.aplicarPerfil(perfil);
    }
    this.errorGuardado.set('');
    this.editando.set(false);
  }

  /**
   * Qué: Oculta el aviso verde de "Tus datos se han guardado correctamente.".
   * Para qué: Que el cliente pueda cerrarlo con la ✕ cuando ya lo ha leído.
   * Cómo: Vacía la señal mensajeExito, y el @if de la plantilla deja de pintar el aviso.
   */
  protected ocultarMensajeExito(): void {
    this.mensajeExito.set('');
  }

  /**
   * Qué: Indica si un campo debe mostrar su mensaje de error.
   * Para qué: Mostrar validaciones mientras se rellena, solo en campos ya tocados.
   * Cómo: Devuelve true si el control es inválido y está touched.
   */
  protected campoInvalido(nombre: CampoPerfil): boolean {
    const control = this.formulario.controls[nombre];
    return control.invalid && control.touched;
  }

  /**
   * Qué: Gestiona el botón "Guardar cambios".
   * Para qué: Validar y enviar los datos del perfil (HU-35).
   * Cómo: Si el formulario es inválido marca errores; si es válido, envía directamente sin tocar el estado Premium.
   */
  protected guardar(): void {
    if (this.formulario.invalid) {
      this.formulario.markAllAsTouched();
      return;
    }

    const datos = this.construirDatos();
    this.enviar(datos);
  }

  /**
   * Qué: Abre el modal de confirmación de alta oficial en Premium (HDU 329 / Tarea 331).
   */
  protected abrirConfirmacionAltaPremium(): void {
    this.confirmandoAltaPremium.set(true);
  }

  /**
   * Qué: Cancela el proceso de alta en Premium sin enviar petición.
   */
  protected cancelarAltaPremium(): void {
    this.confirmandoAltaPremium.set(false);
  }

  /**
   * Qué: Confirma y envía el alta oficial en Premium al backend (HDU 329 / Tarea 331).
   * Para qué: Pasar a Premium solo a través del flujo oficial de la tienda sin fricción.
   * Cómo: Llama a perfilService.solicitarAltaPremium() y actualiza la vista.
   */
  protected confirmarAltaPremium(): void {
    this.procesandoAltaPremium.set(true);
    this.errorGuardado.set('');
    this.perfilService.solicitarAltaPremium().subscribe({
      next: (perfilActualizado) => {
        this.procesandoAltaPremium.set(false);
        this.confirmandoAltaPremium.set(false);
        this.aplicarPerfil(perfilActualizado);
        const mensaje = '¡Te has suscrito con éxito a la cuenta Premium!';
        this.mensajeExito.set(mensaje);
        this.notificacionService.mostrar(mensaje, 'exito');
      },
      error: (error: HttpErrorResponse) => {
        this.procesandoAltaPremium.set(false);
        this.confirmandoAltaPremium.set(false);
        const mensaje = obtenerMensajeError(error, 'No se ha podido tramitar el alta en Premium.');
        this.errorGuardado.set(mensaje);
        this.notificacionService.mostrar(mensaje, 'error');
      },
    });
  }

  /** Abre la confirmación y explica qué ventajas se perderán al cancelar Premium. */
  protected abrirConfirmacionBajaPremium(): void {
    this.confirmandoBajaPremium.set(true);
  }

  /** Cierra el diálogo sin cambiar la suscripción. */
  protected cancelarBajaPremium(): void {
    this.confirmandoBajaPremium.set(false);
  }

  /** Cancela Premium solo después de la confirmación y actualiza el perfil con la respuesta del servidor. */
  protected confirmarBajaPremium(): void {
    this.procesandoBajaPremium.set(true);
    this.errorGuardado.set('');
    this.perfilService.cancelarPremium().subscribe({
      next: (perfilActualizado) => {
        this.procesandoBajaPremium.set(false);
        this.confirmandoBajaPremium.set(false);
        this.aplicarPerfil(perfilActualizado);
        const mensaje =
          'Tu suscripción Premium se ha cancelado. Tus próximas compras ya no incluirán los descuentos Premium; tus pedidos anteriores no han cambiado.';
        this.mensajeExito.set(mensaje);
        this.notificacionService.mostrar(mensaje, 'exito');
      },
      error: (error: HttpErrorResponse) => {
        this.procesandoBajaPremium.set(false);
        this.confirmandoBajaPremium.set(false);
        const mensaje = obtenerMensajeError(error, 'No se ha podido cancelar la suscripción Premium.');
        this.errorGuardado.set(mensaje);
        this.notificacionService.mostrar(mensaje, 'error');
      },
    });
  }

  /**
   * Qué: Calcula la URL completa de la foto de perfil.
   * Para qué: Que el navegador la pida al backend y no al servidor de Angular.
   * Cómo: Deja igual las URL absolutas y para las rutas relativas antepone el origen de la API (sin
   *     "/api").
   */
  protected urlImagen(imagen: string): string {
    if (/^https?:\/\//i.test(imagen)) {
      return imagen;
    }
    return `${URL_API.replace(/\/api\/?$/, '')}${imagen}`;
  }

  /**
   * Qué: Empieza la baja de la cuenta mostrando el primer aviso.
   * Para qué: Que el cliente conozca las consecuencias antes de confirmar nada (HU-36).
   * Cómo: Limpia el error anterior, desmarca la casilla de confirmación y abre el primer aviso.
   */
  protected solicitarBaja(): void {
    this.errorBaja.set('');
    this.bajaEntendida.set(false);
    this.faseBaja.set('primer-aviso');
  }

  /**
   * Qué: Pasa del primer aviso al segundo.
   * Para qué: Mostrar el segundo aviso sobre los pedidos y el acceso a la cuenta (HU-36).
   * Cómo: Cambia la fase a 'segundo-aviso'.
   */
  protected continuarBaja(): void {
    this.faseBaja.set('segundo-aviso');
  }

  /**
   * Qué: Cierra los avisos sin dar de baja la cuenta.
   * Para qué: Permitir arrepentirse en cualquiera de los dos avisos.
   * Cómo: Vuelve a la fase 'ninguna'. Mientras se está eliminando la cuenta no hace nada, para que
   *     cerrar el diálogo no oculte el resultado.
   */
  protected cancelarBaja(): void {
    if (this.eliminandoCuenta()) {
      return;
    }
    this.faseBaja.set('ninguna');
  }

  /**
   * Qué: Guarda si el cliente ha marcado la casilla "Entiendo que la baja es definitiva".
   * Para qué: Exigir una confirmación explícita antes de eliminar la cuenta (HU-36).
   * Cómo: Lee el estado del checkbox y lo guarda en bajaEntendida, que habilita el botón final.
   */
  protected marcarBajaEntendida(evento: Event): void {
    this.bajaEntendida.set((evento.target as HTMLInputElement).checked);
  }

  /**
   * Qué: Confirma la baja definitiva de la cuenta.
   * Para qué: Eliminar la cuenta del cliente y sus datos (HU-36).
   * Cómo: Llama a PerfilService.darDeBaja. Si va bien, borra la sesión del navegador (el backend ya la
   *     ha revocado), vuelve a la Home y avisa. Si falla, cierra el aviso y explica el motivo; la cuenta
   *     sigue intacta porque el backend deshace la operación.
   */
  protected confirmarBaja(): void {
    if (this.eliminandoCuenta() || !this.bajaEntendida() || this.faseBaja() !== 'segundo-aviso') {
      return;
    }
    this.eliminandoCuenta.set(true);
    this.errorBaja.set('');
    this.perfilService.darDeBaja().subscribe({
      next: () => {
        this.eliminandoCuenta.set(false);
        this.faseBaja.set('ninguna');
        this.sesionService.olvidarSesion();
        void this.router.navigateByUrl('/');
        this.notificacionService.mostrar('Tu cuenta se ha eliminado correctamente.');
      },
      error: (error: HttpErrorResponse) => {
        this.eliminandoCuenta.set(false);
        this.faseBaja.set('ninguna');
        if (error.status === 401) {
          this.sesionService.olvidarSesion();
          void this.router.navigateByUrl('/iniciar-sesion');
          return;
        }
        this.errorBaja.set(obtenerMensajeErrorBaja(error));
      },
    });
  }

  /**
   * Qué: Envía los datos del perfil al backend.
   * Para qué: Guardar los cambios del cliente (HU-35).
   * Cómo: Llama a modificarPerfil; al responder actualiza la pantalla, el nombre de la cabecera y el
   *     aviso de éxito, y si falla muestra el mensaje del servidor.
   */
  private enviar(datos: DatosPerfil): void {
    this.guardando.set(true);
    this.errorGuardado.set('');
    this.perfilService.modificarPerfil(datos).subscribe({
      next: (perfil) => {
        this.guardando.set(false);
        this.aplicarPerfil(perfil);
        this.actualizarNombreEnSesion(perfil.nombre);
        this.editando.set(false);
        this.mensajeExito.set('Tus datos se han guardado correctamente.');
      },
      error: (error: HttpErrorResponse) => {
        this.guardando.set(false);
        this.errorGuardado.set(obtenerMensajeError(error, 'No se han podido guardar los cambios.'));
      },
    });
  }

  /**
   * Qué: Vuelca un perfil recibido en la pantalla.
   * Para qué: Mantener el formulario sincronizado con lo que hay guardado, tanto al cargar como al
   *     guardar o cancelar.
   * Cómo: Guarda el perfil en la señal, hace setValue en el formulario, lo marca como pristine y lo
   *     deshabilita (modo consulta).
   */
  private aplicarPerfil(perfil: PerfilCliente): void {
    this.perfil.set(perfil);
    this.categoriasFavoritasSeleccionadas.set(new Set(perfil.categoriasFavoritas ?? []));
    this.formulario.setValue({
      nombre: perfil.nombre,
      apellidos: perfil.apellidos,
      dni: perfil.dni ?? '',
      telefono: perfil.telefono ?? '',
      fechaNacimiento: perfil.fechaNacimiento ?? '',
    });
    this.formulario.markAsPristine();
    this.formulario.disable();
  }

  /**
   * Qué: Construye el DatosPerfil que se envía al backend.
   * Para qué: Enviar los valores limpios y solo los campos modificables (nunca email ni contraseña).
   * Cómo: Lee getRawValue (funciona aunque el formulario esté deshabilitado) y recorta espacios.
   */
  private construirDatos(): DatosPerfil {
    const valores = this.formulario.getRawValue();
    return {
      nombre: valores.nombre.trim(),
      apellidos: valores.apellidos.trim(),
      dni: valores.dni.trim(),
      telefono: valores.telefono.trim(),
      fechaNacimiento: valores.fechaNacimiento,
    };
  }

  /**
   * Qué: Transfiere una categoría disponible al listado de favoritas activas (HDU 48.3 / Tarea 309).
   * Para qué: Permitir agregar una categoría con un clic sin fricción.
   */
  protected agregarAFavoritas(nombre: string): void {
    this.mensajeExitoCategorias.set('');
    this.errorCategorias.set('');
    const seleccionadas = new Set(this.categoriasFavoritasSeleccionadas());
    seleccionadas.add(nombre);
    this.categoriasFavoritasSeleccionadas.set(seleccionadas);
  }

  /**
   * Qué: Quita una categoría de las favoritas activas y la devuelve a disponibles (HDU 48.3).
   * Para qué: Permitir desmarcar o quitar favoritas interactivamente con animación fluida.
   */
  protected quitarDeFavoritas(nombre: string): void {
    this.mensajeExitoCategorias.set('');
    this.errorCategorias.set('');
    const seleccionadas = new Set(this.categoriasFavoritasSeleccionadas());
    seleccionadas.delete(nombre);
    this.categoriasFavoritasSeleccionadas.set(seleccionadas);
  }

  /**
   * Qué: Envía al backend las categorías favoritas seleccionadas (HDU 48.1).
   * Para qué: Persistir la selección del cliente y mostrar avisos amigables de éxito o error.
   */
  protected guardarCategoriasFavoritas(): void {
    this.guardandoCategorias.set(true);
    this.mensajeExitoCategorias.set('');
    this.errorCategorias.set('');
    const categorias = Array.from(this.categoriasFavoritasSeleccionadas());

    this.perfilService.actualizarCategoriasFavoritas(categorias).subscribe({
      next: (actualizadas) => {
        this.guardandoCategorias.set(false);
        this.categoriasFavoritasSeleccionadas.set(new Set(actualizadas));
        const mensaje = 'Tus categorías favoritas se han guardado correctamente.';
        this.mensajeExitoCategorias.set(mensaje);
        this.notificacionService.mostrar(mensaje, 'exito');
      },
      error: (error: HttpErrorResponse) => {
        this.guardandoCategorias.set(false);
        const mensaje = obtenerMensajeError(error, 'No se han podido guardar tus categorías favoritas.');
        this.errorCategorias.set(mensaje);
        this.notificacionService.mostrar(mensaje, 'error');
      },
    });
  }

  /**
   * Qué: Oculta el aviso de éxito de categorías favoritas.
   */
  protected ocultarMensajeExitoCategorias(): void {
    this.mensajeExitoCategorias.set('');
  }

  /**
   * Qué: Carga la configuración de factores 2FA y 3FA del cliente (HDU 367 / Tarea 373).
   * Para qué: Mostrar el estado de activación en el panel de seguridad.
   */
  protected cargarConfiguracionSeguridad(): void {
    this.perfilService.obtenerConfiguracionSeguridad().subscribe({
      next: (config) => this.configuracionSeguridad.set(config),
      error: () => this.errorSeguridad.set('No se pudo cargar la configuración de seguridad.'),
    });
  }

  /**
   * Qué: Activa o desactiva voluntariamente el segundo factor de autenticación (HDU 367 / Tarea 373 / HM-02).
   * Para desactivar exige confirmación por contraseña actual.
   */
  protected alternarSegundoFactor(evento: Event): void {
    const input = evento.target as HTMLInputElement;
    const check = input.checked;

    if (!check) {
      // Revertir visualmente el switch hasta que se confirme con la contraseña
      input.checked = true;
      this.factorADesactivar.set('2fa');
      this.contrasenaConfirmacion.set('');
      this.errorDialogoSeguridad.set('');
      return;
    }

    this.guardandoSeguridad.set(true);
    this.errorSeguridad.set('');
    this.mensajeExitoSeguridad.set('');

    this.perfilService.conmutarSegundoFactor(true).subscribe({
      next: (nuevaConfig) => {
        this.configuracionSeguridad.set(nuevaConfig);
        this.guardandoSeguridad.set(false);
        const mensaje = 'Segundo factor (2FA) activado correctamente.';
        this.mensajeExitoSeguridad.set(mensaje);
        this.notificacionService.mostrar(mensaje, 'exito');
      },
      error: (error: HttpErrorResponse) => {
        this.guardandoSeguridad.set(false);
        input.checked = false;
        const msg = obtenerMensajeError(error, 'No se pudo activar el segundo factor.');
        this.errorSeguridad.set(msg);
        this.notificacionService.mostrar(msg, 'error');
      },
    });
  }

  /**
   * Qué: Activa o desactiva voluntariamente el tercer factor de autenticación (HDU 367 / Tarea 373 / HM-02).
   * Para desactivar exige confirmación por contraseña actual.
   */
  protected alternarTercerFactor(evento: Event): void {
    const input = evento.target as HTMLInputElement;
    const check = input.checked;
    const configActual = this.configuracionSeguridad();

    if (check && !configActual?.segundoFactorHabilitado) {
      input.checked = false;
      const aviso = 'No se puede activar el tercer factor sin tener activo el segundo factor.';
      this.errorSeguridad.set(aviso);
      this.notificacionService.mostrar(aviso, 'error');
      return;
    }

    if (!check) {
      // Revertir visualmente el switch hasta que se confirme con la contraseña
      input.checked = true;
      this.factorADesactivar.set('3fa');
      this.contrasenaConfirmacion.set('');
      this.errorDialogoSeguridad.set('');
      return;
    }

    this.guardandoSeguridad.set(true);
    this.errorSeguridad.set('');
    this.mensajeExitoSeguridad.set('');

    this.perfilService.conmutarTercerFactor(true).subscribe({
      next: (nuevaConfig) => {
        this.configuracionSeguridad.set(nuevaConfig);
        this.guardandoSeguridad.set(false);
        const mensaje = 'Tercer factor (3FA) por correo electrónico activado correctamente.';
        this.mensajeExitoSeguridad.set(mensaje);
        this.notificacionService.mostrar(mensaje, 'exito');
      },
      error: (error: HttpErrorResponse) => {
        this.guardandoSeguridad.set(false);
        input.checked = false;
        const msg = obtenerMensajeError(error, 'No se pudo activar el tercer factor.');
        this.errorSeguridad.set(msg);
        this.notificacionService.mostrar(msg, 'error');
      },
    });
  }

  protected actualizarContrasenaConfirmacion(evento: Event): void {
    const input = evento.target as HTMLInputElement;
    this.contrasenaConfirmacion.set(input.value);
    this.errorDialogoSeguridad.set('');
  }

  protected cancelarDesactivacionFactor(): void {
    this.factorADesactivar.set(null);
    this.contrasenaConfirmacion.set('');
    this.errorDialogoSeguridad.set('');
  }

  protected confirmarDesactivacionFactor(): void {
    const factor = this.factorADesactivar();
    const pass = this.contrasenaConfirmacion().trim();
    if (!factor || !pass) {
      this.errorDialogoSeguridad.set('Introduce tu contraseña actual.');
      return;
    }

    this.guardandoSeguridad.set(true);
    this.errorDialogoSeguridad.set('');

    const peticion$ = factor === '2fa'
      ? this.perfilService.conmutarSegundoFactor(false, pass)
      : this.perfilService.conmutarTercerFactor(false, pass);

    peticion$.subscribe({
      next: (nuevaConfig) => {
        this.configuracionSeguridad.set(nuevaConfig);
        this.guardandoSeguridad.set(false);
        this.factorADesactivar.set(null);
        this.contrasenaConfirmacion.set('');
        const mensaje = factor === '2fa'
          ? 'Segundo factor (2FA) desactivado. Se ha desactivado también el tercer factor.'
          : 'Tercer factor (3FA) por correo electrónico desactivado.';
        this.mensajeExitoSeguridad.set(mensaje);
        this.notificacionService.mostrar(mensaje, 'exito');
      },
      error: (error: HttpErrorResponse) => {
        this.guardandoSeguridad.set(false);
        const msg = obtenerMensajeError(error, 'No se pudo desactivar el factor. Comprueba que tu contraseña actual sea correcta.');
        this.errorDialogoSeguridad.set(msg);
        this.notificacionService.mostrar(msg, 'error');
      },
    });
  }

  /**
   * Qué: Oculta el aviso de éxito de seguridad.
   */
  protected ocultarMensajeExitoSeguridad(): void {
    this.mensajeExitoSeguridad.set('');
  }

  /**
   * Qué: Actualiza el nombre guardado en la sesión del navegador.
   * Para qué: Que la cabecera muestre el nombre nuevo sin tener que volver a iniciar sesión.
   * Cómo: Si el nombre cambia, vuelve a guardar la sesión con el nombre nuevo (guardarSesion).
   */
  private actualizarNombreEnSesion(nombre: string): void {
    const usuario = this.sesionService.usuario();
    if (usuario && usuario.nombre !== nombre) {
      this.sesionService.guardarSesion({ ...usuario, nombre });
    }
  }
}

/**
 * Qué: Traduce un error de la baja de la cuenta a un mensaje para el cliente (HU-36).
 * Para qué: Explicar por qué no se ha podido eliminar la cuenta y dejar claro que sigue intacta.
 * Cómo: Contempla la falta de conexión; para el resto usa el "mensaje" del backend (por ejemplo, el 409
 *     de pedidos en curso) o un texto por defecto.
 */
function obtenerMensajeErrorBaja(error: HttpErrorResponse): string {
  if (error.status === 0) {
    return 'No se pudo conectar con ESIBuy. Tu cuenta no se ha eliminado; inténtalo de nuevo más tarde.';
  }
  return error.error?.mensaje ?? 'No se ha podido eliminar tu cuenta. Tu cuenta no se ha modificado; inténtalo de nuevo.';
}

/**
 * Qué: Traduce un error HTTP a un mensaje para la persona usuaria.
 * Para qué: Informar de fallos de conexión, permisos o validaciones del servidor.
 * Cómo: Contempla estado 0 y 403 y, en otro caso, el "mensaje" del backend o el texto por defecto.
 */
function obtenerMensajeError(error: HttpErrorResponse, porDefecto: string): string {
  if (error.status === 0) {
    return 'No se pudo conectar con ESIBuy. Comprueba que el servidor esté disponible.';
  }
  if (error.status === 403) {
    return (
      error.error?.mensaje ??
      'No tienes permisos para realizar esta operación o modificar directamente el estado Premium.'
    );
  }
  return error.error?.mensaje ?? porDefecto;
}
