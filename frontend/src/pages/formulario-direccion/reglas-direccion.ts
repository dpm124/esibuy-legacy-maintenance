import { AbstractControl, ValidationErrors, ValidatorFn } from '@angular/forms';
import { PATRON_CODIGO_POSTAL, codigoDeProvincia } from './provincias';

/*
 * HU-05: reglas de cada dato de la dirección. Son las MISMAS que comprueba el backend
 * (backend/.../identidad/dto/DireccionPeticion.java): aquí sirven para avisar al momento, mientras se escribe;
 * allí, para proteger de verdad, porque cualquiera puede llamar a la API sin pasar por la web.
 */

// Mismos límites que el backend y que el validador de MongoDB (script 007)
export const CALLE_MAXIMA = 150;
export const NUMERO_MAXIMO = 10;
export const PISO_MAXIMO = 50;
export const LUGAR_MAXIMO = 100;

/** Letras, también con tilde, diéresis, ñ o ç (rango Latin-1 sin los signos × y ÷). */
const LETRAS = 'A-Za-zÀ-ÖØ-öø-ÿ';
/** Los dos apóstrofos que se escriben: el recto (') y el tipográfico (’). */
const APOSTROFOS = "'’";
/** Los indicadores ordinales de "3º" o "1ª". */
const ORDINALES = 'ºª';

/** Calle: empieza por letra, al menos 3 letras; letras, números, espacios y . , - ' º ª / */
export const PATRON_CALLE = new RegExp(
  `^(?=(?:[^${LETRAS}]*[${LETRAS}]){3})[${LETRAS}][${LETRAS}0-9 .,${APOSTROFOS}${ORDINALES}/-]*$`,
);
/** Número: de 1 a 99999 con una letra opcional (12, 12B, 12 B), o "s/n" */
export const PATRON_NUMERO = /^(?:[1-9]\d{0,4}(?: ?[A-Za-z])?|[sS]\/[nN])$/;
/** Piso o puerta: letras, números, espacios y . , - º ª / (empezando por letra o número) */
export const PATRON_PISO = new RegExp(`^[${LETRAS}0-9${ORDINALES}][${LETRAS}0-9${ORDINALES} .,/-]*$`);
/** Código postal: solo cifras (además, PATRON_CODIGO_POSTAL de provincias.ts exige 5 y que sea español) */
export const PATRON_SOLO_NUMEROS = /^\d+$/;
/** Ciudad: empieza por letra, al menos 2 letras, sin números; letras, espacios, guiones, apóstrofos y puntos */
export const PATRON_CIUDAD = new RegExp(`^(?=(?:[^${LETRAS}]*[${LETRAS}]){2})[${LETRAS}][${LETRAS} .${APOSTROFOS}-]*$`);

/**
 * Regla "obligatorio" que, a diferencia de Validators.required de Angular, tampoco acepta un campo
 * relleno solo con espacios. Da el error 'required', igual que la de Angular.
 *
 * @param control campo del formulario
 * @returns el error 'required' o null si tiene algo escrito
 */
export const obligatorio: ValidatorFn = (control: AbstractControl): ValidationErrors | null =>
  String(control.value ?? '').trim() === '' ? { required: true } : null;

/**
 * Crea una regla que comprueba un patrón y, si no se cumple, da un error con el nombre indicado.
 * Así cada regla tiene su propio mensaje (Validators.pattern de Angular las llamaría todas "pattern").
 * Se comprueba el texto sin los espacios de los extremos (que se quitan al enviar).
 * Un campo vacío no da este error: de eso se encarga la regla obligatorio.
 *
 * @param patron expresión regular que tiene que cumplir el texto (sin los espacios de los extremos)
 * @param error  nombre del error, por ejemplo 'soloNumeros'
 * @returns la regla para usarla en el formulario
 */
export function cumplePatron(patron: RegExp, error: string): ValidatorFn {
  return (control: AbstractControl): ValidationErrors | null => {
    const texto = String(control.value ?? '').trim();
    return texto === '' || patron.test(texto) ? null : { [error]: true };
  };
}

/**
 * Regla del formulario completo: el código postal tiene que ser de la provincia elegida
 * (13001 es de Ciudad Real, no de Albacete). Solo se comprueba si los dos datos ya son válidos.
 *
 * @param formulario el formulario completo (necesita sus campos codigoPostal y provincia)
 * @returns el error 'codigoPostalDeOtraProvincia' o null si coinciden
 */
export const codigoPostalDeLaProvincia: ValidatorFn = (formulario: AbstractControl): ValidationErrors | null => {
  const codigoPostal = String(formulario.get('codigoPostal')?.value ?? '').trim();
  const provincia = String(formulario.get('provincia')?.value ?? '');
  const codigo = codigoDeProvincia(provincia);
  if (!PATRON_CODIGO_POSTAL.test(codigoPostal) || codigo === null) {
    return null;
  }
  return codigoPostal.startsWith(codigo) ? null : { codigoPostalDeOtraProvincia: true };
};

/** Campos del formulario. */
export type CampoDireccion = 'calle' | 'numero' | 'pisoPuerta' | 'codigoPostal' | 'ciudad' | 'provincia';

/**
 * Mensaje de cada error de cada campo, en el orden en que se comprueban: si un campo tiene varios
 * errores, se enseña el primero de su lista. Son cortos y con un ejemplo de cómo se escribe bien el dato
 * (la lista completa de lo que admite cada campo está en la explicación de la HU-05).
 */
export const MENSAJES: Record<CampoDireccion, Record<string, string>> = {
  calle: {
    required: 'Escribe la calle.',
    maxlength: `La calle no puede pasar de ${CALLE_MAXIMA} caracteres.`,
    formatoCalle: 'Calle no válida. Ej.: Calle Toledo',
  },
  numero: {
    required: 'Escribe el número o «s/n».',
    maxlength: `El número no puede pasar de ${NUMERO_MAXIMO} caracteres.`,
    formatoNumero: 'Número no válido. Ej.: 12, 12B o s/n',
  },
  pisoPuerta: {
    maxlength: `El piso o puerta no puede pasar de ${PISO_MAXIMO} caracteres.`,
    formatoPiso: 'Piso no válido. Ej.: 3º B',
  },
  codigoPostal: {
    required: 'Escribe el código postal.',
    soloNumeros: 'Solo números.',
    formatoCodigoPostal: 'Código postal español no válido. Ej.: 13001',
  },
  ciudad: {
    required: 'Escribe la ciudad.',
    maxlength: `La ciudad no puede pasar de ${LUGAR_MAXIMO} caracteres.`,
    formatoCiudad: 'Ciudad no válida: solo letras. Ej.: Ciudad Real',
  },
  provincia: {
    required: 'Elige la provincia.',
  },
};

/**
 * Mensaje para un código postal que no es de la provincia elegida, con la pista de por qué número empiezan.
 *
 * @param provincia nombre de la provincia elegida
 * @returns por ejemplo "No es de Albacete (sus códigos empiezan por 02)."
 */
export function mensajeOtraProvincia(provincia: string): string {
  const codigo = codigoDeProvincia(provincia);
  return `No es de ${provincia} (sus códigos empiezan por ${codigo}).`;
}
