import { Component, ElementRef, computed, inject, input, linkedSignal, output, signal, viewChild } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink } from '@angular/router';
import { filter } from 'rxjs';
import { RolUsuario, UsuarioSesion } from '../../types/usuario';
import { URL_API } from '../../services/comunes/api.config';

const NOMBRES_ROL: Record<RolUsuario, string> = {
  ADMIN: 'Administrador',
  VENDEDOR: 'Vendedor',
  CLIENTE: 'Cliente',
};

/**
 * Menú de la cuenta de la cabecera (como el de Gmail): un botón con la inicial, el nombre y el rol que abre un
 * desplegable con los datos del usuario, las opciones de su rol y "Cerrar sesión".
 * Clientes: "Gestionar mi perfil" y "Mis pedidos". Vendedores: "Pedidos por tramitar", "Historial de pedidos" y "Valoraciones".
 *
 * Se cierra al pulsar fuera, con la tecla Escape (y el foco vuelve al botón), al elegir una opción o al cambiar de
 * página. "Cerrar sesión" no cierra la sesión aquí: avisa a la cabecera con (cerrarSesion), que pide confirmación (HU-07).
 */
@Component({
  selector: 'app-menu-cuenta',
  imports: [RouterLink],
  templateUrl: './menu-cuenta.component.html',
  styleUrl: './menu-cuenta.component.scss',
  host: {
    '(document:click)': 'alPulsarEnLaPagina($event)',
    '(document:keydown.escape)': 'alPulsarEscape()',
  },
})
export class MenuCuentaComponent {
  /** Usuario con sesión: su nombre, correo y rol salen en el botón y en el desplegable. */
  readonly usuario = input.required<UsuarioSesion>();
  /** El usuario ha elegido "Cerrar sesión". */
  readonly cerrarSesion = output<void>();

  /**
   * Indica si la fotografía no se ha podido cargar. Vuelve a false cada vez que cambia el usuario
   * (por ejemplo, al actualizar la foto), para intentar cargar la nueva.
   */
  protected readonly imagenFallida = linkedSignal({ source: () => this.usuario(), computation: () => false });

  /** Imagen del usuario, o null cuando debe mostrarse su inicial (también si no tiene o es una cadena vacía). */
  protected readonly imagenVisible = computed(() => {
    if (this.imagenFallida()) {
      return null;
    }
    const imagen = this.usuario().imagen;
    if (!imagen) {
      return null;
    }
    return imagen;
  });

  protected readonly nombresRol = NOMBRES_ROL;
  /** Si el desplegable está abierto. */
  protected readonly abierto = signal(false);
  /** Botón y desplegable: un clic dentro de este contenedor no cierra el menú. */
  private readonly contenedor = viewChild.required<ElementRef<HTMLElement>>('contenedor');
  /** Botón que abre el menú: recupera el foco al cerrarlo con Escape. */
  private readonly boton = viewChild.required<ElementRef<HTMLButtonElement>>('boton');

  constructor() {
    // Al cambiar de página (por ejemplo, tras "Gestionar mi perfil") el menú se cierra solo
    inject(Router)
      .events.pipe(
        filter((evento) => evento instanceof NavigationEnd),
        takeUntilDestroyed(),
      )
      .subscribe(() => this.abierto.set(false));
  }

  /** Abre o cierra el desplegable (clic en el botón de la cuenta). */
  protected alternar(): void {
    this.abierto.update((abierto) => !abierto);
  }

  /** Cierra el desplegable (por ejemplo, al elegir "Gestionar mi perfil"). */
  protected cerrar(): void {
    this.abierto.set(false);
  }

  /** "Cerrar sesión": cierra el desplegable y avisa a la cabecera, que pide confirmación. */
  protected elegirCerrarSesion(): void {
    this.abierto.set(false);
    this.cerrarSesion.emit();
  }

  /** Clic en cualquier parte de la página: si fue fuera del menú, lo cierra. */
  protected alPulsarEnLaPagina(evento: MouseEvent): void {
    if (this.abierto() && !this.contenedor().nativeElement.contains(evento.target as Node)) {
      this.abierto.set(false);
    }
  }

  /** Escape cierra el menú y devuelve el foco al botón de la cuenta (para quien usa el teclado). */
  protected alPulsarEscape(): void {
    if (this.abierto()) {
      this.abierto.set(false);
      this.boton().nativeElement.focus();
    }
  }

  /** Construye la URL de la imagen utilizando el backend de ESIBuy. */
  protected urlImagen(imagen: string): string {
    if (/^https?:\/\//i.test(imagen)) {
      return imagen;
    }

    return `${URL_API.replace(/\/api\/?$/, '')}${imagen}`;
  }

  /** Si falla la carga, muestra la inicial del usuario. */
  protected alFallarImagen(): void {
    this.imagenFallida.set(true);
  }
}
