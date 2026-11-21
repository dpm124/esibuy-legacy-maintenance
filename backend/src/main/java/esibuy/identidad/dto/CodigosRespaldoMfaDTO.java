package esibuy.identidad.dto;

import java.util.List;

/**
 * Códigos de respaldo generados tras la vinculación exitosa del segundo factor.
 *
 * @param backupCodes códigos de un solo uso que debe guardar el usuario
 * @param mensaje texto informativo asociado a la operación
 */
public record CodigosRespaldoMfaDTO(
        List<String> backupCodes,
        String mensaje
) {
    public List<String> codigosRespaldo() {
        return backupCodes;
    }
}
