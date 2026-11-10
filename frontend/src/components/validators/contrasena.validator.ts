import {
  AbstractControl,
  ValidationErrors,
  ValidatorFn
} from '@angular/forms';

// Requisitos de complejidad de la contraseña
export const REQUISITOS_CONTRASENA: {
  texto: string;
  cumple: (p: string) => boolean;
}[] = [
  {
    texto: 'Al menos 8 caracteres',
    cumple: p => Array.from(p).length >= 8
  },
  {
    texto: 'Una letra mayúscula',
    cumple: p => /\p{Lu}/u.test(p)
  },
  {
    texto: 'Una letra minúscula',
    cumple: p => /\p{Ll}/u.test(p)
  },
  {
    texto: 'Un número',
    cumple: p => /\p{Nd}/u.test(p)
  },
  {
    texto: 'Un carácter especial',
    cumple: p => /[^\p{L}\p{N}\s\p{Cc}\p{Cf}]/u.test(p)
  }
];

// Comprobar los requisitos de complejidad
export function contrasenaSegura(
  control: AbstractControl
): ValidationErrors | null {
  const valor: string = control.value ?? '';

  if (!valor) return null;

  return REQUISITOS_CONTRASENA.every(r => r.cumple(valor))
    ? null
    : { contrasenaDebil: true };
}

// Normalizar para comparar datos personales
// No modifica la contraseña original
function normalizar(texto: string): string {
  return texto
    .toLowerCase()
    .normalize('NFD')
    .replace(/\p{M}+/gu, '')
    .replace(/[._-]/g, '');
}

// Comprobar que la contraseña no contiene datos personales
export const contrasenaSinDatosPersonales: ValidatorFn = (
  control: AbstractControl
): ValidationErrors | null => {
  const password: string = control.get('password')?.value ?? '';
  const email: string = control.get('email')?.value ?? '';
  const nombre: string = control.get('nombre')?.value ?? '';

  if (!password) return null;

  const claveNormalizada = normalizar(password);

  // Correo completo
  if (email &&
      password.toLowerCase().includes(email.toLowerCase())) {
    return { contieneCorreo: true };
  }

  // Identificador del correo
  if (email.includes('@')) {
    const identificador = normalizar(email.split('@', 2)[0]);

    if (Array.from(identificador).length >= 4 &&
        claveNormalizada.includes(identificador)) {
      return { contieneIdentificador: true };
    }
  }

  // Nombre del usuario
  const nombreNormalizado = normalizar(nombre);

  if (Array.from(nombreNormalizado).length >= 4 &&
      claveNormalizada.includes(nombreNormalizado)) {
    return { contieneNombre: true };
  }

  return null;
};
