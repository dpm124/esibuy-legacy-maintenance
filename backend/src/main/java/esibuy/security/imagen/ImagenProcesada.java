package esibuy.security.imagen;

import java.util.Arrays;
import java.util.Objects;

/**
 * Representa una imagen validada y procesada por el sistema
 * de seguridad de imágenes de ESIBuy.
 *
 * <p>Contiene los bytes de la imagen, su formato y sus
 * dimensiones. Se utilizan copias defensivas para evitar
 * modificaciones externas del contenido.</p>
 *
 * @param contenido bytes de la imagen procesada
 * @param formato formato de la imagen, como "jpeg" o "png"
 * @param ancho anchura de la imagen en píxeles
 * @param alto altura de la imagen en píxeles
 */
public record ImagenProcesada(
        byte[] contenido,
        String formato,
        int ancho,
        int alto
) {

    /**
     * Valida los datos de la imagen y protege su contenido
     * mediante una copia defensiva.
     */
    public ImagenProcesada {
        Objects.requireNonNull(contenido, "El contenido no puede ser nulo");
        Objects.requireNonNull(formato, "El formato no puede ser nulo");

        if (contenido.length == 0) {
            throw new IllegalArgumentException(
                    "El contenido de la imagen no puede estar vacio"
            );
        }

        if (formato.isBlank()) {
            throw new IllegalArgumentException(
                    "El formato de la imagen no puede estar vacio"
            );
        }

        if (ancho <= 0 || alto <= 0) {
            throw new IllegalArgumentException(
                    "Las dimensiones de la imagen deben ser positivas"
            );
        }

        contenido = contenido.clone();
    }

    /**
     * Devuelve una copia defensiva del contenido.
     *
     * @return copia de los bytes de la imagen
     */
    @Override
    public byte[] contenido() {
        return contenido.clone();
    }

    /**
     * Obtiene el tamaño de la imagen procesada.
     *
     * @return tamaño en bytes
     */
    public int tamanoBytes() {
        return contenido.length;
    }

    /**
     * Compara las imágenes por su contenido, formato
     * y dimensiones.
     *
     * @param objeto objeto con el que se compara
     * @return true si las imágenes son equivalentes
     */
    @Override
public boolean equals(Object objeto) {
    if (this == objeto) {
        return true;
    }

    if (!(objeto instanceof ImagenProcesada(
            byte[] otroContenido,
            String otroFormato,
            int otroAncho,
            int otroAlto))) {
        return false;
    }

    return Arrays.equals(contenido, otroContenido)
            && formato.equals(otroFormato)
            && ancho == otroAncho
            && alto == otroAlto;
}

    /**
     * Calcula el hash considerando el contenido del array,
     * el formato y las dimensiones.
     *
     * @return código hash de la imagen procesada
     */
    @Override
    public int hashCode() {
        int resultado = Arrays.hashCode(contenido);
        resultado = 31 * resultado + formato.hashCode();
        resultado = 31 * resultado + Integer.hashCode(ancho);
        resultado = 31 * resultado + Integer.hashCode(alto);
        return resultado;
    }

    /**
     * Devuelve una representación textual de la imagen
     * sin incluir sus bytes.
     *
     * @return descripción de la imagen procesada
     */
    @Override
    public String toString() {
        return "ImagenProcesada[" +
                "tamanoBytes=" + contenido.length +
                ", formato=" + formato +
                ", ancho=" + ancho +
                ", alto=" + alto +
                "]";
    }
}
