/**
 * HU-05: provincias españolas y el número con el que empiezan sus códigos postales
 * (por ejemplo, todos los de Ciudad Real empiezan por 13). Sirve para el desplegable "Provincia"
 * y para rellenarlo solo al escribir el código postal.
 */
export interface Provincia {
  /** Dos primeras cifras de los códigos postales de la provincia. */
  codigo: string;
  nombre: string;
}

/** Mismo patrón que el backend (DireccionPeticion): 5 cifras y las dos primeras entre 01 y 52. */
export const PATRON_CODIGO_POSTAL = /^(?:0[1-9]|[1-4]\d|5[0-2])\d{3}$/;

// Ordenadas por su código (el orden oficial). El desplegable las muestra por orden alfabético.
const PROVINCIAS_POR_CODIGO: readonly Provincia[] = [
  { codigo: '01', nombre: 'Álava' },
  { codigo: '02', nombre: 'Albacete' },
  { codigo: '03', nombre: 'Alicante' },
  { codigo: '04', nombre: 'Almería' },
  { codigo: '05', nombre: 'Ávila' },
  { codigo: '06', nombre: 'Badajoz' },
  { codigo: '07', nombre: 'Illes Balears' },
  { codigo: '08', nombre: 'Barcelona' },
  { codigo: '09', nombre: 'Burgos' },
  { codigo: '10', nombre: 'Cáceres' },
  { codigo: '11', nombre: 'Cádiz' },
  { codigo: '12', nombre: 'Castellón' },
  { codigo: '13', nombre: 'Ciudad Real' },
  { codigo: '14', nombre: 'Córdoba' },
  { codigo: '15', nombre: 'A Coruña' },
  { codigo: '16', nombre: 'Cuenca' },
  { codigo: '17', nombre: 'Girona' },
  { codigo: '18', nombre: 'Granada' },
  { codigo: '19', nombre: 'Guadalajara' },
  { codigo: '20', nombre: 'Gipuzkoa' },
  { codigo: '21', nombre: 'Huelva' },
  { codigo: '22', nombre: 'Huesca' },
  { codigo: '23', nombre: 'Jaén' },
  { codigo: '24', nombre: 'León' },
  { codigo: '25', nombre: 'Lleida' },
  { codigo: '26', nombre: 'La Rioja' },
  { codigo: '27', nombre: 'Lugo' },
  { codigo: '28', nombre: 'Madrid' },
  { codigo: '29', nombre: 'Málaga' },
  { codigo: '30', nombre: 'Murcia' },
  { codigo: '31', nombre: 'Navarra' },
  { codigo: '32', nombre: 'Ourense' },
  { codigo: '33', nombre: 'Asturias' },
  { codigo: '34', nombre: 'Palencia' },
  { codigo: '35', nombre: 'Las Palmas' },
  { codigo: '36', nombre: 'Pontevedra' },
  { codigo: '37', nombre: 'Salamanca' },
  { codigo: '38', nombre: 'Santa Cruz de Tenerife' },
  { codigo: '39', nombre: 'Cantabria' },
  { codigo: '40', nombre: 'Segovia' },
  { codigo: '41', nombre: 'Sevilla' },
  { codigo: '42', nombre: 'Soria' },
  { codigo: '43', nombre: 'Tarragona' },
  { codigo: '44', nombre: 'Teruel' },
  { codigo: '45', nombre: 'Toledo' },
  { codigo: '46', nombre: 'Valencia' },
  { codigo: '47', nombre: 'Valladolid' },
  { codigo: '48', nombre: 'Bizkaia' },
  { codigo: '49', nombre: 'Zamora' },
  { codigo: '50', nombre: 'Zaragoza' },
  { codigo: '51', nombre: 'Ceuta' },
  { codigo: '52', nombre: 'Melilla' },
];

/** Las 52 provincias en orden alfabético (sin distinguir tildes), para el desplegable. */
export const PROVINCIAS: readonly Provincia[] = [...PROVINCIAS_POR_CODIGO].sort((a, b) =>
  a.nombre.localeCompare(b.nombre, 'es'),
);

/**
 * Busca la provincia que corresponde a un código postal (por sus dos primeras cifras).
 *
 * @param codigoPostal código postal escrito por el cliente
 * @returns el nombre de la provincia, o null si el código postal todavía no es válido
 */
export function provinciaDelCodigoPostal(codigoPostal: string): string | null {
  const codigo = codigoPostal.trim();
  if (!PATRON_CODIGO_POSTAL.test(codigo)) {
    return null;
  }
  return PROVINCIAS_POR_CODIGO.find((provincia) => provincia.codigo === codigo.slice(0, 2))?.nombre ?? null;
}

/**
 * Número con el que empiezan los códigos postales de una provincia (Ciudad Real → "13").
 *
 * @param nombre nombre de la provincia, tal y como sale en el desplegable
 * @returns las dos cifras, o null si no es una provincia de la lista
 */
export function codigoDeProvincia(nombre: string): string | null {
  return PROVINCIAS_POR_CODIGO.find((provincia) => provincia.nombre === nombre)?.codigo ?? null;
}
