import { AbstractControl, ValidationErrors, ValidatorFn } from '@angular/forms';

const DESCUENTO_MAXIMO = 100;

// El descuento Premium se acumula al estándar, así que solo se exige que la suma no pase del 100 %
export const descuentosNoSuperanElMaximo: ValidatorFn = (formulario: AbstractControl): ValidationErrors | null => {
  const descuento = Number(formulario.get('descuento')?.value ?? 0);
  const descuentoPremium = Number(formulario.get('descuentoPremium')?.value ?? 0);

  return descuento + descuentoPremium > DESCUENTO_MAXIMO ? { descuentosExcesivos: true } : null;
};