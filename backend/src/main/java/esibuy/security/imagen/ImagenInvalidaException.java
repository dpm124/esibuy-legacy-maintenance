
package esibuy.security.imagen;

/**
 * Excepción utilizada cuando una imagen no cumple las
 * restricciones de seguridad establecidas por ESIBuy.
 *
 * <p>Permite identificar los errores de validación de imágenes,
 * como formatos no permitidos, tamaños excesivos, dimensiones
 * incorrectas o contenido de imagen inválido.</p>
 *
 * <p>Esta excepción debe utilizarse exclusivamente para
 * errores atribuibles al archivo proporcionado por el usuario.
 * Los errores internos de procesamiento o almacenamiento
 * deben gestionarse por separado.</p>
 */
public class ImagenInvalidaException extends RuntimeException {

    /**
     * Crea una excepción con un mensaje que describe
     * el motivo por el que la imagen ha sido rechazada.
     *
     * @param mensaje descripción del error de validación
     */
    public ImagenInvalidaException(String mensaje) {
        super(mensaje);
    }
}
