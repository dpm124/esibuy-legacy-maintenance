// ESIBuy · Datos de prueba (2/3). Espera a ver "DATOS 2 OK".
(() => {
  db = db.getSiblingDB("esibuy");
  const ahora = new Date();
  const idUsuario = (email) => db.usuarios.findOne({ email: email })._id;
  // Las cuentas con correo real se buscan por rol y nombre (el correo solo se escribe en el script 1)
  const idUsuarioReal = (rol, nombre) => db.usuarios.findOne({ rol, nombre })._id;
  const idDe = (cuenta) => (cuenta.email ? idUsuario(cuenta.email) : idUsuarioReal(cuenta.rol, cuenta.nombre));
  const idCategoria = (nombre) => db.categorias.findOne({ nombre: nombre })._id;

  // ---------- Administradores (usuarioId como ObjectId) ----------
  [
    { email: "ana.admin@esibuy.com", sede: "Ciudad Real" },
    { rol: "ADMIN", nombre: "Luis", sede: null }
  ].forEach((a) => {
    db.administradores.insertOne({ usuarioId: idDe(a), sede: a.sede, fechaIncorporacion: ahora });
  });

  // ---------- Vendedores (usuarioId y categoria se guardan como texto, como pide el validador) ----------
  [
    { rol: "VENDEDOR", nombre: "Carlos", nombreComercial: "TechStore Carlos", categoria: "Informática", dni: "20000001C", telefono: "698765432" },
    { email: "sonia.vendedor@esibuy.com", nombreComercial: "Hogar Sonia", categoria: "Hogar", dni: "20000002D", telefono: "611223344" },
    { rol: "VENDEDOR", nombre: "Héctor", nombreComercial: "Deportes Héctor", categoria: "Deportes", dni: "20000003E", telefono: "622334455" },
    { email: "marta.vendedor@esibuy.com", nombreComercial: "Librería Marta", categoria: "Libros", dni: "20000004F", telefono: "633112233" },
    { email: "ricardo.vendedor@esibuy.com", nombreComercial: "Joyería Ricardo", categoria: "Relojes y joyería", dni: "20000005G", telefono: "644556677" }
  ].forEach((v) => {
    db.vendedores.insertOne({
      usuarioId: idDe(v).toHexString(),
      nombreComercial: v.nombreComercial,
      categoria: idCategoria(v.categoria).toHexString(),
      dni: v.dni,
      telefono: v.telefono
    });
  });

  // ---------- Clientes ----------
  [
    { email: "laura.cliente@esibuy.com", tipoCliente: "NORMAL", nacimiento: "1998-05-14", dni: "30000001F", telefono: "612345678" },
    { email: "pablo.cliente@esibuy.com", tipoCliente: "NORMAL", nacimiento: "2000-08-21", dni: "30000002G", telefono: null },
    { rol: "CLIENTE", nombre: "Álex", tipoCliente: "NORMAL", nacimiento: "1995-02-10", dni: "30000003H", telefono: "633445566" },
    { email: "carlos.premium@esibuy.com", tipoCliente: "PREMIUM", nacimiento: "1992-11-30", dni: "30000004J", telefono: null }
  ].forEach((c) => {
    db.clientes.insertOne({
      usuarioId: idDe(c).toHexString(),
      fechaNacimiento: new Date(c.nacimiento),
      tipoCliente: c.tipoCliente,
      dni: c.dni,
      telefono: c.telefono
    });
  });

  print("DATOS 2 OK: " + db.administradores.countDocuments() + " administradores, " + db.vendedores.countDocuments()
    + " vendedores, " + db.clientes.countDocuments() + " clientes");
})();