
import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';

import { DialogoConfirmacionComponent } from '../../components/dialogo-confirmacion/dialogo-confirmacion.component';
import { EnlaceVolverComponent } from '../../components/enlace-volver/enlace-volver.component';
import { BajaVendedorService } from '../../services/identidad/baja-vendedor.service';
import { PerfilVendedorService } from '../../services/identidad/perfil-vendedor.service';
import { SesionService } from '../../services/identidad/sesion.service';
import { CategoriaService } from '../../services/tienda/categoria.service';
import { CategoriaOpcion } from '../../types/categoria';
import { DatosPerfilVendedor, PerfilVendedor } from '../../types/perfil-vendedor';
import { PATRON_APELLIDOS, PATRON_NOMBRE } from '../../utils/usuario.validators';

type FaseBaja = 'ninguna' | 'primer-aviso' | 'segundo-aviso';

type CampoPerfilVendedor = 'nombre' | 'apellidos' | 'nombreComercial' | 'categoriaId' | 'dni' | 'telefono';

/**
 * HDU 332 y HU-37: "Mi cuenta" del vendedor. Permite consultar y editar sus datos (el mismo formulario sirve para
 * ambas cosas: campos deshabilitados al consultar y habilitados al modificar) y solicitar la baja de la cuenta. El
 * correo y la contraseña nunca se editan aquí.
 */
