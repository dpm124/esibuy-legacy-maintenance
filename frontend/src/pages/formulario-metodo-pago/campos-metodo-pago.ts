import { AbstractControl, ValidationErrors, ValidatorFn } from '@angular/forms';
import { CampoMetodoPago, CategoriaMetodoPago } from '../../types/metodo-pago';

/*
 * HU-11: qué datos pide el formulario "Añadir método de pago" según la familia del tipo elegido en el desplegable,
 * qué formato tiene que tener cada uno y cómo se escribe mientras se teclea.
 * Es la misma lista y las mismas reglas que usa el backend (MetodoPagoPeticion.java y MetodoPagoService.java):
 *  - TARJETA (Visa, Mastercard): titular, número (16 cifras), caducidad (MM/AA, sin caducar) y CVC (3 cifras).
 *    Una Visa empieza por 4 y una Mastercard por 5 o 2.
 *  - BIZUM: teléfono (móvil español de 9 cifras, empieza por 6 o 7).
 *  - CARTERA_DIGITAL (PayPal, Google Pay): correo.
 *  - CUENTA_BANCARIA: titular e IBAN (español: ES y 22 cifras).
 *
 * Además de avisar con un mensaje, las cajas solo dejan escribir lo que vale (FORMATEADORES): en el número de la
 * tarjeta solo entran cifras y se separan solas de 4 en 4, en la caducidad se pone sola la barra, etc.
 *
 * Para añadir otra marca de una familia que ya existe (otra tarjeta, otra cartera) basta con añadirla a la
 * colección "tiposMetodoPago": el formulario ya sabe qué campos enseñar.
 */

/** Letras, también con tilde, diéresis, ñ o ç (rango Latin-1 sin los signos × y ÷). */
const LETRAS = 'A-Za-zÀ-ÖØ-öø-ÿ';

// Mismos patrones que MetodoPagoPeticion.java (allí también admiten el texto vacío; aquí de eso se encarga obligatorio)
/** Titular: empieza por letra, al menos 2 letras; solo letras, espacios y . ' ’ - */
export const PATRON_TITULAR = new RegExp(`^(?=(?:[^${LETRAS}]*[${LETRAS}]){2})[${LETRAS}][${LETRAS} .'’-]*$`);
/** Número de tarjeta: 16 cifras, con o sin un espacio cada 4 */
export const PATRON_NUMERO_TARJETA = /^(?:\d{4} ?){3}\d{4}$/;
/** Caducidad: MM/AA con el mes de 01 a 12 */
export const PATRON_CADUCIDAD = /^(?:0[1-9]|1[0-2])\/\d{2}$/;
/** CVC: 3 cifras */
export const PATRON_CVC = /^\d{3}$/;
/** Teléfono: móvil español de 9 cifras que empieza por 6 o 7, con o sin espacios */
export const PATRON_TELEFONO = /^[67]\d{2} ?\d{3} ?\d{3}$/;
/** Correo: algo, una arroba, algo, un punto y al menos 2 letras de dominio; sin espacios */
export const PATRON_CORREO = /^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/;
/** IBAN español: ES, 2 cifras de control y 20 cifras más, con o sin un espacio cada 4 */
export const PATRON_IBAN = /^ES\d{2}(?: ?\d{4}){5}$/;

/** Tamaño máximo de cada caja, contando los espacios que se ponen solos (el número de la tarjeta: 16 + 3). */
export const MAXIMOS: Record<CampoMetodoPago, number> = {
  titular: 100,
  numeroTarjeta: 19,
  caducidad: 5,
  cvc: 3,
  telefono: 11,
  correo: 150,
  iban: 29,
};

/** Todos los datos que puede tener el formulario, en el orden en que aparecen. */
export const CAMPOS: readonly CampoMetodoPago[] = [
  'titular',
  'numeroTarjeta',
  'caducidad',
  'cvc',
  'telefono',
  'correo',
  'iban',
];

