Reunión Preparación Inception   
Día: Viernes 18/09	  
Duración: 16:00 \- 17:25 

Output de la reunión:

1\. ¿Qué funcionalidades deben tener mayor prioridad en el Product Backlog?  
2\. ¿Qué navegadores/versiones debemos soportar? ¿Nos centramos en uno (p. ej. Chrome) o cobertura completa?  
3\. Al hablar de sistema "escalable", ¿qué volumen aproximado se espera (usuarios, productos, pedidos, concurrencia)?  
4\. ¿Qué categorías de producto tendrá la plataforma?  
5\. ¿Es un modelo tipo eBay (cualquier usuario puede convertirse en vendedor) o tipo tienda con vendedores fijos que suben productos (modelo Amazon con vendedores aprobados)?  
6\. ¿Qué diferencia funcional hay entre cliente Premium y Estándar?  
7\. ¿El registro es siempre como cliente, o existe también alta de vendedores?  
8\. ¿Quién da de alta a un vendedor: él mismo, un admin, o hay proceso de aprobación?  
9\. ¿Un usuario puede tener varios roles simultáneamente?  
10\. ¿Qué datos son obligatorios en el perfil de usuario?  
11\. ¿Qué preferencias puede configurar un usuario?  
12\. ¿La conversión de Estándar a Premium implica pago o suscripción a modelar?  
13\. ¿Existen formularios/flujos de registro distintos según el rol, o un único formulario para todos?  
14\. ¿Qué información obligatoria debe tener un producto?  
15\. ¿Existen variantes de producto (talla, color...) o cada combinación es un producto independiente?  
16\. ¿Qué diferencia hay entre "sin stock", "desactivado" y "eliminado"?  
17\. Eliminar un producto: ¿borrado físico o lógico?  
18\. Si se elimina un producto que aparece en pedidos históricos, ¿se conserva su información?  
19\. ¿Cómo funcionan las ofertas (descuento %, precio fijo, fechas de inicio/fin)?  
20\. Además de los filtros, ¿el listado debe poder ordenarse? ¿Por qué criterios?  
21\. ¿Quién gestiona las categorías de producto: el administrador o el vendedor?  
22\. ¿Puede un mismo producto (catálogo) ser vendido por varios vendedores distintos (como en Amazon), o cada producto pertenece a un único vendedor?  
23\. ¿El carrito se conserva entre sesiones?  
24\. ¿En qué momento se reserva/descuenta el stock: al añadir al carrito, al iniciar checkout o al confirmar el pedido?  
25\. ¿Qué ocurre si el stock cambia mientras el producto está en el carrito?  
26\. ¿Un pedido puede incluir productos de distintos vendedores?  
27\. Si es así, ¿se genera un único pedido o un pedido/subpedido por vendedor?  
28\. ¿Qué métodos de pago debe ofrecer ESIBuy?  
29\. ¿Se integra una pasarela de pago real (p. ej. Stripe) o se simula?  
30\. ¿Qué información se muestra tras un pago aceptado/rechazado y qué ocurre con el pedido en cada caso?  
31\. ¿Cuáles son los estados posibles de un pedido y las transiciones entre ellos?  
32\. ¿Hasta qué estado puede cancelar un cliente un pedido?  
33\. Al cancelar, ¿se repone el stock? ¿Cambia el estado del pago/hay reembolso?  
34\. ¿Quién actualiza el estado del envío (vendedor, admin, sistema, servicio externo)?  
35\. ¿Se integra un transportista/sistema externo o el cambio de estado es manual (vendedor/admin)?  
36\. ¿Qué información de seguimiento debe ver el cliente?  
37\. ¿Puede el usuario crear múltiples listas de deseos?  
38\. ¿Cómo es una valoración?  
39\. ¿Una valoración puede editarse o eliminarse después?  
40\. ¿Puede el vendedor responder públicamente a una valoración?  
41\. ¿Qué acciones exactas puede hacer el vendedor sobre un pedido asociado a sus productos?  
42\. ¿Qué estadísticas concretas necesita el vendedor?¿Formato?  
43\. ¿Qué implica exactamente gestionar vendedores/usuarios para el administrador?  
44\. Al bloquear un usuario, ¿pierde la sesión inmediatamente? ¿Puede seguir teniendo pedidos activos?  
45\. Eliminar un usuario: ¿borrado físico o lógico?  
46\. ¿Qué información de vendedores puede consultar el admin en modo solo lectura?  
47\. ¿Qué es una "incidencia"? ¿Quién la crea, qué contiene, qué estados tiene?  
48\. ¿Qué elementos forman parte de la "configuración general de la plataforma"?  
49\. ¿Qué requisitos de duración/expiración de sesión debemos cumplir?  
50\. Dado que el login es solo usuario/contraseña, ¿cómo se determina y asigna el rol (admin/vendedor/cliente) del usuario?--existen diferentes accesos/ registros dependiendo del rol, o es un solo form y ya? 