@Component({
  selector: 'app-vendedor-mi-cuenta',
  imports: [ReactiveFormsModule, DialogoConfirmacionComponent, EnlaceVolverComponent],
  templateUrl: './vendedor-mi-cuenta.html',
  styleUrl: './vendedor-mi-cuenta.scss',
})
export class VendedorMiCuenta implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly perfilService = inject(PerfilVendedorService);
  private readonly categoriaService = inject(CategoriaService);
  private readonly bajaService = inject(BajaVendedorService);
  private readonly sesionService = inject(SesionService);
  private readonly router = inject(Router);

  // Baja de la cuenta (HU-37)
  protected readonly fase = signal<FaseBaja>('ninguna');
  protected readonly procesando = signal(false);
  protected readonly mensajeError = signal('');

  // Perfil del vendedor (HDU 332)
  protected readonly perfil = signal<PerfilVendedor | null>(null);
  protected readonly categorias = signal<CategoriaOpcion[]>([]);
  protected readonly cargando = signal(true);
  protected readonly errorCarga = signal<string | null>(null);
  protected readonly editando = signal(false);
  protected readonly guardando = signal(false);
  protected readonly errorGuardado = signal('');
  protected readonly mensajeExito = signal('');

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
    // Un nombre comercial hecho solo de espacios no vale: tiene que haber al menos un carácter visible
    nombreComercial: ['', [Validators.required, Validators.maxLength(150), Validators.pattern(/\S/)]],
    categoriaId: ['', [Validators.required]],
    dni: ['', [Validators.required, Validators.pattern(/^\d{8}[A-Za-z]$/)]],
    telefono: ['', [Validators.required, Validators.pattern(/^\d{9}$/)]],
  });

  /**
   * Qué: Arranca la página cargando el perfil y las categorías del catálogo.
   * Para qué: Que el vendedor vea sus datos y pueda cambiar su categoría nada más entrar.
   * Cómo: Llama a cargarPerfil() y cargarCategorias().
   */
  ngOnInit(): void {
    this.cargarPerfil();
    this.cargarCategorias();
  }

  /**
   * Qué: Carga las categorías públicas del catálogo.
   * Para qué: Rellenar el desplegable de categoría del formulario.
   * Cómo: Pide la lista a CategoriaService; si falla, deja el desplegable vacío y la plantilla lo avisa.
   */
  protected cargarCategorias(): void {
    this.categoriaService.listarCategoriasPublicas().subscribe({
      next: (categorias) => this.categorias.set(categorias),
      error: () => this.categorias.set([]),
    });
  }

  /**
   * Qué: Pide el perfil al backend y gestiona carga, éxito y error.
   * Para qué: Mostrar los datos del vendedor y permitir reintentar si falla (HDU 332).
   * Cómo: Activa el indicador de carga, llama a PerfilVendedorService.obtenerPerfil y aplica el resultado o el
   *     mensaje de error.
   */
  protected cargarPerfil(): void {
    this.cargando.set(true);
    this.errorCarga.set(null);
    this.perfilService.obtenerPerfil().subscribe({
      next: (perfil) => {
        this.aplicarPerfil(perfil);
        this.cargando.set(false);
      },
      error: (error: HttpErrorResponse) => {
        this.cargando.set(false);
        this.errorCarga.set(obtenerMensajeError(error, 'No se han podido cargar tus datos.'));
      },
    });
  }

  /**
   * Qué: Pasa la pantalla de consulta a modo edición.
   * Para qué: Reutilizar el mismo formulario para consultar y modificar.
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
   * Para qué: Dejar que el vendedor se arrepienta sin guardar nada.
   * Cómo: Vuelca de nuevo el último perfil recibido en el formulario (que lo deshabilita) y desactiva editando.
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
   * Para qué: Que el vendedor pueda cerrarlo con la ✕ cuando ya lo ha leído.
   * Cómo: Vacía la señal mensajeExito y la plantilla deja de pintar el aviso.
   */
  protected ocultarMensajeExito(): void {
    this.mensajeExito.set('');
  }

  /**
   * Qué: Indica si un campo debe mostrar su mensaje de error.
   * Para qué: Mostrar validaciones mientras se rellena, solo en campos ya tocados.
   * Cómo: Devuelve true si el control es inválido y está touched.
   */
  protected campoInvalido(nombre: CampoPerfilVendedor): boolean {
    const control = this.formulario.controls[nombre];
    return control.invalid && control.touched;
  }

  /**
   * Qué: Gestiona el botón "Guardar cambios".
   * Para qué: Validar el formulario antes de enviarlo al servidor.
   * Cómo: Si es inválido marca todos los errores y no envía nada; si es válido llama a enviar().
   */
  protected guardar(): void {
    if (this.formulario.invalid) {
      this.formulario.markAllAsTouched();
      return;
    }
    this.enviar(this.construirDatos());
  }

  /**
   * Qué: Envía los datos al backend y gestiona la respuesta.
   * Para qué: Guardar el perfil y avisar del resultado (HDU 332).
   * Cómo: Con éxito vuelca el perfil devuelto, actualiza el nombre de la sesión y vuelve al modo consulta. Si el
   *     servidor responde 409 marca el nombre comercial como repetido; con cualquier otro error muestra su mensaje.
   */
  private enviar(datos: DatosPerfilVendedor): void {
    if (this.guardando()) {
      return;
    }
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
        if (error.status === 409) {
          const control = this.formulario.controls.nombreComercial;
          control.setErrors({ repetido: true });
          control.markAsTouched();
          return;
        }
        this.errorGuardado.set(obtenerMensajeError(error, 'No se han podido guardar los cambios.'));
      },
    });
  }

  /**
   * Qué: Vuelca un perfil recibido en la pantalla.
   * Para qué: Mantener el formulario sincronizado con lo que hay guardado, tanto al cargar como al guardar o
   *     cancelar.
   * Cómo: Guarda el perfil en la señal, hace setValue en el formulario, lo marca como pristine y lo deshabilita
   *     (modo consulta).
   */
  private aplicarPerfil(perfil: PerfilVendedor): void {
    this.perfil.set(perfil);
    this.formulario.setValue({
      nombre: perfil.nombre,
      apellidos: perfil.apellidos,
      nombreComercial: perfil.nombreComercial,
      categoriaId: perfil.categoriaId ?? '',
      dni: perfil.dni ?? '',
      telefono: perfil.telefono ?? '',
    });
    this.formulario.markAsPristine();
    this.formulario.disable();
  }

  /**
   * Qué: Construye el DatosPerfilVendedor que se envía al backend.
   * Para qué: Enviar los valores limpios y solo los campos modificables (nunca el correo ni la contraseña).
   * Cómo: Lee getRawValue (funciona aunque el formulario esté deshabilitado) y recorta espacios.
   */
  private construirDatos(): DatosPerfilVendedor {
    const valores = this.formulario.getRawValue();
    return {
      nombre: valores.nombre.trim(),
      apellidos: valores.apellidos.trim(),
      nombreComercial: valores.nombreComercial.trim(),
      categoriaId: valores.categoriaId,
      dni: valores.dni.trim(),
      telefono: valores.telefono.trim(),
    };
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

  protected solicitarBaja(): void {
    this.mensajeError.set('');
    this.fase.set('primer-aviso');
  }

  protected continuarBaja(): void {
    this.fase.set('segundo-aviso');
  }

  protected cancelarBaja(): void {
    this.fase.set('ninguna');
  }

  protected confirmarBaja(): void {
    if (this.procesando() || this.fase() !== 'segundo-aviso') {
      return;
    }

    this.fase.set('ninguna');
    this.procesando.set(true);
    this.mensajeError.set('');

    this.bajaService.darDeBaja().subscribe({
      next: () => {
        // El backend ya ha eliminado la cuenta y revocado sus sesiones.
        this.sesionService.olvidarSesion();
        void this.router.navigateByUrl('/');
      },
      error: (error: HttpErrorResponse) => {
        this.procesando.set(false);

        if (error.status === 409) {
          this.mensajeError.set(
            'No puedes eliminar tu cuenta mientras tengas ' +
            'pedidos pendientes de gestionar.'
          );
        } else if (error.status === 401) {
          this.sesionService.olvidarSesion();
          void this.router.navigateByUrl('/iniciar-sesion');
        } else {
          this.mensajeError.set(
            'No se ha podido eliminar la cuenta. Inténtalo de nuevo.'
          );
        }
      },
    });
  }
}

/**
 * Qué: Traduce un error HTTP a un mensaje para el vendedor.
 * Para qué: Informar de fallos de conexión, permisos o validaciones del servidor.
 * Cómo: Contempla estado 0 y 403 y, en otro caso, el "mensaje" del backend o el texto por defecto.
 */
function obtenerMensajeError(error: HttpErrorResponse, porDefecto: string): string {
  if (error.status === 0) {
    return 'No se pudo conectar con ESIBuy. Comprueba que el servidor esté disponible.';
  }
  if (error.status === 403) {
    return 'No tienes permisos para gestionar esta cuenta.';
  }
  return error.error?.mensaje ?? porDefecto;
}
