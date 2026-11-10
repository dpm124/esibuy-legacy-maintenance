import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { URL_API } from '../comunes/api.config';

import { RegisterCliente } from '../../types/register-cliente';
import { RegisterVendedor } from '../../types/register-vendedor';

@Injectable({
  providedIn: 'root'
})
export class RegistroService {

  private readonly http = inject(HttpClient);

  private readonly apiUrl = `${URL_API}/registro`;

  registrarCliente(
    datos: RegisterCliente,
    imagen: File | null = null
  ): Observable<void> {
    const formData = this.crearFormData(datos, imagen);

    return this.http.post<void>(
      `${this.apiUrl}/cliente`,
      formData
    );
  }

  registrarVendedor(
    datos: RegisterVendedor,
    imagen: File | null = null
  ): Observable<void> {
    const formData = this.crearFormData(datos, imagen);

    return this.http.post<void>(
      `${this.apiUrl}/vendedor`,
      formData
    );
  }

  private crearFormData(
    datos: RegisterCliente | RegisterVendedor,
    imagen: File | null
  ): FormData {
    const formData = new FormData();

    // Datos del registro en formato JSON
    formData.append(
      'datos',
      new Blob(
        [JSON.stringify(datos)],
        { type: 'application/json' }
      )
    );

    // Imagen opcional
    if (imagen) {
      formData.append('imagen', imagen, imagen.name);
    }

    return formData;
  }
}
