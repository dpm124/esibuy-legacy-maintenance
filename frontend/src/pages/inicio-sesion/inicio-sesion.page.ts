
import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject } from '@angular/core';
import { FormsModule, NgForm } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { finalize, firstValueFrom } from 'rxjs';

import {
  AutenticacionService,
  RespuestaInicioSesion
} from '../../services/identidad/autenticacion.service';

import {
  RUTA_PRINCIPAL_POR_ROL,
  SesionService
} from '../../services/identidad/sesion.service';

import {
  ProcesoAutenticacionMfa,
  TipoLimiteEnvioCodigo
} from '../../types/autenticacion-mfa';
import { RolUsuario } from '../../types/usuario';

@Component({
  selector: 'app-inicio-sesion',
  imports: [FormsModule, RouterLink],
  templateUrl: './inicio-sesion.page.html',
  styleUrl: './inicio-sesion.page.scss'
})
export class InicioSesionPage {

  private readonly autenticacionService = inject(AutenticacionService);
  private readonly enrutador = inject(Router);
  private readonly sesionService = inject(SesionService);

  correo = '';
  contrasena = '';
  mostrarContrasena = false;
  enviado = false;
  cargando = false;
  mensajeError = '';

  codigoCorreo = '';
  codigoCorreoSolicitado = false;
  mensajeErrorCodigo = '';

  codigoQrTotp = '';
  claveManualTotp = '';
  codigoTotp = '';

  codigosRespaldo: string[] = [];
  mostrarCodigosRespaldo = false;
  codigosCopiados = false;

  listoParaFinalizar = false;
  mostrarReintentoTercerFactor = false;
  limiteEnvioCorreoAlcanzado = false;

  codigoTercerFactor = '';

  get codigoTercerFactorValido(): boolean {
    return /^\d{6}$/.test(this.codigoTercerFactor);
  }

  get codigoTotpValido(): boolean {
    return /^(?:\d{6}|\d{8})$/.test(this.codigoTotp);
  }

  /**
   * Proceso MFA conservado exclusivamente en memoria.
   *
   * No representa una sesión autenticada.
   * Se perderá al recargar la página.
   */
  procesoMfa: ProcesoAutenticacionMfa | null = null;

  alternarVisibilidadContrasena(): void {
    this.mostrarContrasena = !this.mostrarContrasena;
  }

  contrasenaInvalida(formulario: NgForm): boolean {
    const control = formulario.controls['contrasena'];

    return !!control
      && control.invalid
      && (control.touched || this.enviado);
  }

  /**
   * Valida el primer factor y conserva el proceso temporal.
   *
   * No guarda ninguna sesión definitiva ni redirige
   * a las rutas protegidas por rol.
   */
  iniciarSesion(formulario: NgForm): void {
    this.enviado = true;
    this.mensajeError = '';

    if (this.cargando || this.procesoMfa) {
      return;
    }

    if (formulario.invalid) {
      formulario.control.markAllAsTouched();
      return;
    }

    this.cargando = true;

    this.autenticacionService
      .iniciarMfa({
        correo: this.correo.trim(),
        contrasena: this.contrasena
      })
      .pipe(finalize(() => (this.cargando = false)))
      .subscribe({
        next: (respuesta) => {
          if (respuesta.tokenAcceso && respuesta.rol && respuesta.email) {
            // HDU 367 / Tarea 373: Acceso directo cuando los factores están desactivados
            this.contrasena = '';
            this.mensajeError = '';
            this.entrar({
              tokenAcceso: respuesta.tokenAcceso,
              rol: respuesta.rol as RolUsuario,
              email: respuesta.email,
              nombre: respuesta.nombre ?? '',
              imagen: respuesta.imagen ?? null,
            });
            return;
          }

          if (respuesta.tokenProceso && respuesta.estado) {
            this.procesoMfa = {
              tokenProceso: respuesta.tokenProceso,
              estado: respuesta.estado,
              fechaExpiracion: respuesta.fechaExpiracion ?? '',
            };
            this.contrasena = '';
            this.mensajeError = '';
          }
        },
        error: (error: unknown) =>
          this.gestionarErrorDeAcceso(error)
      });
  }

