package esibuy.tienda.model;

/*
Estados por los que pasa un pedido. EN_PROCESO es la cesta y la compra aún sin pagar (HU-39 y HU-40)
PAGADO, tras el pago (HU-41); TRAMITADO, cuando el vendedor lo envía (HU-46); FINALIZADO, cuando el
cliente confirma la recepción (HU-45); y CANCELADO, si el cliente lo cancela antes de tramitarlo (HU-44).
FINALIZADO y CANCELADO forman el historial del cliente (HU-42).
*/
public enum EstadoPedido {
    EN_PROCESO,
    PAGADO,
    TRAMITADO,
    FINALIZADO,
    CANCELADO
}