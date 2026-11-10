import { Component, OnInit, input, output } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Categoria, DatosCategoria } from '../../../../types/categoria';

export const LONGITUD_MINIMA_NOMBRE = 2;
export const LONGITUD_MAXIMA_NOMBRE = 50;
export const LONGITUD_MAXIMA_DESCRIPCION = 255;

/** Formulario de alta y edición de categorías (se muestra dentro de una ventana emergente). */
@Component({
  selector: 'app-formulario-categoria',
  imports: [ReactiveFormsModule],
  templateUrl: './formulario-categoria.component.html',
  styleUrl: './formulario-categoria.component.scss',
})
export class FormularioCategoriaComponent implements OnInit {
  /** Categoría a editar; si no se indica, el formulario sirve para dar de alta una nueva. */
  readonly categoria = input<Categoria | null>(null);
  readonly guardando = input(false);
  readonly errorServidor = input('');

  readonly guardar = output<DatosCategoria>();
  readonly cancelar = output<void>();

  protected readonly maximoNombre = LONGITUD_MAXIMA_NOMBRE;
  protected readonly maximoDescripcion = LONGITUD_MAXIMA_DESCRIPCION;

  protected readonly formulario = new FormGroup({
    nombre: new FormControl('', {
      nonNullable: true,
      validators: [
        Validators.required,
        Validators.pattern(/\S/),
        Validators.minLength(LONGITUD_MINIMA_NOMBRE),
        Validators.maxLength(LONGITUD_MAXIMA_NOMBRE),
      ],
    }),
    descripcion: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.pattern(/\S/), Validators.maxLength(LONGITUD_MAXIMA_DESCRIPCION)],
    }),
  });
  protected readonly nombre = this.formulario.controls.nombre;
  protected readonly descripcion = this.formulario.controls.descripcion;

  ngOnInit(): void {
    const categoria = this.categoria();
    if (categoria) {
      this.formulario.setValue({ nombre: categoria.nombre, descripcion: categoria.descripcion ?? '' });
    }
  }

  enviar(): void {
    if (this.formulario.invalid) {
      this.formulario.markAllAsTouched();
      return;
    }
    this.guardar.emit({ nombre: this.nombre.value.trim(), descripcion: this.descripcion.value.trim() });
  }
}