  /**
   * Identifica el siguiente paso según el estado
   * devuelto por el backend.
   */
  get descripcionPasoMfa(): string {
    if (this.mostrarCodigosRespaldo) {
      return 'Guarda tus códigos de respaldo en un lugar seguro.';
    }

    switch (this.procesoMfa?.estado) {
      case 'CONFIRMACION_CORREO_CONFIGURACION_PENDIENTE':
        return 'Debemos confirmar tu correo electrónico antes '
          + 'de configurar Google Authenticator.';

      case 'SEGUNDO_FACTOR_PENDIENTE':
        return 'El siguiente paso es verificar un código '
          + 'de tu aplicación autenticadora.';
      
      case 'CONFIGURACION_TOTP_PENDIENTE':
        return 'Configura Google Authenticator para '
          + 'proteger tu cuenta.';

      case 'SEGUNDO_FACTOR_VERIFICADO':
        return 'Autenticador configurado y verificado '
          + 'correctamente. Falta finalizar la autenticación.';

      case 'TERCER_FACTOR_PENDIENTE':
        return 'Por seguridad, debes confirmar un código '
          + 'adicional enviado a tu correo electrónico.';

      case 'TERCER_FACTOR_VERIFICADO':
        return 'El código de seguridad del correo '
          + 'se ha verificado correctamente.';

      default:
        return 'El proceso MFA necesita continuar '
          + 'con las verificaciones correspondientes.';
    }
  }

  /**
   * Descarta el proceso local y permite comenzar otro.
   *
   * No elimina el documento temporal de MongoDB,
   * que caducará según sus reglas de seguridad.
   */
  reiniciarInicioMfa(): void {
    this.procesoMfa = null;
    this.contrasena = '';
    this.enviado = false;
    this.mensajeError = '';
    this.mostrarContrasena = false;
    this.codigoCorreo = '';
    this.codigoCorreoSolicitado = false;
    this.mensajeErrorCodigo = '';
    this.codigoQrTotp = '';
    this.claveManualTotp = '';
    this.codigoTotp = '';
    this.codigosRespaldo = [];
    this.mostrarCodigosRespaldo = false;
    this.codigosCopiados = false;
    this.listoParaFinalizar = false;
    this.codigoTercerFactor = '';
    this.mostrarReintentoTercerFactor = false;
    this.limiteEnvioCorreoAlcanzado = false;
  }

  private gestionarErrorDeAcceso(error: unknown): void {
    if (error instanceof HttpErrorResponse) {

      if (error.status === 403) {
        this.enrutador.navigate(['/cuenta-inactiva'], {
          state: {
            mensaje: error.error?.mensaje ?? error.error?.message
          }
        });
        return;
      }

      if (error.status === 401) {
        this.mensajeError =
          'El correo electrónico o la contraseña no son correctos.';
        return;
      }

      if (error.status === 429) {
        this.mensajeError =
          error.error?.mensaje ??
          'Demasiados intentos. Inténtalo de nuevo más tarde.';
        return;
      }

      if (error.status === 0) {
        this.mensajeError =
          'No se pudo conectar con ESIBuy. '
          + 'Comprueba que el servidor esté disponible.';
        return;
      }
    }

    this.mensajeError =
      'No se pudo iniciar sesión. Inténtalo de nuevo más tarde.';
  }

  
  get codigoCorreoValido(): boolean {
    return /^\d{6}$/.test(this.codigoCorreo);
  }

  /**
   * Solicita el OTP asociado al proceso MFA actual.
   */
  solicitarCorreoInicial(): void {
    const proceso = this.procesoMfa;

    if (
      this.cargando ||
      this.codigoCorreoSolicitado ||
      proceso?.estado !==
        'CONFIRMACION_CORREO_CONFIGURACION_PENDIENTE'
    ) {
      return;
    }

    this.cargando = true;
    this.mensajeErrorCodigo = '';

    this.autenticacionService
      .solicitarCorreoInicial(proceso.tokenProceso)
      .pipe(finalize(() => (this.cargando = false)))
      .subscribe({
        next: () => {
          this.codigoCorreoSolicitado = true;
        },
        error: (error: unknown) => {
          this.mensajeErrorCodigo = this.obtenerErrorCorreo(error);
        }
      });
  }

