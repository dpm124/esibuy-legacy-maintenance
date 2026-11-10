package esibuy.tienda.dto;

import java.util.List;

public record ListaProductosRespuesta(
    String id,
    String nombre,
    boolean esFavoritos,
    List<String> productosId
) {}