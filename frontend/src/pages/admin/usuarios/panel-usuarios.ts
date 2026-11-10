import { Component, Input, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { CategoriasComponent } from '../categorias/categorias.component';
import { PanelProductosAdminComponent } from '../productos/panel-productos-admin.component';
import { CrearAdministradorComponent } from './crear-administrador/crear-administrador.component';
import { EditarUsuarioComponent } from './editar-usuario/editar-usuario.component';
import { DialogoConfirmacionComponent } from '../../../components/dialogo-confirmacion/dialogo-confirmacion.component';
import { SesionService } from '../../../services/identidad/sesion.service';
import { UsuarioService } from '../../../services/identidad/usuario.service';
import { EstadoUsuario, RolUsuario, Usuario } from '../../../types/usuario';

type OrdenUsuarios = 'NOMBRE' | 'ROL' | 'ESTADO';
type DireccionOrden = 'ASC' | 'DESC';
type PestanaPanel = 'usuarios' | 'categorias' | 'productos';

@Component({
  selector: 'app-panel-usuarios',
  imports: [
    FormsModule,
    CategoriasComponent,
    PanelProductosAdminComponent,
    CrearAdministradorComponent,
    EditarUsuarioComponent,
    DialogoConfirmacionComponent,
  ],
  templateUrl: './panel-usuarios.html',
  styleUrl: './panel-usuarios.scss',
})
export class PanelUsuarios implements OnInit {
  usuarios: Usuario[] = [];
  usuariosFiltrados: Usuario[] = [];
  filtroRol = 'TODOS';
  filtroEstado = 'TODOS';
  ordenUsuarios: OrdenUsuarios = 'NOMBRE';
  direccionOrden: DireccionOrden = 'ASC';
  pestanaActiva: PestanaPanel = 'usuarios';
  cargando = true;
  errorCarga = false;
  usuarioPendiente: Usuario | null = null;
  estadoPendiente: EstadoUsuario | null = null;
  operacionEnCurso = false;
  errorOperacion = '';

  // Crear administrador, edición (HU-25) y baja de administrador (HU-38)
  creandoAdmin = false;
  usuarioEnEdicion: Usuario | null = null;
  usuarioBaja: Usuario | null = null;
  pasoBaja: 1 | 2 = 1;
  bajaEnCurso = false;
  avisoExito = '';
  errorBaja = '';

  constructor(
    private readonly usuarioService: UsuarioService,
    private readonly sesionService: SesionService,
  ) {}

  /**
   * Permite abrir directamente una pestaña con la URL, por ejemplo /panel-admin?seccion=categorias
   * (el router pasa el parámetro gracias a withComponentInputBinding en app.config.ts).
   */
  @Input()
  set seccion(valor: string | undefined) {
    if (valor === 'usuarios' || valor === 'categorias' || valor === 'productos') {
      this.pestanaActiva = valor;
    }
  }

  ngOnInit(): void {
    this.cargarUsuarios();
  }

  cargarUsuarios(): void {
    // Los tres estados permiten distinguir una carga en curso de un error recuperable.
    this.cargando = true;
    this.errorCarga = false;

    this.usuarioService.obtenerUsuarios().subscribe({
      next: (usuarios) => {
        this.usuarios = usuarios;
        this.actualizarListado();
        this.cargando = false;
      },
      error: () => {
        this.errorCarga = true;
        this.cargando = false;
      },
    });
  }

  /**
   * Qué: Abre la ventana "Crear administrador".
   * Para qué: Atender el botón "Crear admin" del panel.
   * Cómo: Borra el aviso anterior y pone creandoAdmin a true, lo que muestra app-crear-
   *     administrador.
   */
  abrirCrearAdmin(): void {
    this.avisoExito = '';
    this.creandoAdmin = true;
  }

  /**
   * Qué: Cierra la ventana "Crear administrador" sin crear nada.
   * Para qué: Atender Cancelar, la X o la tecla Escape.
   * Cómo: Pone creandoAdmin a false.
   */
  cerrarCrearAdmin(): void {
    this.creandoAdmin = false;
  }

  /**
   * Qué: Reacciona a que el administrador se haya creado.
   * Para qué: Cerrar la ventana, confirmar el alta y que la tabla muestre la cuenta nueva.
   * Cómo: Cierra el modal, fija el aviso de éxito y vuelve a cargar el listado.
   */
  adminCreado(): void {
    this.creandoAdmin = false;
    this.avisoExito = 'Administrador creado correctamente.';
    this.cargarUsuarios();
  }

  /**
   * Qué: Abre la ventana de edición del usuario elegido.
   * Para qué: Atender el icono de editar de cada fila (HU-25).
   * Cómo: Guarda el usuario en usuarioEnEdicion, lo que muestra app-editar-usuario con su id.
   */
  abrirEdicion(usuario: Usuario): void {
    this.avisoExito = '';
    this.usuarioEnEdicion = usuario;
  }

  /**
   * Qué: Cierra la ventana de edición sin guardar.
   * Para qué: Atender Cancelar, la X o Escape.
   * Cómo: Pone usuarioEnEdicion a null.
   */
  cerrarEdicion(): void {
    this.usuarioEnEdicion = null;
  }

  /**
   * Qué: Reacciona a que se hayan guardado los cambios.
   * Para qué: Cerrar la ventana, confirmar y refrescar la tabla con los datos nuevos.
   * Cómo: Pone usuarioEnEdicion a null, fija el aviso de éxito y recarga el listado.
   */
  usuarioEditado(): void {
    this.usuarioEnEdicion = null;
    this.avisoExito = 'Los cambios se han guardado correctamente.';
    this.cargarUsuarios();
  }

  /**
   * Qué: Indica si debe mostrarse el botón de baja en una fila.
   * Para qué: Solo se da de baja a administradores y nunca a uno mismo (HU-38).
   * Cómo: Devuelve true si el usuario es ADMIN y su email (sin distinguir mayúsculas) no es el de la
   *     sesión actual.
   */
  puedeDarseDeBaja(usuario: Usuario): boolean {
    const correoSesion = this.sesionService.usuario()?.email.toLowerCase();
    return usuario.rol === 'ADMIN' && usuario.email.toLowerCase() !== correoSesion;
  }

  /**
   * Qué: Inicia el proceso de baja de un administrador.
   * Para qué: Mostrar el primer aviso sobre las consecuencias (HU-38).
   * Cómo: Limpia mensajes, guarda el usuario en usuarioBaja y pone pasoBaja a 1.
   */
  pedirBaja(usuario: Usuario): void {
    this.avisoExito = '';
    this.errorBaja = '';
    this.usuarioBaja = usuario;
    this.pasoBaja = 1;
  }

  /**
   * Qué: Pasa del primer al segundo aviso de baja.
   * Para qué: Cumplir el requisito de pedir dos confirmaciones antes de eliminar.
   * Cómo: Pone pasoBaja a 2, lo que cambia el diálogo mostrado.
   */
  continuarBaja(): void {
    this.pasoBaja = 2;
  }

  /**
   * Qué: Cancela o termina el proceso de baja.
   * Para qué: Cerrar los diálogos y dejar el estado limpio.
   * Cómo: Vacía usuarioBaja, vuelve pasoBaja a 1 y bajaEnCurso a false.
   */
  cancelarBaja(): void {
    this.usuarioBaja = null;
    this.pasoBaja = 1;
    this.bajaEnCurso = false;
  }

  /**
   * Qué: Ejecuta la baja tras la segunda confirmación.
   * Para qué: Eliminar de verdad la cuenta del administrador (HU-38).
   * Cómo: Llama a darDeBajaAdministrador; si responde bien quita al usuario de la tabla y muestra el
   *     aviso de éxito, y si falla muestra el mensaje del backend (por ejemplo, intentar darse de
   *     baja a sí mismo).
   */
  confirmarBaja(): void {
    if (this.usuarioBaja === null) {
      return;
    }

    const usuario = this.usuarioBaja;
    this.bajaEnCurso = true;
    this.usuarioService.darDeBajaAdministrador(usuario.id).subscribe({
      next: () => {
        this.usuarios = this.usuarios.filter((existente) => existente.id !== usuario.id);
        this.actualizarListado();
        this.cancelarBaja();
        this.avisoExito = `El administrador ${usuario.nombre} se ha dado de baja correctamente.`;
      },
      error: (error) => {
        this.cancelarBaja();
        this.errorBaja = error.error?.mensaje ?? 'No se ha podido dar de baja al administrador.';
      },
    });
  }

  cambiarPestana(pestana: PestanaPanel): void {
    this.pestanaActiva = pestana;
  }

  prepararCambioEstado(usuario: Usuario): void {
    this.usuarioPendiente = usuario;
    // Activar cubre tanto el alta de un usuario desactivado como el desbloqueo de uno bloqueado.
    this.estadoPendiente = usuario.estado === 'ACTIVO' ? 'BLOQUEADO' : 'ACTIVO';
    this.errorOperacion = '';
  }

  cancelarCambioEstado(): void {
    this.usuarioPendiente = null;
    this.estadoPendiente = null;
    this.errorOperacion = '';
  }

  confirmarCambioEstado(): void {
    if (this.usuarioPendiente === null || this.estadoPendiente === null) {
      return;
    }

    this.operacionEnCurso = true;
    this.errorOperacion = '';

    this.usuarioService
      .cambiarEstadoUsuario(this.usuarioPendiente.id, this.estadoPendiente)
      .subscribe({
        next: (usuarioActualizado) => {
          const indiceUsuario = this.usuarios.findIndex(
            (usuario) => usuario.id === usuarioActualizado.id,
          );

          if (indiceUsuario >= 0) {
            this.usuarios[indiceUsuario] = usuarioActualizado;
          }

          this.actualizarListado();
          this.operacionEnCurso = false;
          this.cancelarCambioEstado();
        },
        error: (error) => {
          this.operacionEnCurso = false;
          this.errorOperacion =
            error.error?.mensaje ?? 'No se ha podido cambiar el estado del usuario.';
        },
      });
  }

  actualizarListado(): void {
    // El endpoint devuelve todos los usuarios; filtros y ordenación se aplican solo en la vista.
    this.usuariosFiltrados = this.usuarios
      .filter((usuario) => this.coincideConFiltros(usuario))
      .sort((primerUsuario, segundoUsuario) =>
        this.compararUsuarios(primerUsuario, segundoUsuario),
      );
  }

  ordenarPor(campo: OrdenUsuarios): void {
    if (this.ordenUsuarios === campo) {
      this.direccionOrden = this.direccionOrden === 'ASC' ? 'DESC' : 'ASC';
    } else {
      this.ordenUsuarios = campo;
      this.direccionOrden = 'ASC';
    }

    this.actualizarListado();
  }

  obtenerOrdenAria(campo: OrdenUsuarios): 'ascending' | 'descending' | 'none' {
    // Mantiene sincronizado el estado visual de la tabla con la información para lectores de pantalla.
    if (this.ordenUsuarios !== campo) {
      return 'none';
    }

    return this.direccionOrden === 'ASC' ? 'ascending' : 'descending';
  }

  obtenerEtiquetaRol(rol: RolUsuario): string {
    const etiquetas: Record<RolUsuario, string> = {
      ADMIN: 'Administrador',
      VENDEDOR: 'Vendedor',
      CLIENTE: 'Cliente',
    };

    return etiquetas[rol];
  }

  obtenerClaseRol(rol: RolUsuario): string {
    if (rol === 'ADMIN') {
      return 'role-admin';
    }

    if (rol === 'VENDEDOR') {
      return 'role-vendor';
    }

    return 'role-client';
  }

  obtenerEtiquetaEstado(estado: EstadoUsuario): string {
    const etiquetas: Record<EstadoUsuario, string> = {
      ACTIVO: 'Activado',
      INACTIVO: 'Desactivado',
      BLOQUEADO: 'Bloqueado',
    };

    return etiquetas[estado];
  }

  obtenerClaseEstado(estado: EstadoUsuario): string {
    if (estado === 'ACTIVO') {
      return 'status-active';
    }

    if (estado === 'BLOQUEADO') {
      return 'status-blocked';
    }

    return 'status-inactive';
  }

  private coincideConFiltros(usuario: Usuario): boolean {
    const coincideRol = this.filtroRol === 'TODOS' || usuario.rol === this.filtroRol;
    const coincideEstado = this.filtroEstado === 'TODOS' || usuario.estado === this.filtroEstado;

    return coincideRol && coincideEstado;
  }

  private compararUsuarios(primerUsuario: Usuario, segundoUsuario: Usuario): number {
    let resultado: number;

    if (this.ordenUsuarios === 'ROL') {
      resultado = this.obtenerEtiquetaRol(primerUsuario.rol).localeCompare(
        this.obtenerEtiquetaRol(segundoUsuario.rol),
        'es',
      );
    } else if (this.ordenUsuarios === 'ESTADO') {
      resultado = this.obtenerEtiquetaEstado(primerUsuario.estado).localeCompare(
        this.obtenerEtiquetaEstado(segundoUsuario.estado),
        'es',
      );
    } else {
      resultado = primerUsuario.nombre.localeCompare(segundoUsuario.nombre, 'es');
    }

    return this.direccionOrden === 'ASC' ? resultado : resultado * -1;
  }
}
