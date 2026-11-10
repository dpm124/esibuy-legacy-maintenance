import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, computed, inject, input, output, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { DireccionService } from '../../services/identidad/direccion.service';
import { DatosDireccion, Direccion } from '../../types/direccion';
import { VentanaModalComponent } from '../../components/ventana-modal/ventana-modal.component';
import { PATRON_CODIGO_POSTAL, PROVINCIAS, provinciaDelCodigoPostal } from './provincias';
import {
  CALLE_MAXIMA,
  CampoDireccion,
  LUGAR_MAXIMO,
  MENSAJES,
  NUMERO_MAXIMO,
  PATRON_CALLE,
  PATRON_CIUDAD,
  PATRON_NUMERO,
  PATRON_PISO,
  PATRON_SOLO_NUMEROS,
  PISO_MAXIMO,
  codigoPostalDeLaProvincia,
  cumplePatron,
  mensajeOtraProvincia,
  obligatorio,
} from './reglas-direccion';

/** Error del formulario completo que se enseña debajo del código postal. */
const ERROR_OTRA_PROVINCIA = 'codigoPostalDeOtraProvincia';

/**
 * HU-05: formulario "Añadir dirección" dentro de una ventana emergente (app-ventana-modal),
 * igual que "Crear producto" del vendedor.
 * HU-08: el mismo formulario sirve para "Modificar dirección": si recibe una dirección (entrada "direccion"),
 * se abre con sus datos ya escritos y al guardar la modifica en vez de crear otra.
 *
 * Es un componente aparte (en components/) para poder abrirlo desde cualquier página:
 * "Mis direcciones" y, cuando se junte con la compra, también desde "Finalizar compra".
 * Quien lo use solo tiene que escuchar sus avisos (outputs):
 *  - direccionCreada: la dirección nueva ya está guardada (trae la dirección con su id).
 *  - direccionModificada: la dirección ya está modificada (HU-08).
 *  - cerrar: el cliente ha cancelado o cerrado la ventana.
 *
 * Las reglas de cada campo están en reglas-direccion.ts. Mientras haya alguna sin cumplir,
 * "Guardar dirección" no envía nada al servidor.
 */
