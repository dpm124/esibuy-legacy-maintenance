/** Familia de un método de pago: decide qué datos tiene y qué icono se usa si falta su logo. */
export type CategoriaMetodoPago = 'TARJETA' | 'BIZUM' | 'CARTERA_DIGITAL' | 'CUENTA_BANCARIA';

/**
 * Método de pago guardado por el cliente, tal y como lo envía GET /api/metodos-pago (HU-10).
 * Mismos campos que MetodoPagoRespuesta.java del backend.
 *
 * Los datos sensibles nunca llegan aquí: "detalle" ya viene oculto desde el backend
 * ("•••• 4242", "••• ••• 678", "l•••@example.com", "ES•• •••• 1332").
 */
export interface MetodoPago {
  /** Id del método (lo usan modificar y eliminar, HU-13 y HU-14). */
  id: string;
  /** Código del tipo, por ejemplo "VISA". */
  codigoTipo: string;
  /** Nombre del tipo, por ejemplo "Visa". */
  tipo: string;
  /** null si el tipo ya no existe en la plataforma. */
  categoria: CategoriaMetodoPago | null;
  /** Ruta de la imagen del tipo en el backend ("/imagenes/metodos-pago/visa.svg"); null si no tiene. */
  logo: string | null;
  /** Titular de la tarjeta o de la cuenta (null en Bizum y en las carteras digitales). */
  titular: string | null;
  /** Dato que identifica el método, ya oculto. */
  detalle: string | null;
  /** Caducidad de la tarjeta ("12/28"); null si no es tarjeta. */
  caducidad: string | null;
}

/**
 * HU-11: método de pago que ofrece la plataforma, tal y como lo envía GET /api/metodos-pago/tipos.
 * Mismos campos que TipoMetodoPagoRespuesta.java del backend. Son las opciones del desplegable del formulario.
 */
export interface TipoMetodoPago {
  /** Código fijo del tipo ("VISA"): es lo que se envía al guardar. */
  codigo: string;
  /** Nombre que ve el cliente ("Visa"). */
  nombre: string;
  /** Familia del tipo: decide qué campos enseña el formulario. */
  categoria: CategoriaMetodoPago;
  /** Ruta de su imagen en el backend ("/imagenes/metodos-pago/visa.svg"). */
  logo: string;
}

/**
 * HU-11: datos que se pueden escribir en el formulario. Cada familia usa solo los suyos.
 * El CVC se envía para comprobarlo, pero el backend no lo guarda nunca.
 */
export type CampoMetodoPago = 'titular' | 'numeroTarjeta' | 'caducidad' | 'cvc' | 'telefono' | 'correo' | 'iban';

/**
 * HU-11: lo que se envía en POST /api/metodos-pago: el código del tipo elegido y solo los datos de su familia
 * (por ejemplo, de un Bizum solo el teléfono). Mismos nombres que MetodoPagoPeticion.java del backend.
 */
export type DatosMetodoPago = { codigoTipo: string } & Partial<Record<CampoMetodoPago, string>>;
