// ============================================================
// ESIBuy — Pedidos y valoraciones de la demo (HU-19, HU-39 a HU-46)
//
// Qué deja en la base de datos:
//   1. Dos pedidos PAGADOS de Álex, el cliente fijo, que todavía se pueden cancelar:
//        - Pedido A, del vendedor 1 (Carlos): Teclado mecánico + Auriculares Bluetooth. Es el que se tramita y
//          se recibe en la demo: al confirmar la recepción, Álex ya puede valorar esos dos productos.
//        - Pedido B, del vendedor 2 (Héctor): Balón de fútbol + Zapatillas de running. Es el que se cancela.
//   2. Pedidos FINALIZADOS de Laura, Pablo y Carlos (cliente premium) con productos de varios vendedores, y las
//      valoraciones de esos clientes. Se valora un tercio de los productos (11 de 33), entre ellos el teclado,
//      el balón de fútbol y los auriculares, así que Álex verá una media ya hecha al valorarlos.
//
// Requisitos: haber ejecutado antes los scripts 004, 005, 006 y 008-datos-prueba-parte-5.js (usuarios, productos,
// y las direcciones y métodos de pago de los clientes).
//
// Se puede repetir: primero borra los pedidos y las valoraciones de esos cuatro clientes (y devuelve el stock de
// los pagados o tramitados que borra) y después los vuelve a crear.
//
// Los pedidos pagados de Álex usan su dirección "Calle Cervantes" y su método PayPal. Mientras sigan pagados, esa
// dirección y ese método no se pueden modificar ni eliminar (HU-08 y HU-09): para esa parte de la demo hay que usar
// sus otras direcciones y métodos de pago.
// ============================================================
(() => {
  db = db.getSiblingDB("esibuy");

  // ---------- Quién compra y quién valora ----------
  const CUENTAS = {
    Alex: { rol: "CLIENTE", nombre: "Álex" },
    Laura: "laura.cliente@esibuy.com",
    Pablo: "pablo.cliente@esibuy.com",
    CarlosPremium: "carlos.premium@esibuy.com"
  };

  // ---------- Valoraciones: producto → estrellas (1 a 5) que da cada comprador ----------
  // Los productos son un tercio de los que hay. Álex no valora ninguno: lo hará él en la demo.
  const VALORACIONES = {
    "Teclado mecánico": { Laura: 5, Pablo: 4, CarlosPremium: 4 },
    "Auriculares Bluetooth": { Laura: 4, Pablo: 5, CarlosPremium: 3 },
    "Balón de fútbol profesional": { Laura: 4, Pablo: 5, CarlosPremium: 5 },
    "Monitor 24 pulgadas": { Laura: 5, Pablo: 3 },
    "Altavoz Bluetooth": { Pablo: 4, CarlosPremium: 5 },
    "Lámpara de escritorio": { Laura: 3, CarlosPremium: 4 },
    "Lámpara de techo LED": { Pablo: 5 },
    "Zapatillas de running": { Laura: 4, Pablo: 4, CarlosPremium: 3 },
    "Esterilla de yoga antideslizante": { Laura: 5, Pablo: 3 },
    "Don Quijote de la Mancha": { Laura: 5, Pablo: 5, CarlosPremium: 4 },
    "Harry Potter y la piedra filosofal": { Laura: 4, CarlosPremium: 5 }
  };

  // ---------- Dirección y método de pago que copia cada pedido ----------
  // Se buscan entre los guardados del cliente. Carlos (premium) no tiene ninguno guardado: sus pedidos llevan una
  // copia escrita aquí, que es lo que guarda un pedido de todos modos.
  const ENTREGA = {
    Alex: { direccion: { calle: "Calle Cervantes" }, metodo: { codigoTipo: "PAYPAL" } },
    Laura: { direccion: { calle: "Calle Toledo" }, metodo: { codigoTipo: "VISA", ultimosDigitos: "4242" } },
    Pablo: { direccion: { calle: "Avenida de España" }, metodo: { codigoTipo: "VISA", ultimosDigitos: "4242" } }
  };
  const HORA = 60 * 60 * 1000;
  const DIA = 24 * HORA;
  const hace = (dias) => new Date(Date.now() - dias * DIA);
  const mas = (fecha, horas) => new Date(fecha.getTime() + horas * HORA);

  const buscarUsuario = (cuenta) => {
    const usuario = db.usuarios.findOne(typeof cuenta === "string" ? { email: cuenta } : cuenta);
    if (usuario === null) throw new Error("No existe el usuario: " + JSON.stringify(cuenta));
    return usuario;
  };
  const compradores = {};
  Object.entries(CUENTAS).forEach(([clave, cuenta]) => {
    const usuario = buscarUsuario(cuenta);
    const cliente = db.clientes.findOne({ usuarioId: usuario._id.toHexString() });
    compradores[clave] = { id: usuario._id, hex: usuario._id.toHexString(), premium: cliente.tipoCliente === "PREMIUM" };
  });

  const producto = (nombre) => {
    const encontrado = db.productos.findOne({ nombre });
    if (encontrado === null) throw new Error("No existe el producto: " + nombre);
    return encontrado;
  };

  // ---------- Limpieza: deja los cuatro clientes sin pedidos ni valoraciones para volver a crearlos ----------
  const idsCompradores = Object.values(compradores).map((comprador) => comprador.id);
  db.pedidos.find({ clienteId: { $in: idsCompradores } }).toArray()
    .filter((pedido) => pedido.estado === "PAGADO" || pedido.estado === "TRAMITADO")
    .forEach((pedido) => pedido.lineas.forEach((linea) =>
      db.productos.updateOne({ _id: linea.productoId }, { $inc: { stock: NumberInt(linea.cantidad) } })));
  db.pedidos.deleteMany({ clienteId: { $in: idsCompradores } });
  db.valoraciones.deleteMany({ clienteId: { $in: idsCompradores } });

  // ---------- Cómo se construye un pedido (igual que el backend) ----------
  // Copia de la dirección: sin su id ni su usuario y con la descripción "calle, número, código postal, ciudad"
  const copiarDireccion = (direccion) => {
    const { _id, usuarioId, ...resto } = direccion;
    return {
      ...resto,
      descripcion: [direccion.calle, direccion.numero, direccion.codigoPostal, direccion.ciudad]
        .filter((dato) => dato !== null && dato !== undefined).join(", ")
    };
  };
  const entregaDe = (clave) => {
    if (clave === "CarlosPremium") {
      return {
        direccion: copiarDireccion({ calle: "Calle Real", numero: "5", pisoPuerta: null, codigoPostal: "13001",
          ciudad: "Ciudad Real", provincia: "Ciudad Real", fechaCreacion: hace(90) }),
        metodo: { metodoPagoId: new ObjectId(), tipo: "Mastercard", ultimosDigitos: "5454" }
      };
    }
    const { direccion, metodo } = ENTREGA[clave];
    const guardada = db.direcciones.findOne({ usuarioId: compradores[clave].hex, ...direccion });
    const guardado = db.metodosPago.findOne({ usuarioId: compradores[clave].hex, ...metodo });
    if (guardada === null || guardado === null) {
      throw new Error("A " + clave + " le faltan direcciones o métodos de pago: ejecuta antes el script 008.");
    }
    return {
      direccion: copiarDireccion(guardada),
      metodo: { metodoPagoId: guardado._id, tipo: guardado.tipo, ultimosDigitos: guardado.ultimosDigitos ?? null }
    };
  };

  // Subtotal en céntimos, con el redondeo del backend (mitad hacia arriba)
  const subtotalCentimos = (precio, descuento, cantidad) =>
    Math.floor((Math.round(precio * 100) * (100 - descuento) * cantidad + 50) / 100);
  // El descuento premium se suma al normal, con tope del 100 %
  const descuentoAplicado = (item, premium) =>
    Math.min(100, (item.descuento || 0) + (premium ? item.descuentoPremium || 0 : 0));

  const crearPedido = (clave, nombresDeProductos, estado, fechas) => {
    const entrega = entregaDe(clave);
    let totalCentimos = 0;
    const lineas = nombresDeProductos.map((nombre) => {
      const item = producto(nombre);
      const descuento = descuentoAplicado(item, compradores[clave].premium);
      totalCentimos += subtotalCentimos(item.precio, descuento, 1);
      return {
        productoId: item._id,
        vendedorId: item.vendedorId,
        nombre: item.nombre,
        imagen: item.imagen ?? null,
        precioUnitario: Double(item.precio),
        descuentoAplicado: Double(descuento),
        cantidad: NumberInt(1)
      };
    });
    if (new Set(lineas.map((linea) => linea.vendedorId.toHexString())).size !== 1) {
      throw new Error("Un pedido solo puede llevar productos de un vendedor: " + nombresDeProductos.join(", "));
    }
    // Los pedidos pagados o tramitados ya han descontado el stock, y por eso cancelarlos lo devuelve
    if (estado === "PAGADO" || estado === "TRAMITADO") {
      lineas.forEach((linea) => {
        const resultado = db.productos.updateOne(
          { _id: linea.productoId, stock: { $gte: 1 } }, { $inc: { stock: NumberInt(-1) } });
        if (resultado.matchedCount !== 1) throw new Error("Sin stock para el pedido de prueba: " + linea.nombre);
      });
    }
    db.pedidos.insertOne({
      clienteId: compradores[clave].id,
      vendedorId: lineas[0].vendedorId,
      estado,
      lineas,
      direccionEnvio: entrega.direccion,
      metodoPago: entrega.metodo,
      total: Double(totalCentimos / 100),
      fechaCreacion: fechas.creacion,
      fechaPago: fechas.pago ?? null,
      fechaTramitacion: fechas.tramitacion ?? null,
      fechaFinalizacion: fechas.finalizacion ?? null,
      fechaCancelacion: null
    });
  };

  // ---------- 1. Los dos pedidos pagados de Álex ----------
  const creacionA = new Date(Date.now() - 6 * HORA);
  const creacionB = new Date(Date.now() - 3 * HORA);
  crearPedido("Alex", ["Teclado mecánico", "Auriculares Bluetooth"], "PAGADO",
    { creacion: creacionA, pago: mas(creacionA, 0.2) });
  crearPedido("Alex", ["Balón de fútbol profesional", "Zapatillas de running"], "PAGADO",
    { creacion: creacionB, pago: mas(creacionB, 0.2) });

  // ---------- 2. Pedidos finalizados y valoraciones del resto ----------
  // Una valoración exige un pedido FINALIZADO del mismo cliente con ese producto: se agrupan los productos
  // valorados de cada comprador por vendedor y cada grupo es un pedido.
  const grupos = {};
  Object.entries(VALORACIONES).forEach(([nombre, estrellas]) => {
    const vendedorHex = producto(nombre).vendedorId.toHexString();
    Object.keys(estrellas).forEach((clave) => {
      const grupo = clave + "|" + vendedorHex;
      grupos[grupo] = grupos[grupo] || { clave, productos: [], finalizacion: null };
      grupos[grupo].productos.push(nombre);
    });
  });
  Object.values(grupos).forEach((grupo, posicion) => {
    const creacion = hace(40 - posicion * 2);
    grupo.finalizacion = mas(creacion, 96);
    crearPedido(grupo.clave, grupo.productos, "FINALIZADO", {
      creacion, pago: mas(creacion, 1), tramitacion: mas(creacion, 24), finalizacion: grupo.finalizacion
    });
  });
  Object.entries(VALORACIONES).forEach(([nombre, estrellas]) => {
    const item = producto(nombre);
    Object.entries(estrellas).forEach(([clave, puntuacion], orden) => {
      const grupo = grupos[clave + "|" + item.vendedorId.toHexString()];
      db.valoraciones.insertOne({
        productoId: item._id,
        clienteId: compradores[clave].id,
        puntuacion: NumberInt(puntuacion),
        fecha: mas(grupo.finalizacion, 24 + orden * 5)
      });
    });
  });

  // ---------- Resumen ----------
  const media = (nombre) => {
    const notas = db.valoraciones.find({ productoId: producto(nombre)._id }).toArray().map((v) => v.puntuacion);
    return (notas.reduce((suma, nota) => suma + nota, 0) / notas.length).toFixed(2) + " (" + notas.length + " valoraciones)";
  };
  print("PEDIDOS Y VALORACIONES OK");
  print("Pedidos de Álex: " + db.pedidos.countDocuments({ clienteId: compradores.Alex.id, estado: "PAGADO" }) + " pagados");
  print("Pedidos finalizados del resto: " + db.pedidos.countDocuments({ estado: "FINALIZADO" }));
  print("Productos valorados: " + Object.keys(VALORACIONES).length + " de " + db.productos.countDocuments()
    + " (" + db.valoraciones.countDocuments() + " valoraciones en total)");
  ["Teclado mecánico", "Auriculares Bluetooth", "Balón de fútbol profesional"].forEach((nombre) =>
    print("  " + nombre + ": media " + media(nombre)));
})();