import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, output, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { VentanaModalComponent } from '../../../../components/ventana-modal/ventana-modal.component';
import { UsuarioService } from '../../../../services/identidad/usuario.service';
import { Usuario } from '../../../../types/usuario';
import { PATRON_APELLIDOS, PATRON_NOMBRE } from '../../../../utils/usuario.validators';
import { REQUISITOS_CONTRASENA, contrasenaSegura } from '../../../../utils/contrasena.validator';

/** Crear administrador: formulario dentro de una ventana emergente, abierto desde el panel de usuarios. */
@Component({
  selector: 'app-crear-administrador',
  imports: [ReactiveFormsModule, VentanaModalComponent],
  templateUrl: './crear-administrador.component.html',
  styleUrl: './crear-administrador.component.scss',
})
export class CrearAdministradorComponent {
  private readonly fb = inject(FormBuilder);
  private readonly usuarioService = inject(UsuarioService);

  readonly cerrar = output<void>();
  readonly creado = output<Usuario>();

  protected readonly requisitos = REQUISITOS_CONTRASENA;
  protected readonly enviando = signal(false);
  protected readonly error = signal('');
  protected readonly mostrarContrasena = signal(false);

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
    email: ['', [Validators.required, Validators.email, Validators.maxLength(254)]],
    sede: ['', [Validators.maxLength(100)]],
    password: ['', [Validators.required, contrasenaSegura]],
  });

  /**
   * Qué: Indica si un campo debe mostrar su mensaje de error.
   * Para qué: Enseñar errores solo cuando el usuario ya ha tocado el campo, no al abrir la ventana.
   * Cómo: Devuelve true si el control es inválido y está marcado como touched.
   */
  protected campoInvalido(nombre: 'nombre' | 'apellidos' | 'email' | 'sede' | 'password'): boolean {
    const control = this.formulario.controls[nombre];
    return control.invalid && control.touched;
  }

  /**
   * Qué: Indica si la contraseña escrita cumple un requisito concreto.
   * Para qué: Pintar en vivo la lista de requisitos (cumplido o pendiente) mientras se escribe.
   * Cómo: Ejecuta la función cumple del requisito con el valor actual del campo contraseña.
   */
  protected cumpleRequisito(requisito: { cumple: (contrasena: string) => boolean }): boolean {
    return requisito.cumple(this.formulario.controls.password.value);
  }

  /**
   * Qué: Muestra u oculta la contraseña escrita.
   * Para qué: Que quien crea la cuenta pueda comprobar lo que ha escrito.
   * Cómo: Invierte la señal mostrarContrasena, que el template usa para cambiar el type del input.
   */
  protected alternarContrasena(): void {
    this.mostrarContrasena.update((visible) => !visible);
  }

  /**
   * Qué: Envía el formulario para crear el administrador.
   * Para qué: Completar el alta desde el botón "Crear administrador".
   * Cómo: Si es inválido marca todos los campos para mostrar errores; si es válido limpia los
   *     textos, llama a UsuarioService.crearAdministrador, y emite "creado" al terminar o muestra el
   *     error del servidor.
   */
  protected enviar(): void {
    if (this.formulario.invalid) {
      this.formulario.markAllAsTouched();
      return;
    }

    const valores = this.formulario.getRawValue();
    this.enviando.set(true);
    this.error.set('');
    this.usuarioService
      .crearAdministrador({
        nombre: valores.nombre.trim(),
        apellidos: valores.apellidos.trim(),
        email: valores.email.trim(),
        password: valores.password,
        sede: valores.sede.trim() || null,
      })
      .subscribe({
        next: (usuario) => {
          this.enviando.set(false);
          this.creado.emit(usuario);
        },
        error: (respuesta: HttpErrorResponse) => {
          this.enviando.set(false);
          this.error.set(obtenerMensajeError(respuesta));
        },
      });
  }
}

/**
 * Qué: Traduce un error HTTP a un mensaje para la persona usuaria.
 * Para qué: Dar mensajes claros y asépticos si falla la conexión, los permisos o el servidor.
 * Cómo: Distingue estado 0 (sin conexión), 403 (sin permisos) y usa el "mensaje" del backend (p.
 *     ej. 409) si existe.
 */
function obtenerMensajeError(respuesta: HttpErrorResponse): string {
  if (respuesta.status === 0) {
    return 'No se ha podido conectar con el servidor. Inténtalo de nuevo más tarde.';
  }
  if (respuesta.status === 403) {
    return 'No tienes permisos para crear administradores.';
  }
  return respuesta.error?.mensaje ?? 'No se ha podido crear el administrador.';
}
