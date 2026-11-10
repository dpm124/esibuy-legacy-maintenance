import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { DialogoConfirmacionComponent } from '../../../components/dialogo-confirmacion/dialogo-confirmacion.component';
import { VentanaModalComponent } from '../../../components/ventana-modal/ventana-modal.component';
import { CategoriaService } from '../../../services/tienda/categoria.service';
import { Categoria, DatosCategoria } from '../../../types/categoria';
import { FormularioCategoriaComponent } from './formulario-categoria/formulario-categoria.component';

export type CampoOrden = 'nombre' | 'descripcion';
export type DireccionOrden = 'asc' | 'desc';
export type Ventana = 'ninguna' | 'formulario' | 'detalle' | 'borrado';

const MENSAJE_SIN_CONEXION = 'No se ha podido conectar con el servidor. Inténtalo de nuevo más tarde.';

@Component({
  selector: 'app-categorias',
  imports: [DatePipe, VentanaModalComponent, DialogoConfirmacionComponent, FormularioCategoriaComponent],
  templateUrl: './categorias.component.html',
  styleUrl: './categorias.component.scss',
})
export class CategoriasComponent implements OnInit {
  private readonly categoriaService = inject(CategoriaService);

  protected readonly categorias = signal<Categoria[]>([]);
  protected readonly cargando = signal(true);
  protected readonly busqueda = signal('');
  protected readonly orden = signal<{ campo: CampoOrden; direccion: DireccionOrden }>({
    campo: 'nombre',
    direccion: 'asc',
  });
  protected readonly categoriasVisibles = computed(() =>
    ordenar(filtrarPorNombre(this.categorias(), this.busqueda()), this.orden().campo, this.orden().direccion),
  );

  protected readonly ventana = signal<Ventana>('ninguna');
  /** Categoría sobre la que se abre la ventana (null en el alta). */
  protected readonly seleccionada = signal<Categoria | null>(null);
  protected readonly enviando = signal(false);
  protected readonly errorFormulario = signal('');
  protected readonly mensajeExito = signal('');
  protected readonly mensajeError = signal('');

  ngOnInit(): void {
    this.categoriaService.listarCategorias().subscribe({
      next: (categorias) => {
        this.categorias.set(categorias);
        this.cargando.set(false);
      },
      error: () => {
        this.mensajeError.set(MENSAJE_SIN_CONEXION);
        this.cargando.set(false);
      },
    });
  }

  buscar(texto: string): void {
    this.busqueda.set(texto);
  }

  ordenarPor(campo: CampoOrden): void {
    const actual = this.orden();
    const direccion: DireccionOrden = actual.campo === campo && actual.direccion === 'asc' ? 'desc' : 'asc';
    this.orden.set({ campo, direccion });
  }

  ordenAccesible(campo: CampoOrden): 'ascending' | 'descending' | 'none' {
    const actual = this.orden();
    if (actual.campo !== campo) {
      return 'none';
    }
    return actual.direccion === 'asc' ? 'ascending' : 'descending';
  }

  abrirAlta(): void {
    this.abrirVentana('formulario', null);
  }

  abrirEdicion(categoria: Categoria): void {
    this.abrirVentana('formulario', categoria);
  }

  verDetalle(categoria: Categoria): void {
    this.abrirVentana('detalle', categoria);
  }

  pedirBorrado(categoria: Categoria): void {
    this.abrirVentana('borrado', categoria);
  }

  cerrarVentana(): void {
    this.ventana.set('ninguna');
    this.seleccionada.set(null);
    this.errorFormulario.set('');
    this.enviando.set(false);
  }

  guardar(datos: DatosCategoria): void {
    const editada = this.seleccionada();
    this.enviando.set(true);
    this.errorFormulario.set('');
    const peticion = editada
      ? this.categoriaService.actualizarCategoria(editada.id, datos)
      : this.categoriaService.crearCategoria(datos);

    peticion.subscribe({
      next: (guardada) => {
        this.categorias.update((lista) => [...lista.filter((c) => c.id !== guardada.id), guardada]);
        this.avisar(`Categoría «${guardada.nombre}» ${editada ? 'actualizada' : 'creada'} correctamente.`);
        this.cerrarVentana();
      },
      error: (respuesta: HttpErrorResponse) => {
        this.errorFormulario.set(obtenerMensajeError(respuesta, 'No se ha podido guardar la categoría.'));
        this.enviando.set(false);
      },
    });
  }

  confirmarBorrado(): void {
    const categoria = this.seleccionada();
    if (!categoria) {
      return;
    }
    this.enviando.set(true);
    this.categoriaService.eliminarCategoria(categoria.id).subscribe({
      next: () => {
        this.categorias.update((lista) => lista.filter((c) => c.id !== categoria.id));
        this.avisar(`Categoría «${categoria.nombre}» borrada correctamente.`);
        this.cerrarVentana();
      },
      error: (respuesta: HttpErrorResponse) => {
        this.mensajeExito.set('');
        this.mensajeError.set(obtenerMensajeError(respuesta, 'No se ha podido borrar la categoría.'));
        this.cerrarVentana();
      },
    });
  }

  private abrirVentana(ventana: Ventana, categoria: Categoria | null): void {
    this.mensajeExito.set('');
    this.mensajeError.set('');
    this.errorFormulario.set('');
    this.seleccionada.set(categoria);
    this.ventana.set(ventana);
  }

  private avisar(mensaje: string): void {
    this.mensajeError.set('');
    this.mensajeExito.set(mensaje);
  }
}

/** Sin distinguir mayúsculas ni tildes: "electronica" encuentra "Electrónica". */
function normalizar(texto: string): string {
  return texto.normalize('NFD').replace(/[̀-ͯ]/g, '').toLowerCase().trim();
}

function filtrarPorNombre(categorias: Categoria[], busqueda: string): Categoria[] {
  const buscado = normalizar(busqueda);
  return buscado ? categorias.filter((c) => normalizar(c.nombre).includes(buscado)) : categorias;
}

function ordenar(categorias: Categoria[], campo: CampoOrden, direccion: DireccionOrden): Categoria[] {
  const signo = direccion === 'asc' ? 1 : -1;
  return [...categorias].sort(
    (a, b) => signo * (a[campo] ?? '').localeCompare(b[campo] ?? '', 'es', { sensitivity: 'base' }),
  );
}

function obtenerMensajeError(respuesta: HttpErrorResponse, porDefecto: string): string {
  if (respuesta.status === 0) {
    return MENSAJE_SIN_CONEXION;
  }
  return respuesta.error?.mensaje ?? porDefecto;
}