  /**
   * Confirma el correo y avanza a la configuración TOTP.
   */
  confirmarCorreoInicial(): void {
    const proceso = this.procesoMfa;

    if (
      this.cargando ||
      !this.codigoCorreoSolicitado ||
      !this.codigoCorreoValido ||
      proceso?.estado !==
        'CONFIRMACION_CORREO_CONFIGURACION_PENDIENTE'
    ) {
      return;
    }

    this.cargando = true;
    this.mensajeErrorCodigo = '';

    this.autenticacionService
      .confirmarCorreoInicial(
        proceso.tokenProceso,
        this.codigoCorreo
      )
      .pipe(finalize(() => (this.cargando = false)))
      .subscribe({
        next: () => {
          this.procesoMfa = {
            ...proceso,
            estado: 'CONFIGURACION_TOTP_PENDIENTE'
          };

          this.codigoCorreo = '';
          this.codigoCorreoSolicitado = false;
        },
        error: (error: unknown) => {
          this.mensajeErrorCodigo = this.obtenerErrorCorreo(error);
        }
      });
  }

  private obtenerErrorCorreo(error: unknown): string {
    if (error instanceof HttpErrorResponse) {
      switch (error.status) {
        case 401:
          return 'El código es incorrecto, ha caducado '
            + 'o se ha agotado el número de intentos.';

        case 409:
          return 'No se puede continuar con este proceso. '
            + 'Inicia la autenticación de nuevo.';

        case 429:
          if (this.esLimiteEnvioCorreo(error)) {
            return this.mensajeLimiteEnvioCorreo(error);
          }

          return error.error?.mensaje
            ?? 'Has superado el número de intentos permitidos. Inténtalo más tarde.';

        case 503:
          return 'No se pudo enviar el correo. '
            + 'Inténtalo de nuevo más tarde.';

        case 0:
          return 'No se pudo conectar con el servidor.';
      }
    }

    return 'Se produjo un error durante la verificación.';
  }
  
  /**
   * Solicita la configuración TOTP al backend
   * y genera localmente el código QR.
   *
   * La URI otpauth y su secreto no se envían
   * a servicios externos.
   */
  async prepararTotp(): Promise<void> {
    const proceso = this.procesoMfa;

    if (
      this.cargando ||
      proceso?.estado !== 'CONFIGURACION_TOTP_PENDIENTE'
    ) {
      return;
    }

    this.cargando = true;
    this.mensajeErrorCodigo = '';

    try {
      const vinculacion = await firstValueFrom(
        this.autenticacionService.prepararVinculacionTotp(
          proceso.tokenProceso
        )
      );

      // Carga la librería solamente cuando se necesita.
      const { default: QRCode } = await import('qrcode');

      const imagenQr = await QRCode.toDataURL(
        vinculacion.uriConfiguracion,
        {
          width: 240,
          margin: 2,
          errorCorrectionLevel: 'M'
        }
      );

      // Evitar mostrar datos de un proceso ya descartado.
      if (
        this.procesoMfa?.tokenProceso !== proceso.tokenProceso
      ) {
        return;
      }

      const uri = new URL(vinculacion.uriConfiguracion);

      this.codigoQrTotp = imagenQr;
      this.claveManualTotp =
        uri.searchParams.get('secret') ?? '';

    } catch (error: unknown) {
      this.mensajeErrorCodigo =
        this.obtenerErrorTotp(error);

    } finally {
      this.cargando = false;
    }
  }

  /**
   * Confirma la vinculación TOTP.
   *
   * El proceso pasa a SEGUNDO_FACTOR_VERIFICADO
   * cuando el backend acepta el código.
   */
  confirmarTotp(): void {
    const proceso = this.procesoMfa;

    if (
      this.cargando ||
      !this.codigoTotpValido ||
      proceso?.estado !== 'CONFIGURACION_TOTP_PENDIENTE'
    ) {
      return;
    }

    this.cargando = true;
    this.mensajeErrorCodigo = '';

    this.autenticacionService
      .confirmarVinculacionTotp(
        proceso.tokenProceso,
        this.codigoTotp
      )
      .subscribe({
        next: (respuesta) => {
          this.procesoMfa = {
            ...proceso,
            estado: 'SEGUNDO_FACTOR_VERIFICADO'
          };

          this.codigoTotp = '';
          this.codigoQrTotp = '';
          this.claveManualTotp = '';
          this.mensajeErrorCodigo = '';

          this.codigosRespaldo = respuesta.backupCodes ?? [];
          this.mostrarCodigosRespaldo = true;
          this.cargando = false;
        },

        error: (error: unknown) => {
          this.cargando = false;
          this.mensajeErrorCodigo =
            this.obtenerErrorTotp(error);
        }
      });
  }

  /**
   * Finaliza la visualización de los códigos de respaldo
   * y continúa con el flujo normal de autenticación.
   */
  finalizarRespaldoYContinuar(): void {
    this.mostrarCodigosRespaldo = false;
    this.continuarMfa();
  }

