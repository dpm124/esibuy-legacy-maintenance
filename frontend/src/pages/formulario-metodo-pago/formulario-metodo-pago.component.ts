import { HttpErrorResponse } from '@angular/common/http';
import {
  Component,
  ElementRef,
  Injector,
  OnInit,
  afterNextRender,
  computed,
  inject,
  input,
  output,
  signal,
  viewChild,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, FormControl, ReactiveFormsModule, ValidatorFn, Validators } from '@angular/forms';
import { MetodoPagoService, iconoDeCategoria, urlDelLogo } from '../../services/identidad/metodo-pago.service';
import { CampoMetodoPago, DatosMetodoPago, MetodoPago, TipoMetodoPago } from '../../types/metodo-pago';
import { VentanaModalComponent } from '../../components/ventana-modal/ventana-modal.component';
import {
  CAMPOS,
  CAMPOS_POR_CATEGORIA,
  DefinicionCampo,
  FORMATEADORES,
  MAXIMOS,
  OPCIONALES_AL_MODIFICAR,
  REGLAS,
  deSuMarca,
  obligatorio,
} from './campos-metodo-pago';

/** Situación de la lista de métodos disponibles: mientras llega, ya cargada o con un error. */
type EstadoTipos = 'cargando' | 'cargados' | 'error';

// Códigos HTTP que se tratan de forma especial (0 = el navegador no ha podido hablar con el servidor)
const ESTADO_SIN_CONEXION = 0;
const ESTADO_SIN_PERMISOS = 403;
const MENSAJE_SIN_CONEXION = 'No se ha podido conectar con el servidor. Inténtalo de nuevo más tarde.';
const MENSAJE_SIN_PERMISOS = 'Solo los clientes pueden guardar métodos de pago.';
const MENSAJE_TIPOS_NO_CARGADOS = 'No se han podido cargar los métodos de pago disponibles.';
const MENSAJE_NO_GUARDADO = 'No se ha podido guardar el método de pago. Revisa los datos e inténtalo de nuevo.';
const MENSAJE_TIPO_RETIRADO =
  'Este método de pago ya no se ofrece y no se puede modificar. Puedes eliminarlo y añadir otro.';

/**
 * HU-11: formulario "Añadir método de pago" dentro de una ventana emergente (app-ventana-modal),
 * igual que "Añadir dirección" (HU-05).
 *
 * Cómo funciona:
 *  1. Al abrirse pide al backend los métodos que ofrece la plataforma (GET /api/metodos-pago/tipos)
 *     y los pone en un desplegable. El cliente no se inventa métodos: solo elige uno de la lista.
 *  2. Al elegir uno, su logo aparece dentro del desplegable y debajo salen SOLO los campos de su familia
 *     (campos-metodo-pago.ts): una tarjeta pide titular, número y caducidad; Bizum, el teléfono…
 *  3. Cada caja solo deja escribir lo que vale (solo cifras en el número, la barra de la caducidad se pone
 *     sola…) y avisa si el dato no tiene su formato (16 cifras, MM/AA sin caducar, IBAN español…).
 *     Las reglas están en campos-metodo-pago.ts y son las mismas que comprueba el backend.
 *  4. "Guardar" envía el tipo y esos datos (POST /api/metodos-pago). El CVC se envía para comprobarlo,
 *     pero el backend no lo guarda.
 *
 * HU-13: el mismo formulario sirve para "Modificar método de pago". Si recibe un método (entrada "metodo"):
 *  - el desplegable sale con su tipo elegido y bloqueado (el tipo no se cambia: para otro tipo se añade otro método);
 *  - el titular y la caducidad, que se pueden enseñar, salen ya escritos;
 *  - los datos que nunca se enseñan (número, teléfono, correo, IBAN) salen vacíos y son opcionales: si se dejan
 *    vacíos se mantiene el que había. Si se cambia el número de la tarjeta, el CVC pasa a ser obligatorio;
 *  - lo que se escribe se comprueba con las mismas reglas que al añadir, y "Guardar cambios" usa
 *    PUT /api/metodos-pago/{id}.
 *
 * Es un componente aparte (en components/) para poder abrirlo desde cualquier página: "Mis métodos de pago"
 * y, cuando se junte con la compra, también desde "Finalizar compra". Quien lo use solo escucha sus avisos:
 *  - metodoPagoCreado: el método ya está guardado (trae el método con su id y los datos ocultos).
 *  - metodoPagoModificado: el método ya está modificado (HU-13).
 *  - cerrar: el cliente ha cancelado o cerrado la ventana.
 */
