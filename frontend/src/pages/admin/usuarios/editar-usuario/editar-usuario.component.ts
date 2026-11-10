import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, inject, input, output, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { forkJoin } from 'rxjs';
import { VentanaModalComponent } from '../../../../components/ventana-modal/ventana-modal.component';
import { CategoriaService } from '../../../../services/tienda/categoria.service';
import { UsuarioService } from '../../../../services/identidad/usuario.service';
import { CategoriaOpcion } from '../../../../types/categoria';
import { DatosEdicionUsuario, RolUsuario, TipoCliente, UsuarioDetalle } from '../../../../types/usuario';
import { PATRON_APELLIDOS, PATRON_NOMBRE, mayorDeEdad } from '../../../../utils/usuario.validators';

type CampoEdicion = 'nombre' | 'apellidos' | 'email' | 'telefono' | 'dni' | 'fechaNacimiento' | 'nombreComercial' | 'categoriaId' | 'sede';

/** HU-25: formulario de edición de un usuario (campos comunes y bloque propio de su rol) en una ventana emergente. */
@Component({
  selector: 'app-editar-usuario',
  imports: [ReactiveFormsModule, VentanaModalComponent],
  templateUrl: './editar-usuario.component.html',
  styleUrl: './editar-usuario.component.scss',
})
export class EditarUsuarioComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly usuarioService = inject(UsuarioService);
  private readonly categoriaService = inject(CategoriaService);

  readonly idUsuario = input.required<string>();
  readonly cerrar = output<void>();
  readonly guardado = output<void>();

  protected readonly cargando = signal(true);
  protected readonly errorCarga = signal('');
  protected readonly enviando = signal(false);
  protected readonly errorGuardado = signal('');
  protected readonly rol = signal<RolUsuario | null>(null);
  protected readonly categorias = signal<CategoriaOpcion[]>([]);

  protected readonly formulario = this.fb.nonNullable.group({
    nombre: ['', [Validators.required, Validators.minLength(2), Validators.maxLength(100), Validators.pattern(PATRON_NOMBRE)]],
    apellidos: ['', [Validators.required, Validators.minLength(2), Validators.maxLength(150), Validators.pattern(PATRON_APELLIDOS)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(254)]],
    telefono: ['', [Validators.pattern(/^\d{9}$/)]],
    dni: ['', [Validators.maxLength(20)]],
    fechaNacimiento: [''],
    tipoCliente: ['NORMAL' as TipoCliente],
    nombreComercial: ['', [Validators.maxLength(150)]],
    categoriaId: [''],
    sede: ['', [Validators.maxLength(100)]],
  });

  /**
   * Qué: Carga a la vez el detalle del usuario y la lista pública de categorías.
   * Para qué: Tener los datos y el desplegable de categorías listos antes de enseñar el formulario.
   * Cómo: forkJoin de ambas peticiones: al responder rellena el formulario; si falla muestra el
   *     error y permite cerrar.
   */
  ngOnInit(): void {
    forkJoin({
      detalle: this.usuarioService.obtenerDetalleUsuario(this.idUsuario()),
      categorias: this.categoriaService.listarCategoriasPublicas(),
    }).subscribe({
      next: ({ detalle, categorias }) => {
        this.categorias.set(categorias);
        this.aplicarDetalle(detalle);
        this.cargando.set(false);
      },
      error: (respuesta: HttpErrorResponse) => {
        this.errorCarga.set(obtenerMensajeError(respuesta, 'No se han podido cargar los datos del usuario.'));
        this.cargando.set(false);
      },
    });
  }

  /**
   * Qué: Indica si un campo debe mostrar su mensaje de error.
   * Para qué: Enseñar errores solo cuando el campo ya ha sido tocado.
   * Cómo: Devuelve true si el control es inválido y está touched.
   */
  protected campoInvalido(nombre: CampoEdicion): boolean {
    const control = this.formulario.controls[nombre];
    return control.invalid && control.touched;
  }

  /**
   * Qué: Guarda los cambios del usuario.
   * Para qué: Completar la edición desde el botón "Guardar cambios" (HU-25).
   * Cómo: Si el formulario es inválido marca los errores; si no, llama a actualizarUsuario con
   *     construirDatos() y emite "guardado" o muestra el error del servidor (email o nombre
   *     comercial repetidos, etc.).
   */
  protected enviar(): void {
    if (this.formulario.invalid) {
      this.formulario.markAllAsTouched();
      return;
    }

    this.enviando.set(true);
    this.errorGuardado.set('');
    this.usuarioService.actualizarUsuario(this.idUsuario(), this.construirDatos()).subscribe({
      next: () => {
        this.enviando.set(false);
        this.guardado.emit();
      },
      error: (respuesta: HttpErrorResponse) => {
        this.enviando.set(false);
        this.errorGuardado.set(obtenerMensajeError(respuesta, 'No se han podido guardar los cambios.'));
      },
    });
  }

  /**
   * Qué: Vuelca el detalle recibido en el formulario.
   * Para qué: Que el formulario aparezca con los datos actuales y los bloques propios del rol.
   * Cómo: Guarda el rol, ajusta los validadores, hace setValue con valores vacíos para los null y
   *     marca el formulario como pristine.
   */
  private aplicarDetalle(detalle: UsuarioDetalle): void {
    this.rol.set(detalle.rol);
    this.configurarValidadores(detalle.rol);
    this.formulario.setValue({
      nombre: detalle.nombre ?? '',
      apellidos: detalle.apellidos ?? '',
      email: detalle.email,
      telefono: detalle.telefono ?? '',
      dni: detalle.dni ?? '',
      fechaNacimiento: detalle.fechaNacimiento ?? '',
      tipoCliente: detalle.tipoCliente ?? 'NORMAL',
      nombreComercial: detalle.nombreComercial ?? '',
      categoriaId: detalle.categoriaId ?? '',
      sede: detalle.sede ?? '',
    });
    this.formulario.markAsPristine();
  }

  /**
   * Qué: Activa los validadores propios del rol del usuario.
   * Para qué: Que solo sean obligatorios los campos que existen para ese rol (fecha en cliente;
   *     nombre comercial y categoría en vendedor).
   * Cómo: Asigna validators a los controles del rol y recalcula la validez de todos con
   *     updateValueAndValidity.
   */
  private configurarValidadores(rol: RolUsuario): void {
    const controles = this.formulario.controls;
    if (rol === 'CLIENTE') {
      controles.fechaNacimiento.setValidators([Validators.required, mayorDeEdad]);
    }
    if (rol === 'VENDEDOR') {
      controles.nombreComercial.setValidators([Validators.required, Validators.maxLength(150)]);
      controles.categoriaId.setValidators([Validators.required]);
    }
    Object.values(controles).forEach((control) => control.updateValueAndValidity());
  }

  /**
   * Qué: Construye el objeto DatosEdicionUsuario que se envía al backend.
   * Para qué: Enviar solo los campos del rol de la cuenta y el resto a null.
   * Cómo: Lee los valores del formulario, recorta espacios, convierte vacíos a null y rellena según
   *     el rol.
   */
  private construirDatos(): DatosEdicionUsuario {
    const valores = this.formulario.getRawValue();
    const rol = this.rol();
    return {
      nombre: valores.nombre.trim(),
      apellidos: valores.apellidos.trim(),
      email: valores.email.trim(),
      telefono: rol === 'ADMIN' ? null : vacioANulo(valores.telefono),
      dni: rol === 'ADMIN' ? null : vacioANulo(valores.dni),
      fechaNacimiento: rol === 'CLIENTE' ? valores.fechaNacimiento : null,
      tipoCliente: rol === 'CLIENTE' ? valores.tipoCliente : null,
      nombreComercial: rol === 'VENDEDOR' ? valores.nombreComercial.trim() : null,
      categoriaId: rol === 'VENDEDOR' ? valores.categoriaId : null,
      sede: rol === 'ADMIN' ? vacioANulo(valores.sede) : null,
    };
  }
}

/**
 * Qué: Convierte una cadena vacía en null.
 * Para qué: Que el backend reciba null (y no "") en campos opcionales como teléfono o sede.
 * Cómo: Recorta el texto y devuelve null si queda vacío.
 */
function vacioANulo(texto: string): string | null {
  const limpio = texto.trim();
  return limpio === '' ? null : limpio;
}

/**
 * Qué: Traduce un error HTTP a un mensaje para la persona usuaria.
 * Para qué: Informar de fallos de conexión, permisos o validaciones del servidor.
 * Cómo: Contempla estado 0 y 403 y, en otro caso, usa el "mensaje" del backend o el texto por
 *     defecto recibido.
 */
function obtenerMensajeError(respuesta: HttpErrorResponse, porDefecto: string): string {
  if (respuesta.status === 0) {
    return 'No se ha podido conectar con el servidor. Inténtalo de nuevo más tarde.';
  }
  if (respuesta.status === 403) {
    return 'No tienes permisos para editar usuarios.';
  }
  return respuesta.error?.mensaje ?? porDefecto;
}