/**
 * HU-13: datos que nunca se enseñan completos (el backend los manda ocultos), así que al modificar un método
 * empiezan vacíos y se pueden dejar así para mantener el que había. El CVC tampoco se guarda nunca: al modificar
 * solo se pide si se escribe un número de tarjeta nuevo. El titular y la caducidad sí se enseñan y siguen siendo
 * obligatorios.
 */
export const OPCIONALES_AL_MODIFICAR: ReadonlySet<CampoMetodoPago> = new Set<CampoMetodoPago>([
  'numeroTarjeta',
  'cvc',
  'telefono',
  'correo',
  'iban',
]);

/**
 * Regla "obligatorio" que, a diferencia de Validators.required de Angular, tampoco acepta un campo relleno solo
 * con espacios. Da el error 'required', igual que la de Angular.
 *
 * Es la misma idea que la regla de "Añadir dirección" (reglas-direccion.ts), pero está aquí para que este
 * formulario no dependa de los archivos de otra HU (y sus pruebas no se carguen junto a las de "Añadir dirección").
 *
 * @param control campo del formulario
 * @returns el error 'required' o null si tiene algo escrito
 */
export const obligatorio: ValidatorFn = (control: AbstractControl): ValidationErrors | null =>
  String(control.value ?? '').trim() === '' ? { required: true } : null;

/**
 * Crea una regla que comprueba un patrón y, si no se cumple, da el error 'formato'.
 * Un campo vacío no da este error: de eso se encarga obligatorio.
 *
 * @param patron expresión regular que tiene que cumplir el texto (sin los espacios de los extremos)
 * @returns la regla para usarla en el formulario
 */
export function cumplePatron(patron: RegExp): ValidatorFn {
  return (control: AbstractControl): ValidationErrors | null => {
    const texto = String(control.value ?? '').trim();
    return texto === '' || patron.test(texto) ? null : { formato: true };
  };
}

/**
 * Regla de la caducidad: la tarjeta vale hasta el último día de su mes (08/30 vale hasta el 31 de agosto de 2030).
 * Solo se comprueba si ya tiene el formato MM/AA.
 *
 * @param control campo de la caducidad
 * @returns el error 'caducada' o null si todavía vale
 */
export const noCaducada: ValidatorFn = (control: AbstractControl): ValidationErrors | null => {
  const texto = String(control.value ?? '').trim();
  if (!PATRON_CADUCIDAD.test(texto)) {
    return null;
  }
  const hoy = new Date();
  const mes = Number(texto.slice(0, 2));
  const anio = 2000 + Number(texto.slice(3));
  return anio * 12 + mes < hoy.getFullYear() * 12 + hoy.getMonth() + 1 ? { caducada: true } : null;
};

/** Con qué cifra empieza el número de cada marca de tarjeta (las demás marcas solo necesitan 16 cifras). */
const MARCAS: Record<string, { primerasCifras: string; mensaje: string }> = {
  VISA: { primerasCifras: '4', mensaje: 'Una tarjeta Visa empieza por 4' },
  MASTERCARD: { primerasCifras: '25', mensaje: 'Una tarjeta Mastercard empieza por 5 o 2' },
};

/**
 * Crea la regla "el número es de su marca" (Visa por 4; Mastercard por 5 o 2).
 * Depende del tipo elegido en el desplegable, así que lo pide cada vez que se comprueba.
 * Solo se comprueba si el número ya tiene sus 16 cifras.
 *
 * @param codigoTipo función que devuelve el código del tipo elegido ("VISA"…)
 * @returns la regla; su error 'marca' lleva el mensaje que hay que enseñar
 */
export function deSuMarca(codigoTipo: () => string | undefined): ValidatorFn {
  return (control: AbstractControl): ValidationErrors | null => {
    const texto = String(control.value ?? '').trim();
    const marca = MARCAS[codigoTipo() ?? ''];
    if (!marca || !PATRON_NUMERO_TARJETA.test(texto)) {
      return null;
    }
    return marca.primerasCifras.includes(texto.charAt(0)) ? null : { marca: marca.mensaje };
  };
}