@Component({
  selector: 'app-formulario-metodo-pago',
  imports: [ReactiveFormsModule, VentanaModalComponent],
  templateUrl: './formulario-metodo-pago.component.html',
  styleUrl: './formulario-metodo-pago.component.scss',
})
export class FormularioMetodoPagoComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly metodoPagoService = inject(MetodoPagoService);
  private readonly injector = inject(Injector);

  /** HU-13: método que se modifica; null (lo normal) para añadir uno nuevo. */
  readonly metodo = input<MetodoPago | null>(null);
  /** Aviso a la página: el método se ha guardado (lleva el método creado, ya oculto). */
  readonly metodoPagoCreado = output<MetodoPago>();
  /** HU-13: aviso a la página: el método se ha modificado (lleva el método con sus datos nuevos, ya oculto). */
  readonly metodoPagoModificado = output<MetodoPago>();
  /** Aviso a la página: hay que cerrar la ventana sin guardar. */
  readonly cerrar = output<void>();

  /** HU-13: true si la ventana es "Modificar método de pago" (ha recibido un método). */
  protected readonly modificando = computed(() => this.metodo() !== null);
  /** Título de la ventana según lo que se hace. */
  protected readonly titulo = computed(() =>
    this.modificando() ? 'Modificar método de pago' : 'Añadir método de pago',
  );

  /** Métodos que ofrece la plataforma: las opciones del desplegable. */
  protected readonly tipos = signal<TipoMetodoPago[]>([]);
  protected readonly estadoTipos = signal<EstadoTipos>('cargando');
  protected readonly mensajeErrorTipos = signal('');
  /** Tipo elegido en el desplegable (null = todavía ninguno). */
  protected readonly tipoElegido = signal<TipoMetodoPago | null>(null);
  /** Campos que se enseñan: los de la familia del tipo elegido. computed se recalcula solo al cambiar de tipo. */
  protected readonly camposVisibles = computed(() => {
    const tipo = this.tipoElegido();
    return tipo ? CAMPOS_POR_CATEGORIA[tipo.categoria] : [];
  });
  /**
   * Primera opción del desplegable: explica qué hacer o por qué todavía no se puede elegir.
   * HU-13: al modificar un método cuyo tipo ya no se ofrece, enseña el nombre de su tipo.
   */
  protected readonly textoOpcionInicial = computed(() => {
    if (this.estadoTipos() === 'cargando') {
      return 'Cargando métodos de pago…';
    }
    const enEdicion = this.metodo();
    if (enEdicion) {
      return enEdicion.tipo;
    }
    if (this.estadoTipos() === 'error' || this.tipos().length === 0) {
      return 'No hay métodos de pago disponibles';
    }
    return 'Elige un método de pago';
  });
  /** Logos que no se han podido cargar (se guarda su ruta): en su lugar se enseña el icono de su familia. */
  protected readonly logosNoDisponibles = signal<ReadonlySet<string>>(new Set());
  /** true mientras se espera la respuesta del servidor (el botón se desactiva y dice "Guardando…"). */
  protected readonly guardando = signal(false);
  /** true en cuanto se pulsa "Guardar": a partir de ahí se enseñan los errores de todos los campos. */
  protected readonly enviado = signal(false);
  /** Error devuelto por el servidor al guardar ('' = ninguno). */
  protected readonly mensajeError = signal('');
  /**
   * El botón de guardar no se puede pulsar mientras se guarda, mientras no han llegado los métodos disponibles
   * o, al modificar, si su tipo ya no se ofrece (no hay tipo elegido).
   */
  protected readonly guardarDesactivado = computed(
    () =>
      this.guardando() || this.estadoTipos() !== 'cargados' || (this.modificando() && this.tipoElegido() === null),
  );

  /** El desplegable (#desplegable en el HTML), para llevar el foco a él cuando ya tiene opciones. */
  private readonly desplegable = viewChild<ElementRef<HTMLSelectElement>>('desplegable');
  /** HU-13: el formulario (#formularioHtml en el HTML), para llevar el foco a su primera caja al modificar. */
  private readonly formularioHtml = viewChild<ElementRef<HTMLFormElement>>('formularioHtml');

  /**
   * Todos los campos posibles y sus reglas. Empiezan desactivados: el desplegable, hasta que llegan los
   * métodos disponibles; los datos, hasta que se elige un tipo de su familia. Un campo desactivado no se
   * comprueba ni se enseña, así que las reglas solo se aplican a los datos del tipo elegido.
   * El número de la tarjeta tiene además la regla de su marca, que depende del tipo elegido.
   * HU-13: "obligatorio" depende de si se añade o se modifica (ver esObligatorio).
   */
  protected readonly formulario = this.fb.nonNullable.group({
    codigoTipo: this.fb.nonNullable.control({ value: '', disabled: true }, [obligatorio]),
    titular: this.nuevoCampo('titular'),
    numeroTarjeta: this.nuevoCampo('numeroTarjeta', deSuMarca(() => this.tipoElegido()?.codigo)),
    caducidad: this.nuevoCampo('caducidad'),
    cvc: this.nuevoCampo('cvc'),
    telefono: this.nuevoCampo('telefono'),
    correo: this.nuevoCampo('correo'),
    iban: this.nuevoCampo('iban'),
  });

  /**
   * Cada vez que cambia el tipo elegido en el desplegable, se preparan los campos de su familia.
   * HU-13: cada vez que cambia el número de la tarjeta se vuelve a comprobar el CVC, porque al modificar
   * solo es obligatorio si se escribe un número nuevo.
   * takeUntilDestroyed: deja de escuchar al cerrarse la ventana (así no quedan suscripciones vivas).
   */
  constructor() {
    this.formulario.controls.codigoTipo.valueChanges
      .pipe(takeUntilDestroyed())
      .subscribe((codigo) => this.prepararCamposDe(codigo));
    this.formulario.controls.numeroTarjeta.valueChanges
      .pipe(takeUntilDestroyed())
      .subscribe(() => this.formulario.controls.cvc.updateValueAndValidity({ emitEvent: false }));
  }

  /**
   * Angular lo llama una vez al abrir la ventana: es el momento de pedir los métodos disponibles.
   */
  ngOnInit(): void {
    this.cargarTipos();
  }

  /**
   * Pide al backend los métodos de pago que ofrece la plataforma y los pone en el desplegable.
   * También lo usa el botón "Reintentar" si la carga falla.
   */
  protected cargarTipos(): void {
    this.estadoTipos.set('cargando');
    this.mensajeErrorTipos.set('');
    this.metodoPagoService.listarTiposDisponibles().subscribe({
      next: (tipos) => {
        this.tipos.set(tipos);
        this.estadoTipos.set('cargados');
        const enEdicion = this.metodo();
        if (enEdicion) {
          this.prepararModificacion(enEdicion);
        } else if (tipos.length > 0) {
          this.formulario.controls.codigoTipo.enable({ emitEvent: false });
          // Cuando Angular ya ha pintado las opciones, el foco va al desplegable para poder seguir con el teclado
          afterNextRender(() => this.desplegable()?.nativeElement.focus(), { injector: this.injector });
        }
      },
      error: (respuesta: HttpErrorResponse) => {
        this.mensajeErrorTipos.set(mensajeDeError(respuesta, MENSAJE_TIPOS_NO_CARGADOS));
        this.estadoTipos.set('error');
      },
    });
  }

  /**
   * HU-13: deja el formulario listo para modificar un método: su tipo elegido en el desplegable (que sigue
   * bloqueado), los campos de su familia y, ya escritos, el titular y la caducidad (los únicos datos que el
   * backend enseña). Los demás datos empiezan vacíos: vacío = se mantiene el que había.
   * Si su tipo ya no se ofrece (no está en la lista de disponibles), no se puede modificar y se explica.
   *
   * @param metodo método que se modifica
   */
  private prepararModificacion(metodo: MetodoPago): void {
    if (!this.tipos().some((tipo) => tipo.codigo === metodo.codigoTipo)) {
      this.mensajeError.set(MENSAJE_TIPO_RETIRADO);
      return;
    }
    this.formulario.controls.codigoTipo.setValue(metodo.codigoTipo, { emitEvent: false });
    this.prepararCamposDe(metodo.codigoTipo);
    this.formulario.controls.titular.setValue(metodo.titular ?? '', { emitEvent: false });
    this.formulario.controls.caducidad.setValue(metodo.caducidad ?? '', { emitEvent: false });
    // Cuando Angular ya ha pintado los campos, el foco va a la primera caja para poder seguir con el teclado
    afterNextRender(
      () => this.formularioHtml()?.nativeElement.querySelector<HTMLInputElement>('input:enabled')?.focus(),
      { injector: this.injector },
    );
  }

  /**
   * Activa los campos de la familia del tipo elegido y desactiva el resto (que dejan de verse y de comprobarse).
   * Lo ya escrito no se borra: si se cambia de Visa a Mastercard, el titular y el número siguen ahí.
   * Los errores se vuelven a ocultar hasta que el cliente escriba en los campos nuevos o pulse "Guardar".
   *
   * @param codigo código del tipo elegido ('' = ninguno)
   */
  private prepararCamposDe(codigo: string): void {
    const tipo = this.tipos().find((disponible) => disponible.codigo === codigo) ?? null;
    this.tipoElegido.set(tipo);
    this.enviado.set(false);
    this.mensajeError.set('');

    const camposDelTipo = new Set(this.camposVisibles().map((definicion) => definicion.campo));
    for (const campo of CAMPOS) {
      const control = this.formulario.controls[campo];
      if (camposDelTipo.has(campo)) {
        control.enable({ emitEvent: false });
      } else {
        control.disable({ emitEvent: false });
      }
      control.markAsPristine();
      control.markAsUntouched();
    }
  }

  /**
   * Crea el control de un dato con sus reglas: obligatorio, su tamaño máximo y su formato (REGLAS).
   * Empieza desactivado: se activa al elegir un tipo de su familia.
   *
   * @param campo nombre del dato
   * @param extra reglas que dependen de algo más (la marca de la tarjeta)
   * @returns el control para el formulario
   */
  private nuevoCampo(campo: CampoMetodoPago, ...extra: ValidatorFn[]): FormControl<string> {
    return this.fb.nonNullable.control({ value: '', disabled: true }, [
      (control) => (this.esObligatorio(campo) ? obligatorio(control) : null),
      Validators.maxLength(MAXIMOS[campo]),
      ...REGLAS[campo],
      ...extra,
    ]);
  }

  /**
   * Indica si un dato es obligatorio. Al añadir (HU-11) lo son todos los de la familia.
   * Al modificar (HU-13), los que nunca se enseñan (número, teléfono, correo, IBAN) se pueden dejar vacíos para
   * mantener el que había; el CVC solo hace falta si se escribe un número de tarjeta nuevo.
   * Es la misma regla que aplica el backend (MetodoPagoService.modificarMetodoPago).
   *
   * @param campo nombre del dato
   * @returns true si hay que escribirlo (y su etiqueta lleva el asterisco)
   */
  protected esObligatorio(campo: CampoMetodoPago): boolean {
    if (!this.modificando()) {
      return true;
    }
    if (campo === 'cvc') {
      return this.formulario.controls.numeroTarjeta.value.trim() !== '';
    }
    return !OPCIONALES_AL_MODIFICAR.has(campo);
  }

  /**
   * Nota de ayuda que se enseña debajo de una caja. Al modificar, en los datos opcionales explica que vacío
   * significa "mantener el actual" y enseña el dato actual oculto (por ejemplo, "•••• 4242").
   *
   * @param definicion campo del formulario
   * @returns el texto de la nota ('' = sin nota)
   */
  protected ayudaDe(definicion: DefinicionCampo): string {
    const enEdicion = this.metodo();
    if (enEdicion === null) {
      return this.personalizar(definicion.ayuda);
    }
    if (definicion.campo === 'cvc') {
      return 'Solo si cambias el número: las 3 cifras del dorso de la tarjeta nueva.';
    }
    if (!OPCIONALES_AL_MODIFICAR.has(definicion.campo)) {
      return this.personalizar(definicion.ayuda);
    }
    const actual = enEdicion.detalle ? ` (${enEdicion.detalle})` : '';
    const extra = definicion.campo === 'numeroTarjeta' ? ' Si lo cambias, escribe también el CVC.' : '';
    return `Déjalo vacío para mantener el actual${actual}.${extra}`;
  }

  /**
   * Indica si hay que enseñar el error de un campo: solo si tiene alguno y el cliente ya ha salido de la caja
   * o ha intentado guardar. Mientras escribe no se le corta (un número a medio escribir todavía no tiene
   * 16 cifras); al volver a una caja con error, el aviso desaparece en cuanto el dato queda bien.
   *
   * @param campo nombre del campo, o 'codigoTipo' para el desplegable
   * @returns true si hay que mostrar su mensaje de error
   */
  protected campoInvalido(campo: CampoMetodoPago | 'codigoTipo'): boolean {
    const control = this.formulario.controls[campo];
    return control.invalid && (control.touched || this.enviado());
  }

  /**
   * Texto del error de un campo: el del primer error de su lista de mensajes (vacío, formato, caducada…).
   * El de la marca de la tarjeta lo trae el propio error ("Una tarjeta Visa empieza por 4").
   *
   * @param definicion campo del formulario
   * @returns el mensaje que se enseña debajo del campo ('' si no tiene errores)
   */
  protected mensajeDe(definicion: DefinicionCampo): string {
    const errores = this.formulario.controls[definicion.campo].errors ?? {};
    const primero = Object.keys(definicion.mensajes).find((error) => errores[error]);
    if (primero) {
      return definicion.mensajes[primero];
    }
    if (typeof errores['marca'] === 'string') {
      return errores['marca'];
    }
    if (errores['maxlength']) {
      return `No puede superar los ${MAXIMOS[definicion.campo]} caracteres.`;
    }
    return '';
  }

  /**
   * Mientras se escribe en una caja, deja el dato con su forma: quita lo que no vale y pone solos los espacios
   * y la barra (FORMATEADORES de campos-metodo-pago.ts). Por ejemplo, "4242424242" → "4242 4242 42".
   *
   * @param campo nombre del campo
   * @param texto lo que hay escrito en la caja en este momento
   */
  protected formatear(campo: CampoMetodoPago, texto: string): void {
    const formateado = FORMATEADORES[campo](texto);
    if (formateado !== texto) {
      this.formulario.controls[campo].setValue(formateado);
    }
  }

  /**
   * Cambia "{tipo}" por el nombre del tipo elegido ("Correo de tu cuenta de {tipo}" → "… de PayPal").
   *
   * @param texto etiqueta o ayuda de campos-metodo-pago.ts
   * @returns el texto que se enseña
   */
  protected personalizar(texto: string): string {
    return texto.replaceAll('{tipo}', this.tipoElegido()?.nombre ?? '');
  }

  /**
   * @param campo nombre del campo
   * @returns su tamaño máximo (la caja de texto no deja escribir más)
   */
  protected maximo(campo: CampoMetodoPago): number {
    return MAXIMOS[campo];
  }

  /**
   * Indica si se puede enseñar el logo de un tipo: su imagen no ha fallado antes.
   *
   * @param tipo tipo de la plataforma
   * @returns true para enseñar la imagen; false para enseñar el icono de su familia
   */
  protected tieneLogo(tipo: TipoMetodoPago): boolean {
    return !this.logosNoDisponibles().has(tipo.logo);
  }

  /**
   * @param tipo tipo de la plataforma
   * @returns la dirección completa de su logo ("https://localhost:8081/imagenes/metodos-pago/visa.svg")
   */
  protected urlLogo(tipo: TipoMetodoPago): string {
    return urlDelLogo(tipo.logo);
  }

  /**
   * La imagen de un logo no ha cargado: a partir de ahora se enseña el icono de su familia,
   * así nunca se ve una imagen rota (igual que en la lista de la HU-10).
   *
   * @param tipo tipo cuyo logo ha fallado
   */
  protected logoNoDisponible(tipo: TipoMetodoPago): void {
    this.logosNoDisponibles.update((rutas) => new Set(rutas).add(tipo.logo));
  }

  /**
   * @param tipo tipo de la plataforma
   * @returns el icono genérico de su familia ("credit_card", "smartphone"…)
   */
  protected icono(tipo: TipoMetodoPago): string {
    return iconoDeCategoria(tipo.categoria);
  }

  /**
   * Botón "Guardar método de pago" (o "Guardar cambios" al modificar): comprueba el formulario y, si está bien,
   * envía el método al backend: POST si es nuevo (HU-11) o PUT si se está modificando (HU-13).
   * Si va bien avisa a la página con metodoPagoCreado o metodoPagoModificado; si no, enseña el motivo dentro
   * de la ventana sin borrar lo que el cliente ha escrito.
   */
  protected guardar(): void {
    this.enviado.set(true);
    this.mensajeError.set('');
    const tipo = this.tipoElegido();
    if (this.formulario.invalid || tipo === null) {
      this.formulario.markAllAsTouched();
      return;
    }

    this.guardando.set(true);
    const enEdicion = this.metodo();
    const peticion = enEdicion
      ? this.metodoPagoService.modificarMetodoPago(enEdicion.id, this.datosDe(tipo))
      : this.metodoPagoService.crearMetodoPago(this.datosDe(tipo));
    peticion.subscribe({
      next: (metodo) => {
        this.guardando.set(false);
        if (enEdicion) {
          this.metodoPagoModificado.emit(metodo);
        } else {
          this.metodoPagoCreado.emit(metodo);
        }
      },
      error: (respuesta: HttpErrorResponse) => {
        this.guardando.set(false);
        this.mensajeError.set(mensajeDeError(respuesta, MENSAJE_NO_GUARDADO));
      },
    });
  }

  /**
   * Prepara lo que se envía: el código del tipo y SOLO los datos de su familia, sin espacios sobrantes
   * (el backend hace lo mismo). Lo escrito en campos de otras familias no sale nunca del navegador.
   * Al modificar, un dato opcional vacío se envía vacío: el backend entiende "mantener el que había".
   *
   * @param tipo tipo elegido
   * @returns los datos para POST /api/metodos-pago (añadir) o PUT /api/metodos-pago/{id} (modificar)
   */
  private datosDe(tipo: TipoMetodoPago): DatosMetodoPago {
    const datos: DatosMetodoPago = { codigoTipo: tipo.codigo };
    for (const { campo } of CAMPOS_POR_CATEGORIA[tipo.categoria]) {
      datos[campo] = limpiar(this.formulario.controls[campo].value);
    }
    return datos;
  }
}

/**
 * Quita los espacios de los extremos y deja un solo espacio entre palabras ("Laura  García " → "Laura García").
 *
 * @param texto texto escrito por el cliente
 * @returns el texto ordenado
 */
function limpiar(texto: string): string {
  return texto.trim().replaceAll(/\s+/g, ' ');
}

/**
 * Traduce un error de la API a un mensaje para el cliente.
 *
 * @param respuesta  error HTTP recibido
 * @param porDefecto mensaje si el servidor no explica el motivo
 * @returns el texto que se muestra dentro de la ventana
 */
function mensajeDeError(respuesta: HttpErrorResponse, porDefecto: string): string {
  if (respuesta.status === ESTADO_SIN_CONEXION) {
    return MENSAJE_SIN_CONEXION;
  }
  if (respuesta.status === ESTADO_SIN_PERMISOS) {
    return MENSAJE_SIN_PERMISOS;
  }
  // 400 y 404: el backend explica el motivo (por ejemplo, "Escribe el IBAN" o "El método de pago no existe")
  return respuesta.error?.mensaje ?? porDefecto;
}
