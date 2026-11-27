import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { CategoriaMetodoPago, DatosMetodoPago, MetodoPago, TipoMetodoPago } from '../../types/metodo-pago';
import { URL_API } from '../comunes/api.config';

// Dirección del endpoint del backend (https://localhost:8081/api/metodos-pago). Se exporta para usarla en las pruebas.
export const URL_METODOS_PAGO = `${URL_API}/metodos-pago`;

/** HU-11: métodos de pago que ofrece la plataforma (https://localhost:8081/api/metodos-pago/tipos). */
export const URL_TIPOS_METODO_PAGO = `${URL_METODOS_PAGO}/tipos`;

/** Dirección del servidor sin "/api" (https://localhost:8081): las imágenes cuelgan de /imagenes, no de /api. */
export const URL_SERVIDOR = URL_API.replace(/\/api$/, '');

/**
 * Icono (de Material Symbols) que sustituye al logo de cada familia mientras su imagen no esté disponible.
 * Lo usan la lista (HU-10) y el formulario (HU-11), para que los dos enseñen el mismo icono.
 */
const ICONO_POR_CATEGORIA: Record<CategoriaMetodoPago, string> = {
  TARJETA: 'credit_card',
  BIZUM: 'smartphone',
  CARTERA_DIGITAL: 'account_balance_wallet',
  CUENTA_BANCARIA: 'account_balance',
};
/** Icono de un método cuyo tipo ya no existe en la plataforma. */
const ICONO_GENERICO = 'payments';

/**
 * Llamadas a la API de métodos de pago del cliente (HU-10 consultar, HU-11 añadir, HU-13 modificar y
 * HU-14 eliminar).
 * Como en DireccionService, el backend sabe qué cliente es por el token de su sesión,
 * así que nunca se envía el id del usuario.
 */
@Injectable({ providedIn: 'root' })
export class MetodoPagoService {
  private readonly http = inject(HttpClient);

  /**
   * HU-10: pide los métodos de pago guardados por el cliente que ha iniciado sesión.
   *
   * @returns sus métodos, del más reciente al más antiguo (vacía si no tiene ninguno)
   */
  listarMisMetodosPago(): Observable<MetodoPago[]> {
    return this.http.get<MetodoPago[]>(URL_METODOS_PAGO);
  }

  /**
   * HU-11: pide los métodos de pago que ofrece la plataforma, para el desplegable del formulario.
   *
   * @returns los tipos que se pueden elegir, ya en su orden (Visa, Mastercard, Bizum…)
   */
  listarTiposDisponibles(): Observable<TipoMetodoPago[]> {
    return this.http.get<TipoMetodoPago[]>(URL_TIPOS_METODO_PAGO);
  }

  /**
   * HU-11: guarda un método de pago nuevo en la cuenta del cliente que ha iniciado sesión.
   * El backend responde 201 con el método guardado (con su id y los datos ya ocultos, igual que en la lista)
   * o 400 con el motivo si falta algún dato o el tipo no se ofrece.
   *
   * @param datos código del tipo elegido y los datos de su familia, ya limpios
   * @returns el método guardado
   */
  crearMetodoPago(datos: DatosMetodoPago): Observable<MetodoPago> {
    return this.http.post<MetodoPago>(URL_METODOS_PAGO, datos);
  }

  /**
   * HU-13: cambia los datos de un método de pago del cliente que ha iniciado sesión.
   * Los datos sensibles que se dejan vacíos (número, teléfono, correo, IBAN) se mantienen como estaban.
   * El backend responde 200 con el método ya oculto, 400 con el motivo si algún dato no vale o 404 si no es suyo.
   *
   * @param id    id del método de pago
   * @param datos código de su tipo (no se puede cambiar) y los datos de su familia, ya limpios
   * @returns el método modificado
   */
  modificarMetodoPago(id: string, datos: DatosMetodoPago): Observable<MetodoPago> {
    return this.http.put<MetodoPago>(`${URL_METODOS_PAGO}/${encodeURIComponent(id)}`, datos);
  }

  /**
   * HU-14: elimina un método de pago del cliente que ha iniciado sesión.
   * El backend responde 204 (sin contenido) o 404 si no es suyo. Deja de aparecer también al pagar una compra.
   *
   * @param id id del método de pago
   * @returns termina cuando el backend lo ha borrado
   */
  eliminarMetodoPago(id: string): Observable<void> {
    return this.http.delete<void>(`${URL_METODOS_PAGO}/${encodeURIComponent(id)}`);
  }
}

/**
 * Convierte la ruta del logo que guarda la base de datos en una dirección completa para la etiqueta img.
 *
 * @param logo ruta en el backend ("/imagenes/metodos-pago/visa.svg") o dirección completa
 * @returns la dirección de la imagen ("https://localhost:8081/imagenes/metodos-pago/visa.svg")
 */
export function urlDelLogo(logo: string): string {
  return logo.startsWith('http') ? logo : `${URL_SERVIDOR}${logo}`;
}

/**
 * Icono genérico de una familia, para enseñarlo cuando su logo no está disponible.
 *
 * @param categoria familia del método (null si su tipo ya no existe en la plataforma)
 * @returns nombre del icono de Material Symbols ("credit_card", "smartphone"…)
 */
export function iconoDeCategoria(categoria: CategoriaMetodoPago | null): string {
  return categoria ? ICONO_POR_CATEGORIA[categoria] : ICONO_GENERICO;
}
