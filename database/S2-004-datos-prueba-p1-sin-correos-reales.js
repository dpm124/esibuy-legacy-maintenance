// ESIBuy · Datos de prueba (1/3). Contraseña de todos: Esibuy2026. Espera a ver "DATOS 1 OK".
(() => {
  db = db.getSiblingDB("esibuy");
  const ahora = new Date();

  // ---------- CORREOS REALES: lo único que hay que cambiar en todos los scripts ----------
  // Los cuatro deben ser distintos y poder recibir correo. Con Gmail u Outlook basta una sola bandeja de entrada:
  // "tucorreo+admin@gmail.com" y "tucorreo+cliente@gmail.com" llegan los dos a "tucorreo@gmail.com".
  //   - CORREO_ADMIN:         administrador ya activo (recibe el código del tercer factor al entrar).
  //   - CORREO_CLIENTE_FIJO:  cliente NORMAL ya preparado, con direcciones y métodos de pago de ejemplo.
  //   - CORREO_VENDEDOR_1/2:  dos vendedores con sus productos.
  // El cliente que se crea sobre la marcha en la presentación necesita además otro correo real, distinto de estos.
  const CORREO_ADMIN = "admin@gmail.com";
  const CORREO_CLIENTE_FIJO = "cliente@alu.uclm.es";
  const CORREO_VENDEDOR_1 = "v1@gmail.com";
  const CORREO_VENDEDOR_2 = "v2@gmail.com";

  // El login busca el correo en minúsculas, así que se guarda en minúsculas. Si falta cambiar alguno, el script
  // se para antes de borrar nada.
  const correosReales = [CORREO_ADMIN, CORREO_CLIENTE_FIJO, CORREO_VENDEDOR_1, CORREO_VENDEDOR_2]
    .map((correo) => correo.trim().toLowerCase());
  if (correosReales.some((correo) => correo.startsWith("cambiar"))) {
    throw new Error("Cambia los cuatro correos CAMBIAR... del principio del script. No se ha borrado nada.");
  }
  if (new Set(correosReales).size !== correosReales.length) {
    throw new Error("Los cuatro correos reales tienen que ser distintos. No se ha borrado nada.");
  }
  const [correoAdmin, correoClienteFijo, correoVendedor1, correoVendedor2] = correosReales;

  // Se vacían las colecciones para poder repetir el script sin duplicados (la estructura no se toca)
  ["sesiones", "productos", "clientes", "vendedores", "administradores", "usuarios", "categorias", "configuraciones_totp"]
    .forEach((coleccion) => db.getCollection(coleccion).deleteMany({}));

  // ---------- Categorías ----------
  db.categorias.insertMany([
    { nombre: "Audio y sonido", descripcion: "Auriculares, altavoces y equipos de música.", fechaCreacion: ahora },
    { nombre: "Informática", descripcion: "Ordenadores, periféricos y accesorios.", fechaCreacion: ahora },
    { nombre: "Hogar", descripcion: "Artículos para la casa y decoración.", fechaCreacion: ahora },
    { nombre: "Deportes", descripcion: "Material deportivo y ropa técnica.", fechaCreacion: ahora },
    { nombre: "Juguetes", descripcion: "Juegos y juguetes para todas las edades.", fechaCreacion: ahora },
    { nombre: "Moda", descripcion: "Ropa, calzado y complementos.", fechaCreacion: ahora },
    { nombre: "Cocina", descripcion: "Pequeños electrodomésticos y menaje.", fechaCreacion: ahora },
    { nombre: "Libros", descripcion: "Novelas, ensayos y libros de texto.", fechaCreacion: ahora },
    { nombre: "Papelería", descripcion: "Material de oficina y escolar.", fechaCreacion: ahora },
    { nombre: "Relojes y joyería", descripcion: "Relojes, joyas y piezas de lujo.", fechaCreacion: ahora }
  ]);

  // ---------- Usuarios: [email, passwordHash (BCrypt de "Esibuy2026"), rol, estado, nombre, apellidos, imagen] ----------
  // Algunos llevan imagen y otros null, para poder probar ambos casos.
  db.usuarios.insertMany([
    ["ana.admin@esibuy.com", "$2a$10$JvKRzFC6JWBdVRWfusqn7ucn5xPsBQ/XC8fFzm6qj1iabW.6AegVS", "ADMIN", "ACTIVO", "Ana", "Gómez Ruiz", "/imagenes/usuarios/ana-admin.jpg"],
    [correoAdmin, "$2a$10$gfRyKtc.g2dxIKKPtkqf7OFY/yRia4f475gFBrptTCvauo/5uA6dm", "ADMIN", "ACTIVO", "Luis", "Martín Sanz", null],
    [correoVendedor1, "$2a$10$H/X6T20J/rOcueSoxN6LdOsVOf9ysDp1kTUyu.pQebCFaijAO6paW", "VENDEDOR", "ACTIVO", "Carlos", "Martínez Ruiz", "/imagenes/usuarios/carlos-vendedor.jpg"],
    ["sonia.vendedor@esibuy.com", "$2a$10$WFx5Y2oyiI1EDFVjojwRauRdzBAFBAcj..1BSnLwZ.sDzee6M60eq", "VENDEDOR", "ACTIVO", "Sonia", "Ortega Díaz", null],
    [correoVendedor2, "$2a$10$qTILP5BJXb.wGh58wHnVg.ZRwFP9zf18.0gIRTvE4BPOacvJwJEzW", "VENDEDOR", "ACTIVO", "Héctor", "Molina Gil", null],
    ["laura.cliente@esibuy.com", "$2a$10$bcoCZQYnPDS5hkXRpvnUtuSRDqQmX8Y5oqZ7uoKwAz2rc1JCbxmGi", "CLIENTE", "ACTIVO", "Laura", "García López", "/imagenes/usuarios/laura-cliente.jpg"],
    ["pablo.cliente@esibuy.com", "$2a$10$.uWkFrIPip4gXPlD7tQwoO125j3dT/10ix4pg902E4s7VrYQqB45u", "CLIENTE", "ACTIVO", "Pablo", "Sánchez Mora", "/imagenes/usuarios/pablo-cliente.jpg"],
    [correoClienteFijo, "$2a$10$cp.9RaEwdm6hJcMFk8RSv.Jy4ZnZL9DEjlNe5zQ/CfDYtdk/JrxOG", "CLIENTE", "ACTIVO", "Álex", "Martín Vega", "/imagenes/usuarios/pablo-cliente.jpg"],
    ["carlos.premium@esibuy.com", "$2a$10$Rg1l0zraU9ts9ZF1hKxOOOfEE52bZ4vInfvUhB7ver.8/rUfT0H9C", "CLIENTE", "BLOQUEADO", "Carlos", "Navarro León", null],
    ["marta.vendedor@esibuy.com", "$2a$10$H/X6T20J/rOcueSoxN6LdOsVOf9ysDp1kTUyu.pQebCFaijAO6paW", "VENDEDOR", "ACTIVO", "Marta", "Salas Prieto", "/imagenes/usuarios/marta-vendedor.jpg"],
    ["ricardo.vendedor@esibuy.com", "$2a$10$H/X6T20J/rOcueSoxN6LdOsVOf9ysDp1kTUyu.pQebCFaijAO6paW", "VENDEDOR", "ACTIVO", "Ricardo", "Fuentes Aranda", "/imagenes/usuarios/ricardo-vendedor.jpg"]
  ].map(([email, passwordHash, rol, estado, nombre, apellidos, imagen]) =>
    ({ email, passwordHash, rol, estado, tercerFactorCorreoHabilitado: rol === "ADMIN", nombre, apellidos, imagen,
      fechaRegistro: ahora })));

  print("DATOS 1 OK: " + db.categorias.countDocuments() + " categorías, " + db.usuarios.countDocuments() + " usuarios");
})();