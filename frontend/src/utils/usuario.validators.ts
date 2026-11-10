import { AbstractControl, ValidationErrors } from '@angular/forms';

export const PATRON_NOMBRE = /^[A-Za-zÁÉÍÓÚÜÑáéíóúüñ]+(?: [A-Za-zÁÉÍÓÚÜÑáéíóúüñ]+)*$/;

export const PATRON_APELLIDOS = /^[A-Za-zÁÉÍÓÚÜÑáéíóúüñ]+(?:[ -][A-Za-zÁÉÍÓÚÜÑáéíóúüñ]+)*$/;

/**
 * Qué: Validador de formulario que exige 18 años cumplidos.
 * Para qué: Impedir que se registren o editen clientes menores de edad en registro, perfil y
 *     panel.
 * Cómo: Convierte la fecha del campo, calcula la edad con año, mes y día y devuelve { menorDeEdad
 *     } o { fechaInvalida } si falla.
 */
export function mayorDeEdad(control: AbstractControl): ValidationErrors | null {
  if (!control.value) {
    return null;
  }

  const fecha = new Date(`${control.value}T12:00:00`);
  if (Number.isNaN(fecha.getTime())) {
    return { fechaInvalida: true };
  }

  const hoy = new Date();
  let edad = hoy.getFullYear() - fecha.getFullYear();
  const mes = hoy.getMonth() - fecha.getMonth();
  if (mes < 0 || (mes === 0 && hoy.getDate() < fecha.getDate())) {
    edad--;
  }

  return edad >= 18 ? null : { menorDeEdad: true };
}