/** Reglas de formato de cada dato (además de obligatorio y del tamaño máximo). */
export const REGLAS: Record<CampoMetodoPago, ValidatorFn[]> = {
  titular: [cumplePatron(PATRON_TITULAR)],
  numeroTarjeta: [cumplePatron(PATRON_NUMERO_TARJETA)],
  caducidad: [cumplePatron(PATRON_CADUCIDAD), noCaducada],
  cvc: [cumplePatron(PATRON_CVC)],
  telefono: [cumplePatron(PATRON_TELEFONO)],
  correo: [cumplePatron(PATRON_CORREO)],
  iban: [cumplePatron(PATRON_IBAN)],
};

/**
 * Deja solo las cifras de un texto y como mucho las que se indiquen.
 *
 * @param texto  lo que hay escrito
 * @param maximo cuántas cifras se dejan
 * @returns las cifras
 */
function cifras(texto: string, maximo: number): string {
  return texto.replaceAll(/\D/g, '').slice(0, maximo);
}

/**
 * Separa un texto en grupos del mismo tamaño con un espacio entre ellos ("4242424242424242" → "4242 4242 4242 4242").
 *
 * @param texto  texto sin espacios
 * @param tamano cuántos caracteres lleva cada grupo
 * @returns el texto agrupado
 */
function agrupar(texto: string, tamano: number): string {
  const grupos: string[] = [];
  for (let posicion = 0; posicion < texto.length; posicion += tamano) {
    grupos.push(texto.slice(posicion, posicion + tamano));
  }
  return grupos.join(' ');
}

/**
 * Cómo se escribe cada dato mientras se teclea: quitan lo que no vale y ponen solos los espacios y la barra.
 * Así el cliente casi no puede escribir un dato con otra estructura.
 */
export const FORMATEADORES: Record<CampoMetodoPago, (texto: string) => string> = {
  // Solo letras, espacios y . ' ’ -
  titular: (texto) => texto.replaceAll(new RegExp(`[^${LETRAS} .'’-]`, 'g'), ''),
  // Solo cifras (16), de 4 en 4
  numeroTarjeta: (texto) => agrupar(cifras(texto, 16), 4),
  // Solo cifras (4), con la barra después del mes: "0830" → "08/30"
  caducidad: (texto) => {
    const numeros = cifras(texto, 4);
    return numeros.length > 2 ? `${numeros.slice(0, 2)}/${numeros.slice(2)}` : numeros;
  },
  // Solo cifras (3)
  cvc: (texto) => cifras(texto, 3),
  // Solo cifras (9), de 3 en 3: "612 345 678"
  telefono: (texto) => agrupar(cifras(texto, 9), 3),
  // Sin espacios
  correo: (texto) => texto.replaceAll(/\s/g, ''),
  // En mayúsculas, solo letras y cifras (24), de 4 en 4: "ES91 2100 …"
  iban: (texto) => agrupar(texto.toUpperCase().replaceAll(/[^A-Z0-9]/g, '').slice(0, 24), 4),
};

/** Cómo se pinta un dato del formulario y qué mensaje da cada uno de sus errores. */
export interface DefinicionCampo {
  /** Nombre del dato: el del control del formulario y el del JSON que se envía al backend. */
  campo: CampoMetodoPago;
  /** Texto de la etiqueta. "{tipo}" se cambia por el nombre del tipo elegido ("Correo de tu cuenta de PayPal"). */
  etiqueta: string;
  /** Ejemplo gris que se ve dentro de la caja vacía. */
  placeholder: string;
  /** Tipo de caja: en el móvil saca el teclado adecuado (números para el teléfono, @ para el correo). */
  tipo: 'text' | 'tel' | 'email';
  /** Teclado del móvil para las cajas de texto (numérico para el número de la tarjeta). */
  teclado: 'text' | 'numeric' | 'tel' | 'email';
  /** Pista para el autorrelleno del navegador (por ejemplo, "cc-number" = número de tarjeta). */
  autocompletar: string;
  /** Mensaje de cada error, en el orden en que se comprueban (se enseña el primero que tenga el campo). */
  mensajes: Record<string, string>;
  /** Nota de ayuda debajo de la caja ('' = sin nota). También admite "{tipo}". */
  ayuda: string;
  /** Ancho en la rejilla de 2 columnas: 'completo' (las 2) o 'mitad' (1). En el móvil, todos completos. */
  ancho: 'completo' | 'mitad';
}

