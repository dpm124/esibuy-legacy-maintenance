package esibuy.tienda.dto;

import java.util.List;

/**
 * Qué: Respuesta de la cesta del cliente (HU-39), agrupada por tienda.
 * Para qué: Que el frontend pinte un bloque por tienda y el contador global de la cabecera.
 * Cómo: Lista de CestaTiendaDto más la suma de artículos de todas las tiendas.
 */
public record CestaRespuestaDto(List<CestaTiendaDto> tiendas, int numeroArticulos) {
}