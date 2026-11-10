import { RouterLink } from '@angular/router';
import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import {
  FormBuilder,
  ReactiveFormsModule,
  Validators,
  AbstractControl,
  ValidationErrors,
} from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';

import { RegistroService } from '../../services/identidad/registro.service';
import { CategoriaService } from '../../services/tienda/categoria.service';
import { RegisterCliente } from '../../types/register-cliente';
import { RegisterVendedor } from '../../types/register-vendedor';
import { CategoriaOpcion } from '../../types/categoria';

import { PATRON_NOMBRE, PATRON_APELLIDOS, mayorDeEdad } from '../../utils/usuario.validators';

import {
  REQUISITOS_CONTRASENA,
  contrasenaSegura,
  contrasenaSinDatosPersonales,
} from '../../utils/contrasena.validator';

type TipoRegistro = 'cliente' | 'vendedor';
type Vista = 'seleccion' | 'formulario';

/**
 * Comprueba que la contraseña y su confirmación coincidan.
 * @param control Formulario que contiene ambas contraseñas.
 * @returns Error de validación si no coinciden; null en caso contrario.
 */
function contrasenasCoinciden(control: AbstractControl): ValidationErrors | null {
  const password = control.get('password')?.value;
  const confirmacion = control.get('confirmarPassword')?.value;

  if (!password || !confirmacion) {
    return null;
  }

  return password === confirmacion ? null : { contrasenasNoCoinciden: true };
}

