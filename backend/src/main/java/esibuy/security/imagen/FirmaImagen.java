package esibuy.security.imagen;

import java.util.Arrays;

/**
 * Detecta el formato real de una imagen a partir de su firma
 * binaria (magic numbers), sin fiarse de la extensión ni del
 * tipo MIME que declara el cliente.
 *
 * <p>Solo reconoce los formatos que ESIBuy admite: PNG y JPEG.
 * Cualquier otro contenido (ejecutables, scripts, PDF, ZIP...)
 * no tiene firma reconocida.</p>
 */
final class FirmaImagen {

    /** Firma de PNG: 89 50 4E 47 0D 0A 1A 0A. */
    private static final byte[] FIRMA_PNG = {
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    };

    /** Firma de JPEG: FF D8 FF. */
    private static final byte[] FIRMA_JPEG = {
            (byte) 0xFF, (byte) 0xD8, (byte) 0xFF
    };

    private FirmaImagen() {
    }

    /**
     * Qué: Identifica el formato de una imagen por sus primeros bytes.
     * Para qué: Rechazar ficheros que no son imágenes aunque se llamen .png o .jpg.
     * Cómo: Compara el inicio del contenido con las firmas de PNG y JPEG.
     *
     * @param bytes contenido completo del archivo
     * @return "png" o "jpeg"; null si la firma no es de un formato admitido
     */
    static String detectarFormato(byte[] bytes) {
        if (empiezaPor(bytes, FIRMA_PNG)) {
            return "png";
        }

        if (empiezaPor(bytes, FIRMA_JPEG)) {
            return "jpeg";
        }

        return null;
    }

    /**
     * Qué: Comprueba si un contenido empieza por una firma.
     * Para qué: Evitar errores con archivos más cortos que la firma.
     * Cómo: Exige longitud suficiente y compara solo esos bytes.
     */
    private static boolean empiezaPor(byte[] bytes, byte[] firma) {
        return bytes != null
                && bytes.length >= firma.length
                && Arrays.equals(bytes, 0, firma.length, firma, 0, firma.length);
    }
}