/** El titular es igual en las tarjetas y en las cuentas; solo cambian la etiqueta, el ejemplo y el autorrelleno. */
const TITULAR = {
  campo: 'titular',
  tipo: 'text',
  teclado: 'text',
  mensajes: { required: 'Escribe el titular.', formato: 'Titular no válido: solo letras. Ej.: Laura García' },
  ayuda: '',
  ancho: 'completo',
} as const;

/** Los datos que pide cada familia, en el orden en que salen en el formulario. */
export const CAMPOS_POR_CATEGORIA: Record<CategoriaMetodoPago, readonly DefinicionCampo[]> = {
  TARJETA: [
    { ...TITULAR, etiqueta: 'Titular de la tarjeta', placeholder: 'Como aparece en la tarjeta', autocompletar: 'cc-name' },
    {
      campo: 'numeroTarjeta',
      etiqueta: 'Número de la tarjeta',
      placeholder: '0000 0000 0000 0000',
      tipo: 'text',
      teclado: 'numeric',
      autocompletar: 'cc-number',
      mensajes: {
        required: 'Escribe el número de la tarjeta.',
        formato: 'Número de tarjeta no válido: 16 cifras',
        // El mensaje de 'marca' lo trae el propio error ("Una tarjeta Visa empieza por 4")
      },
      ayuda: '',
      ancho: 'completo',
    },
    {
      campo: 'caducidad',
      etiqueta: 'Caducidad',
      placeholder: 'MM/AA',
      tipo: 'text',
      teclado: 'numeric',
      autocompletar: 'cc-exp',
      mensajes: {
        required: 'Escribe la caducidad.',
        formato: 'Caducidad no válida. Ej.: 08/30',
        caducada: 'La tarjeta está caducada',
      },
      ayuda: '',
      ancho: 'mitad',
    },
    {
      campo: 'cvc',
      etiqueta: 'CVC',
      placeholder: '123',
      tipo: 'text',
      teclado: 'numeric',
      autocompletar: 'cc-csc',
      mensajes: { required: 'Escribe el CVC.', formato: 'CVC no válido: 3 cifras' },
      ayuda: 'Las 3 cifras del dorso de la tarjeta.',
      ancho: 'mitad',
    },
  ],
  BIZUM: [
    {
      campo: 'telefono',
      etiqueta: 'Teléfono de Bizum',
      placeholder: '612 345 678',
      tipo: 'tel',
      teclado: 'tel',
      autocompletar: 'tel-national',
      mensajes: { required: 'Escribe el teléfono.', formato: 'Móvil no válido. Ej.: 612 345 678' },
      ayuda: 'El número de móvil con el que usas Bizum.',
      ancho: 'completo',
    },
  ],
  CARTERA_DIGITAL: [
    {
      campo: 'correo',
      etiqueta: 'Correo de tu cuenta de {tipo}',
      placeholder: 'nombre@correo.com',
      tipo: 'email',
      teclado: 'email',
      autocompletar: 'email',
      mensajes: { required: 'Escribe el correo.', formato: 'Correo no válido. Ej.: nombre@correo.com' },
      ayuda: 'El correo con el que entras en {tipo}.',
      ancho: 'completo',
    },
  ],
  CUENTA_BANCARIA: [
    { ...TITULAR, etiqueta: 'Titular de la cuenta', placeholder: 'Nombre y apellidos', autocompletar: 'name' },
    {
      campo: 'iban',
      etiqueta: 'IBAN',
      placeholder: 'ES00 0000 0000 0000 0000 0000',
      tipo: 'text',
      teclado: 'text',
      autocompletar: 'off',
      mensajes: { required: 'Escribe el IBAN.', formato: 'IBAN español no válido: ES y 22 cifras' },
      ayuda: '',
      ancho: 'completo',
    },
  ],
};