  /**
   * Copia todos los códigos de respaldo al portapapeles.
   */
  async copiarCodigosRespaldo(): Promise<void> {
    if (!this.codigosRespaldo.length) return;
    try {
      await navigator.clipboard.writeText(this.codigosRespaldo.join('\n'));
      this.codigosCopiados = true;
      setTimeout(() => {
        this.codigosCopiados = false;
      }, 2500);
    } catch {
      // Ignorar fallo de portapapeles
    }
  }

  /**
   * Descarga un archivo de texto con los códigos de respaldo.
   */
  descargarCodigosRespaldo(): void {
    if (!this.codigosRespaldo.length) return;
    const contenido =
      'Códigos de respaldo de ESIBuy\n' +
      '====================================\n' +
      'Guarda estos códigos en un lugar seguro.\n' +
      'Cada código es de un solo uso.\n\n' +
      this.codigosRespaldo.join('\n') + '\n';
    const blob = new Blob([contenido], { type: 'text/plain;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const enlace = document.createElement('a');
    enlace.href = url;
    enlace.download = 'esibuy-codigos-respaldo.txt';
    enlace.click();
    URL.revokeObjectURL(url);
  }

  private obtenerErrorTotp(error: unknown): string {
    if (error instanceof HttpErrorResponse) {
      switch (error.status) {
        case 400:
          return 'Introduce un código válido de seis dígitos.';

        case 401:
          return 'Código incorrecto o caducado. '
            + 'Comprueba el código de tu autenticador.';

        case 409:
          return 'No se puede continuar con esta configuración. '
            + 'Inicia la autenticación de nuevo.';

        case 429:
          return error.error?.mensaje
            ?? ('Has superado el número de intentos '
            + 'permitidos. Espera unos minutos antes '
            + 'de volver a intentarlo.');

        case 0:
          return 'No se pudo conectar con el servidor.';
      }
    }

    return 'No se pudo completar la configuración '
      + 'del autenticador.';
  }

  /**
   * Consulta si el usuario necesita el tercer factor
   * o si puede finalizar el proceso MFA.
   *
   * La decisión pertenece exclusivamente al backend.
   */
  continuarMfa(): void {
    const proceso = this.procesoMfa;

    if (
      this.cargando ||
      this.listoParaFinalizar ||
      proceso?.estado !== 'SEGUNDO_FACTOR_VERIFICADO'
    ) {
      return;
    }

    this.cargando = true;
    this.mensajeErrorCodigo = '';

    this.autenticacionService
      .continuarMfa(proceso.tokenProceso)
      .subscribe({
        next: (respuesta) => {
          this.mostrarReintentoTercerFactor = false;

          if (
            respuesta.resultado ===
            'TERCER_FACTOR_REQUERIDO'
          ) {
            this.procesoMfa = {
              ...proceso,
              estado: 'TERCER_FACTOR_PENDIENTE'
            };

            this.cargando = false;
            return;
          }

          if (
            respuesta.resultado ===
            'LISTO_PARA_FINALIZAR'
          ) {
            this.listoParaFinalizar = true;
            this.cargando = false;
            this.finalizarMfa();
            return;
          }

          this.cargando = false;
          this.mensajeErrorCodigo =
            'El servidor devolvió un resultado no reconocido.';
        },

        error: (error: unknown) => {
          this.cargando = false;
          this.limiteEnvioCorreoAlcanzado =
            this.esLimiteEnvioCorreo(error);
          this.mostrarReintentoTercerFactor =
            this.limiteEnvioCorreoAlcanzado ||
            (error instanceof HttpErrorResponse &&
              error.status === 503);

          this.mensajeErrorCodigo =
            this.obtenerErrorCorreo(error);
        }
      });
  }

  private esLimiteEnvioCorreo(error: unknown): boolean {
    if (!(error instanceof HttpErrorResponse) || error.status !== 429) {
      return false;
    }

    const cuerpo = error.error as { disponibleDesde?: unknown } | null;
    return typeof cuerpo?.disponibleDesde === 'string'
      && Number.isFinite(Date.parse(cuerpo.disponibleDesde));
  }

  private mensajeLimiteEnvioCorreo(error: HttpErrorResponse): string {
    const cuerpo = error.error as {
      disponibleDesde?: unknown;
      tipoLimite?: TipoLimiteEnvioCodigo;
    } | null;

    if (typeof cuerpo?.disponibleDesde !== 'string') {
      return 'Has alcanzado el límite de envíos de correos. '
        + 'Inténtalo de nuevo más tarde.';
    }

    const disponibleDesde = new Date(cuerpo.disponibleDesde);
    if (!Number.isFinite(disponibleDesde.getTime())) {
      return 'Has alcanzado el límite de envíos de correos. '
        + 'Inténtalo de nuevo más tarde.';
    }

    const fechaHora = disponibleDesde.toLocaleString('es-ES', {
      dateStyle: 'medium',
      timeStyle: 'short'
    });
    const reintento = `Podrás volver a intentarlo el ${fechaHora}.`;

    switch (cuerpo.tipoLimite) {
      case 'POR_HORA':
        return `Has alcanzado el límite de 3 correos por hora. ${reintento}`;
      case 'POR_DIA':
        return `Has alcanzado el límite de 10 correos en 24 horas. ${reintento}`;
      case 'AMBOS':
        return `Has alcanzado los límites de 3 correos por hora y 10 en 24 horas. ${reintento}`;
      default:
        return `Has alcanzado el límite de envíos de correos. ${reintento}`;
    }
  }

  
  /**
   * Verifica el código TOTP de un usuario
   * que ya tiene su autenticador configurado.
   *
   * Si el código es correcto, el proceso MFA
   * pasa a SEGUNDO_FACTOR_VERIFICADO.
   */
  verificarSegundoFactor(): void {
    const proceso = this.procesoMfa;

    if (
      this.cargando ||
      !this.codigoTotpValido ||
      proceso?.estado !== 'SEGUNDO_FACTOR_PENDIENTE'
    ) {
      return;
    }

    this.cargando = true;
    this.mensajeErrorCodigo = '';

    this.autenticacionService
      .verificarSegundoFactor(
        proceso.tokenProceso,
        this.codigoTotp
      )
      .subscribe({
        next: () => {
          this.procesoMfa = {
            ...proceso,
            estado: 'SEGUNDO_FACTOR_VERIFICADO'
          };

          this.codigoTotp = '';
          this.mensajeErrorCodigo = '';

          this.cargando = false;
          this.continuarMfa();
        },
        error: (error: unknown) => {
          this.cargando = false;
          this.mensajeErrorCodigo =
            this.obtenerErrorTotp(error);
        }
      });
  }

  /**
   * Solicita la sesión definitiva tras completar MFA.
   *
   * La validación de los factores corresponde
   * exclusivamente al backend.
   */
  finalizarMfa(): void {
    const proceso = this.procesoMfa;

    const estadoFinalizable =
    proceso?.estado === 'SEGUNDO_FACTOR_VERIFICADO' ||
    proceso?.estado === 'TERCER_FACTOR_VERIFICADO';

    if (
      this.cargando ||
      !this.listoParaFinalizar ||
      !estadoFinalizable ||
      !proceso
    ) {
      return;
    }

    this.cargando = true;
    this.mensajeErrorCodigo = '';

    this.autenticacionService
      .finalizarMfa(proceso.tokenProceso)
      .pipe(finalize(() => (this.cargando = false)))
      .subscribe({
        next: (respuesta) => {
          this.entrar(respuesta);
        },

        error: (error: unknown) => {
          this.mensajeErrorCodigo =
            this.obtenerErrorFinalizacion(error);
        }
      });
  }
  
  /**
   * Guarda una sesión definitiva y redirige al usuario
   * a su página principal según su rol.
   *
   * Solo se invoca después de finalizar MFA.
   */
  private entrar({
    tokenAcceso,
    rol,
    email,
    nombre,
    imagen
  }: RespuestaInicioSesion): void {

    this.codigoTercerFactor = '';

    const destino = RUTA_PRINCIPAL_POR_ROL[rol];

    if (!destino || !tokenAcceso) {
      this.reiniciarInicioMfa();
      this.mensajeError =
        'El servidor devolvió una sesión no válida. '
        + 'Vuelve a iniciar sesión.';
      return;
    }

    try {
      this.sesionService.guardarSesion({
        email,
        nombre,
        rol,
        token: tokenAcceso,
        imagen: imagen ?? null
      });

    } catch {
      this.reiniciarInicioMfa();
      this.mensajeError =
        'Se creó la sesión, pero no se pudo guardar '
        + 'en este navegador. Vuelve a iniciar sesión.';
      return;
    }

    // El proceso temporal ya ha sido consumido.
    this.procesoMfa = null;
    this.listoParaFinalizar = false;

    // No conservar datos utilizados durante MFA.
    this.contrasena = '';
    this.codigoCorreo = '';
    this.codigoTotp = '';
    this.codigoQrTotp = '';
    this.claveManualTotp = '';

    // Redirección según el rol autenticado.
    void this.enrutador.navigate([destino]);
  }

  private obtenerErrorFinalizacion(error: unknown): string {
    if (error instanceof HttpErrorResponse) {
      switch (error.status) {
        case 400:
          return 'La solicitud de autenticación no es válida.';

        case 401:
        case 403:
        case 409:
          return 'No se puede finalizar la autenticación. '
            + 'Es posible que el proceso haya caducado '
            + 'o que falte verificar algún factor.';

        case 0:
          return 'No se pudo conectar con el servidor.';
      }
    }

    return 'No se pudo finalizar la autenticación. '
      + 'Inténtalo de nuevo.';
  }

  /**
   * Confirma el tercer factor por correo.
   *
   * Si el código es correcto, el proceso MFA
   * pasa a TERCER_FACTOR_VERIFICADO.
   */
  confirmarTercerFactor(): void {
    const proceso = this.procesoMfa;

    if (
      this.cargando ||
      !this.codigoTercerFactorValido ||
      proceso?.estado !== 'TERCER_FACTOR_PENDIENTE'
    ) {
      return;
    }

    this.cargando = true;
    this.mensajeErrorCodigo = '';

    this.autenticacionService
      .confirmarTercerFactor(
        proceso.tokenProceso,
        this.codigoTercerFactor
      )
      .subscribe({
        next: () => {
          this.procesoMfa = {
            ...proceso,
            estado: 'TERCER_FACTOR_VERIFICADO'
          };

          this.codigoTercerFactor = '';
          this.listoParaFinalizar = true;

          this.cargando = false;
          this.finalizarMfa();
        },

        error: (error: unknown) => {
          this.cargando = false;
          this.mensajeErrorCodigo =
            this.obtenerErrorTercerFactor(error);
        }
      });
  }

  private obtenerErrorTercerFactor(
    error: unknown
  ): string {
    if (error instanceof HttpErrorResponse) {
      switch (error.status) {
        case 400:
          return 'Introduce un código de seis dígitos.';

        case 401:
          return 'El código es incorrecto, ha caducado '
            + 'o se han agotado los intentos disponibles.';

        case 409:
          return 'El proceso ya no permite verificar '
            + 'este código. Inicia sesión de nuevo.';

        case 429:
          return error.error?.mensaje
            ?? 'Has superado el número de intentos permitidos. Inténtalo más tarde.';

        case 0:
          return 'No se pudo conectar con el servidor.';
      }
    }

    return 'No se pudo verificar el código. '
      + 'Inténtalo de nuevo.';
  }

  /**
   * Recupera el envío del tercer factor después
   * de un fallo de correo.
   *
   * Mantiene el mismo proceso MFA y no exige
   * repetir los factores ya verificados.
   */
  reintentarEnvioTercerFactor(): void {
    const proceso = this.procesoMfa;

    if (
      this.cargando ||
      !this.mostrarReintentoTercerFactor ||
      proceso?.estado !== 'SEGUNDO_FACTOR_VERIFICADO'
    ) {
      return;
    }

    this.cargando = true;
    this.mensajeErrorCodigo = '';

    this.autenticacionService
      .reintentarCorreoTercerFactor(
        proceso.tokenProceso
      )
      .pipe(finalize(() => (this.cargando = false)))
      .subscribe({
        next: () => {
          this.procesoMfa = {
            ...proceso,
            estado: 'TERCER_FACTOR_PENDIENTE'
          };

          this.mostrarReintentoTercerFactor = false;
          this.limiteEnvioCorreoAlcanzado = false;
          this.codigoTercerFactor = '';
          this.mensajeErrorCodigo = '';
        },

        error: (error: unknown) => {
          if (
            error instanceof HttpErrorResponse &&
            error.status === 409
          ) {
            this.mostrarReintentoTercerFactor = false;
            this.limiteEnvioCorreoAlcanzado = false;

            this.mensajeErrorCodigo =
              'No se puede recuperar el envío de este '
              + 'proceso. Vuelve a iniciar sesión.';
            return;
          }

          this.limiteEnvioCorreoAlcanzado =
            this.esLimiteEnvioCorreo(error);
          this.mensajeErrorCodigo =
            this.obtenerErrorCorreo(error);
        }
      });
  }


}
