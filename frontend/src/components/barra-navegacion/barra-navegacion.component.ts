import { Component, computed, effect, inject, signal } from '@angular/core';
import { NavigationEnd, Router, RouterLink } from '@angular/router';
import { filter } from 'rxjs';
import { SesionService } from '../../services/identidad/sesion.service';
import { AlertaService } from '../../services/tienda/alerta.service';
import { CestaService } from '../../services/tienda/cesta.service';
import { DialogoConfirmacionComponent } from '../dialogo-confirmacion/dialogo-confirmacion.component';
import { MenuCuentaComponent } from '../../pages/menu-cuenta/menu-cuenta.component';

/**
 * Página "padre" de la ruta activa, para la ubicación de la cabecera ("Inicio / Mi perfil / Mis direcciones").
 * La declara cada ruta en su data: { padre: { menu: 'Mi perfil', ruta: '/perfil' } }.
 */
export interface PaginaPadre {
  menu: string;
  ruta: string;
}

@Component({
  selector: 'app-barra-navegacion',
  imports: [RouterLink, DialogoConfirmacionComponent, MenuCuentaComponent],
  templateUrl: './barra-navegacion.component.html',
  styleUrl: './barra-navegacion.component.scss',
})
export class BarraNavegacionComponent {
  protected readonly sesionService = inject(SesionService);
  private readonly router = inject(Router);
  private readonly cestaService = inject(CestaService);
  private readonly alertaService = inject(AlertaService);

  protected readonly confirmandoCierre = signal(false);
  protected readonly sesionCerrada = signal(false);
  protected readonly numeroArticulosCesta = this.cestaService.numeroArticulos;
  /** HDU 292: alertas de producto nuevo que el cliente todavía no ha leído (número de la campana). */
  protected readonly alertasNoLeidas = this.alertaService.noLeidas;
  private readonly urlActual = signal(this.router.url);
  protected readonly mostrarCabecera = computed(() => {
    const url = this.urlActual();
    const indiceInterrogacion = url.indexOf('?');
    const indiceAlmohadilla = url.indexOf('#');

    const separadores = [indiceInterrogacion, indiceAlmohadilla]
      .filter(indice => indice !== -1);

    let ruta = separadores.length > 0
      ? url.slice(0, Math.min(...separadores))
      : url;

    while (ruta.endsWith('/')) {
      ruta = ruta.slice(0, -1);
    }
    return ruta !== '' && ruta !== '/home' && ruta !== '/iniciar-sesion' && ruta !== '/registro';
  });
  protected readonly etiquetaRuta = computed(() => {
    const ruta = this.rutaActiva();
    const menu = ruta.data['menu'];
    let titulo = ruta.title ?? '';

    if (titulo.endsWith(' | ESIBuy')) {
      titulo = titulo.slice(0, -' | ESIBuy'.length);
    }
    return typeof menu === 'string' ? menu : titulo ?? 'ESIBuy';
  });
  /** Página padre de la ruta activa (por ejemplo, "Mi perfil" en "Mis direcciones"), o null si no tiene. */
  protected readonly rutaPadre = computed<PaginaPadre | null>(() => {
    const padre: unknown = this.rutaActiva().data['padre'];
    return esPaginaPadre(padre) ? padre : null;
  });
  protected readonly enlaceInvitado = computed(() =>
    this.etiquetaRuta() === 'Iniciar sesión' ? '/registro' : '/iniciar-sesion',
  );
  protected readonly textoEnlaceInvitado = computed(() =>
    this.enlaceInvitado() === '/registro' ? 'Registro' : 'Iniciar sesión',
  );

  constructor() {
    // Se sincroniza al iniciar sesión y no solo al crear la cabecera, que ya existe antes del login
    effect(() => this.sincronizarCesta(this.sesionService.usuario()?.rol));
    effect(() => this.sincronizarAlertas(this.sesionService.usuario()?.rol));

    this.router.events
      .pipe(filter((evento): evento is NavigationEnd => evento instanceof NavigationEnd))
      .subscribe((evento) => {
        this.urlActual.set(evento.urlAfterRedirects);
        this.refrescarAlertasAlNavegar();
      });
  }

  pedirConfirmacionCierre(): void {
    this.confirmandoCierre.set(true);
  }

  cancelarCierre(): void {
    this.confirmandoCierre.set(false);
  }

  cerrarSesion(): void {
    this.confirmandoCierre.set(false);
    this.sesionService.cerrarSesion();
    this.sesionCerrada.set(true);
    this.router.navigate(['/']);
  }

  ocultarAvisoCierre(): void {
    this.sesionCerrada.set(false);
  }

  private sincronizarCesta(rol: string | undefined): void {
    if (rol !== 'CLIENTE') {
      return;
    }

    this.cestaService.obtenerCesta().subscribe({
      // Si falla, el contador se queda como estaba y se corrige al abrir la cesta
      error: () => undefined,
    });
  }

  /**
   * HDU 292: carga las alertas al iniciar sesión (o recargar la página) como cliente; con otro rol, o sin sesión,
   * se vacían para que no se vean las de otra persona.
   */
  private sincronizarAlertas(rol: string | undefined): void {
    if (rol !== 'CLIENTE') {
      this.alertaService.limpiar();
      return;
    }

    this.alertaService.actualizarContador();
  }

  /**
   * HDU 292: mientras el cliente navega, vuelve a leer sus alertas para que la campana avise de los productos
   * nuevos sin tener que recargar la página.
   */
  private refrescarAlertasAlNavegar(): void {
    if (this.sesionService.usuario()?.rol === 'CLIENTE') {
      this.alertaService.actualizarContador();
    }
  }

  /** La ruta más interna de la página actual (la que tiene su título y su data). Se recalcula con cada navegación. */
  private rutaActiva() {
    this.urlActual();
    let ruta = this.router.routerState.snapshot.root;
    while (ruta.firstChild) {
      ruta = ruta.firstChild;
    }
    return ruta;
  }
}

/** Comprueba que el "padre" de la data de una ruta tiene la forma esperada ({ menu, ruta }). */
function esPaginaPadre(valor: unknown): valor is PaginaPadre {
  const padre = valor as Partial<PaginaPadre> | null;
  return typeof padre?.menu === 'string' && typeof padre.ruta === 'string';
}