@Component({
  selector: 'app-formulario-direccion',
  imports: [ReactiveFormsModule, VentanaModalComponent],
  templateUrl: './formulario-direccion.component.html',
  styleUrl: './formulario-direccion.component.scss',
})
export class FormularioDireccionComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly direccionService = inject(DireccionService);

  /** HU-08: dirección que se modifica; null (lo normal) para añadir una nueva. */
  readonly direccion = input<Direccion | null>(null);
  /** Aviso a la página: la dirección se ha guardado (lleva la dirección creada). */
  readonly direccionCreada = output<Direccion>();
  /** HU-08: aviso a la página: la dirección se ha modificado (lleva la dirección con sus datos nuevos). */
  readonly direccionModificada = output<Direccion>();
  /** Aviso a la página: hay que cerrar la ventana sin guardar. */
  readonly cerrar = output<void>();

  /** HU-08: true si la ventana es "Modificar dirección" (ha recibido una dirección). */
  protected readonly modificando = computed(() => this.direccion() !== null);
  /** Título de la ventana según lo que se hace. */
  protected readonly titulo = computed(() => (this.modificando() ? 'Modificar dirección' : 'Añadir dirección'));

  protected readonly provincias = PROVINCIAS;
  protected readonly limites = { calle: CALLE_MAXIMA, numero: NUMERO_MAXIMO, piso: PISO_MAXIMO, lugar: LUGAR_MAXIMO };
  /** true mientras se espera la respuesta del servidor (el botón se desactiva y dice "Guardando…"). */
  protected readonly guardando = signal(false);
  /** true en cuanto se pulsa "Guardar": a partir de ahí se enseñan los errores de todos los campos. */
  protected readonly enviado = signal(false);
  /** Error devuelto por el servidor ('' = ninguno). */
  protected readonly mensajeError = signal('');

  /**
   * Los campos del formulario y sus reglas. Cada regla tiene su nombre de error, que es el que
   * elige el mensaje en MENSAJES (reglas-direccion.ts). nonNullable: al vaciar un campo vuelve a ''.
   * La regla del formulario completo (codigoPostalDeLaProvincia) compara el código postal con la provincia.
   */
  protected readonly formulario = this.fb.nonNullable.group(
    {
      calle: ['', [obligatorio, Validators.maxLength(CALLE_MAXIMA), cumplePatron(PATRON_CALLE, 'formatoCalle')]],
      numero: ['', [obligatorio, Validators.maxLength(NUMERO_MAXIMO), cumplePatron(PATRON_NUMERO, 'formatoNumero')]],
      pisoPuerta: ['', [Validators.maxLength(PISO_MAXIMO), cumplePatron(PATRON_PISO, 'formatoPiso')]],
      codigoPostal: [
        '',
        [
          obligatorio,
          cumplePatron(PATRON_SOLO_NUMEROS, 'soloNumeros'),
          cumplePatron(PATRON_CODIGO_POSTAL, 'formatoCodigoPostal'),
        ],
      ],
      ciudad: ['', [obligatorio, Validators.maxLength(LUGAR_MAXIMO), cumplePatron(PATRON_CIUDAD, 'formatoCiudad')]],
      provincia: ['', [obligatorio]],
    },
    { validators: codigoPostalDeLaProvincia },
  );

  /**
   * HU-08: al abrir "Modificar dirección", el formulario empieza con los datos que tiene la dirección,
   * para que el cliente solo cambie lo que quiera. (Las entradas ya tienen su valor cuando Angular llama a ngOnInit.)
   */
  ngOnInit(): void {
    const direccion = this.direccion();
    if (direccion) {
      this.formulario.setValue({
        calle: direccion.calle,
        numero: direccion.numero,
        pisoPuerta: direccion.pisoPuerta ?? '',
        codigoPostal: direccion.codigoPostal,
        ciudad: direccion.ciudad,
        provincia: direccion.provincia,
      });
    }
  }

  /**
   * Indica si hay que enseñar el error de un campo: solo si tiene alguno y el cliente ya ha escrito en él,
   * ha pasado por él o ha intentado guardar. Así no salen errores en rojo nada más abrir la ventana, pero un
   * dato mal escrito (por ejemplo, una letra en el código postal) se avisa mientras se escribe.
   *
   * @param campo nombre del campo
   * @returns true si hay que mostrar su mensaje de error
   */
  protected campoInvalido(campo: CampoDireccion): boolean {
    const control = this.formulario.controls[campo];
    const tieneError = control.invalid || (campo === 'codigoPostal' && this.formulario.hasError(ERROR_OTRA_PROVINCIA));
    return tieneError && (control.dirty || control.touched || this.enviado());
  }

  /**
   * Texto del error de un campo: el del primer error de su lista en MENSAJES.
   * El código postal de otra provincia es un error del formulario completo y se explica aparte.
   *
   * @param campo nombre del campo
   * @returns el mensaje que se enseña debajo del campo ('' si no tiene errores)
   */
  protected mensajeDe(campo: CampoDireccion): string {
    const errores = this.formulario.controls[campo].errors;
    if (errores) {
      const primero = Object.keys(MENSAJES[campo]).find((error) => errores[error]);
      return primero ? MENSAJES[campo][primero] : '';
    }
    if (campo === 'codigoPostal' && this.formulario.hasError(ERROR_OTRA_PROVINCIA)) {
      return mensajeOtraProvincia(this.formulario.controls.provincia.value);
    }
    return '';
  }

  /**
   * Al escribir el código postal, elige sola la provincia que le corresponde (13001 → Ciudad Real).
   * El cliente puede cambiarla después en el desplegable si lo necesita.
   *
   * @param codigoPostal texto que hay en el campo en este momento
   */
  protected rellenarProvincia(codigoPostal: string): void {
    const provincia = provinciaDelCodigoPostal(codigoPostal);
    if (provincia) {
      this.formulario.controls.provincia.setValue(provincia);
    }
  }

  /**
   * Botón "Guardar dirección" (o "Guardar cambios" al modificar): comprueba el formulario y, si está bien,
   * envía la dirección al backend: POST si es nueva (HU-05) o PUT si se está modificando (HU-08).
   * Si va bien avisa a la página con direccionCreada o direccionModificada; si no, enseña el motivo dentro
   * de la ventana sin borrar lo que el cliente ha escrito (por ejemplo, el 409 de una dirección que está
   * en un pedido pagado sin finalizar).
   */
  protected guardar(): void {
    this.enviado.set(true);
    this.mensajeError.set('');
    if (this.formulario.invalid) {
      this.formulario.markAllAsTouched();
      return;
    }

    this.guardando.set(true);
    const enEdicion = this.direccion();
    const peticion = enEdicion
      ? this.direccionService.modificarDireccion(enEdicion.id, this.datosLimpios())
      : this.direccionService.crearDireccion(this.datosLimpios());
    peticion.subscribe({
      next: (direccion) => {
        this.guardando.set(false);
        if (enEdicion) {
          this.direccionModificada.emit(direccion);
        } else {
          this.direccionCreada.emit(direccion);
        }
      },
      error: (respuesta: HttpErrorResponse) => {
        this.guardando.set(false);
        this.mensajeError.set(obtenerMensajeError(respuesta));
      },
    });
  }

  /**
   * Prepara los datos que se envían, escritos siempre igual (el backend hace lo mismo):
   * sin espacios en los extremos ni repetidos, la letra del número en mayúscula ("12b" → "12B"),
   * "s/n" en minúsculas y el piso a null si está vacío.
   *
   * @returns los datos para POST /api/direcciones (añadir) o PUT /api/direcciones/{id} (modificar)
   */
  private datosLimpios(): DatosDireccion {
    const valores = this.formulario.getRawValue();
    const numero = limpiar(valores.numero);
    return {
      calle: limpiar(valores.calle),
      numero: /^s\/n$/i.test(numero) ? 's/n' : numero.toUpperCase(),
      pisoPuerta: limpiar(valores.pisoPuerta) || null,
      codigoPostal: limpiar(valores.codigoPostal),
      ciudad: limpiar(valores.ciudad),
      provincia: valores.provincia,
    };
  }
}

/**
 * Quita los espacios de los extremos y deja un solo espacio entre palabras ("Calle  Toledo" → "Calle Toledo").
 *
 * @param texto texto escrito por el cliente
 * @returns el texto ordenado
 */
function limpiar(texto: string): string {
  return texto.trim().replaceAll(/\s+/g, ' ');
}

/**
 * Traduce el error de la API a un mensaje para el cliente.
 *
 * @param respuesta error HTTP recibido
 * @returns el texto que se muestra dentro de la ventana
 */
function obtenerMensajeError(respuesta: HttpErrorResponse): string {
  if (respuesta.status === 0) {
    return 'No se ha podido conectar con el servidor. Inténtalo de nuevo más tarde.';
  }
  if (respuesta.status === 403) {
    return 'Solo los clientes pueden guardar direcciones de envío.';
  }
  // 400, 404 y 409: el backend explica el motivo (un dato no válido, que ya no existe o que está en un pedido)
  return respuesta.error?.mensaje ?? 'No se ha podido guardar la dirección. Revisa los datos e inténtalo de nuevo.';
}