@Component({
  selector: 'app-registro',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink],
  templateUrl: './registro.html',
  styleUrl: './registro.css',
})
export class Registro implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly registroService = inject(RegistroService);
  private readonly categoriaService = inject(CategoriaService);

  vista: Vista = 'seleccion';
  tipo: TipoRegistro = 'cliente';

  cargando = false;
  error = '';
  exito = false;
  mostrarContrasena = false;
  mostrarConfirmacion = false;
  imagenSeleccionada: File | null = null;

  // Se cargan desde MongoDB (GET /api/categorias/publicas) para el desplegable del vendedor.
  categorias: CategoriaOpcion[] = [];

  clienteForm = this.fb.nonNullable.group(
    {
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
      fechaNacimiento: ['', [Validators.required, mayorDeEdad]],
      dni: ['', [Validators.required, Validators.pattern(/^\d{8}[A-Za-z]$/)]],
      email: ['', [Validators.required, Validators.email]],
      telefono: ['', [Validators.required, Validators.pattern(/^\d{9}$/)]],
      password: ['', [Validators.required, contrasenaSegura]],
      confirmarPassword: ['', Validators.required],
      tipoCliente: ['NORMAL' as 'NORMAL' | 'PREMIUM', Validators.required],
    },
    {
      validators: [contrasenaSinDatosPersonales, contrasenasCoinciden],
    },
  );

  vendedorForm = this.fb.nonNullable.group(
    {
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
      categoriaId: ['', Validators.required],
      nombreComercial: ['', Validators.required],
      dni: ['', [Validators.required, Validators.pattern(/^\d{8}[A-Za-z]$/)]],
      email: ['', [Validators.required, Validators.email]],
      telefono: ['', [Validators.required, Validators.pattern(/^\d{9}$/)]],
      password: ['', [Validators.required, contrasenaSegura]],
      confirmarPassword: ['', Validators.required],
    },
    {
      validators: [contrasenaSinDatosPersonales, contrasenasCoinciden],
    },
  );

  contrasenasNoCoinciden(): boolean {
    if (this.tipo === 'cliente') {
      return (
        this.clienteForm.hasError('contrasenasNoCoinciden') &&
        (this.clienteForm.controls.confirmarPassword.touched ||
          this.clienteForm.controls.confirmarPassword.dirty)
      );
    }

    return (
      this.vendedorForm.hasError('contrasenasNoCoinciden') &&
      (this.vendedorForm.controls.confirmarPassword.touched ||
        this.vendedorForm.controls.confirmarPassword.dirty)
    );
  }

  ngOnInit(): void {
    this.categoriaService.listarCategoriasPublicas().subscribe({
      next: (categorias) => (this.categorias = categorias),
      error: () => (this.categorias = []),
    });
  }

  seleccionarTipo(tipo: TipoRegistro): void {
    this.tipo = tipo;
    this.vista = 'formulario';
    this.mostrarContrasena = false;
    this.mostrarConfirmacion = false;
    this.error = '';
    this.exito = false;
    this.imagenSeleccionada = null;
  }

  volver(): void {
    this.vista = 'seleccion';
    this.mostrarContrasena = false;
    this.mostrarConfirmacion = false;
    this.error = '';
    this.exito = false;
    this.imagenSeleccionada = null;
  }

  alternarVisibilidadContrasena(): void {
    this.mostrarContrasena = !this.mostrarContrasena;
  }

  alternarVisibilidadConfirmacion(): void {
    this.mostrarConfirmacion = !this.mostrarConfirmacion;
  }

  readonly requisitosContrasena = REQUISITOS_CONTRASENA;

  get errorDatosPersonales(): string | null {
    const form = this.tipo === 'cliente' ? this.clienteForm : this.vendedorForm;

    if (form.hasError('contieneCorreo')) {
      return 'La contraseña no puede contener el correo electrónico.';
    }

    if (form.hasError('contieneIdentificador')) {
      return 'La contraseña no puede contener el identificador del correo.';
    }

    if (form.hasError('contieneNombre')) {
      return 'La contraseña no puede contener tu nombre.';
    }

    return null;
  }

  get contrasenaActual(): string {
    const form = this.tipo === 'cliente' ? this.clienteForm : this.vendedorForm;
    return form.controls.password.value;
  }

  cumpleRequisito(requisito: { cumple: (p: string) => boolean }): boolean {
    return requisito.cumple(this.contrasenaActual);
  }

  enviar(): void {
    const form = this.tipo === 'cliente' ? this.clienteForm : this.vendedorForm;

    if (form.invalid) {
      form.markAllAsTouched();
      return;
    }

    this.cargando = true;
    this.error = '';
    this.exito = false;

    if (this.tipo === 'cliente') {
      const { confirmarPassword, ...valores } = this.clienteForm.getRawValue();

      const datos: RegisterCliente = {
        ...valores,
        imagen: null,
      };

      this.registroService.registrarCliente(datos, this.imagenSeleccionada).subscribe({
        next: () => this.registroCorrecto(),
        error: (err) => this.registroFallido(err),
      });
    } else {
      const { confirmarPassword, ...valores } = this.vendedorForm.getRawValue();

      const datos: RegisterVendedor = {
        ...valores,
        imagen: null,
      };

      this.registroService.registrarVendedor(datos, this.imagenSeleccionada).subscribe({
        next: () => this.registroCorrecto(),
        error: (err) => this.registroFallido(err),
      });
    }
  }

  private registroCorrecto(): void {
    this.cargando = false;
    this.exito = true;
  }

  private registroFallido(err: HttpErrorResponse): void {
    this.cargando = false;

    if (
      err.status === 400 &&
      err.error?.codigo === 'IMAGEN_INVALIDA' &&
      typeof err.error?.mensaje === 'string'
    ) {
      this.error = err.error.mensaje;
    } else if (err.status === 400 || err.status === 409) {
      this.error = 'No se ha podido completar el registro. Comprueba los datos introducidos.';
    } else if (err.status === 0) {
      this.error = 'No se pudo conectar con ESIBuy. Comprueba que el servidor esté disponible.';
    } else {
      this.error = 'No se ha podido completar el registro. Inténtalo de nuevo más tarde.';
    }
  }

  campoInvalido(nombre: string): boolean {
    let campo: AbstractControl | null;
    if (this.tipo === 'cliente') {
      campo = this.clienteForm.get(nombre);
    } else {
      campo = this.vendedorForm.get(nombre);
    }

    return !!(campo?.invalid && campo?.touched);
  }

  seleccionarImagen(event: Event): void {
    const input = event.target as HTMLInputElement;
    const archivo = input.files?.[0] ?? null;

    this.imagenSeleccionada = null;

    if (!archivo) {
      return;
    }

    const tiposPermitidos = ['image/jpeg', 'image/png'];

    if (!tiposPermitidos.includes(archivo.type)) {
      this.error = 'Solo se permiten imágenes JPG o PNG.';
      input.value = '';
      return;
    }

    if (archivo.size > 2 * 1024 * 1024) {
      this.error = 'La imagen no puede superar los 2 MB.';
      input.value = '';
      return;
    }

    this.error = '';
    this.imagenSeleccionada = archivo;
  }
}
