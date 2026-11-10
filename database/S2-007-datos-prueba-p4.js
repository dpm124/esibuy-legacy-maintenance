// ============================================================
// ESIBuy — Datos de prueba de los clientes: direcciones de envío y métodos de pago (HU-04, HU-05, HU-10 y HU-11)
//
// Con mongosh:  mongosh "mongodb://localhost:27017" --file database/S2-007-datos-prueba-p4.js
//
// Requisitos: haber ejecutado antes las partes 1 a 3 de datos de prueba (S2-004 a S2-006).
// Se puede repetir sin duplicar datos: antes de insertar borra los de prueba de cada cliente.
// Si se vuelve a cargar la parte 1 (los usuarios cambian de id), hay que repetir este script.
// Los datos asociados a identificadores antiguos no se eliminan automáticamente: consulta database/README.md.
//   - Laura:  3 direcciones y 7 métodos de pago (dos Visa, para probar que se puede repetir tipo).
//   - Pablo:  4 direcciones y 5 métodos de pago, para probar la compra con varias opciones.
//   - Álex:   el cliente NORMAL fijo de la demo (correo real del script 1), con los mismos datos que Pablo.
// Todos los números y correos son inventados.
// ============================================================
(() => {
  db = db.getSiblingDB("esibuy");

  const haceMinutos = (minutos) => new Date(Date.now() - minutos * 60 * 1000);

  // Borra los datos de prueba anteriores del cliente e inserta los nuevos. Devuelve false si el usuario no existe.
  // "cuenta" es el correo o, en las cuentas con correo real, { rol, nombre } (el correo solo está en el script 1)
  const cargarDatosDe = (cuenta, direcciones, metodosPago) => {
    const usuario = db.usuarios.findOne(typeof cuenta === "string" ? { email: cuenta } : cuenta);

    if (usuario === null) {
      print("AVISO: no existe " + JSON.stringify(cuenta) + ". No se insertaron sus datos.");
      return false;
    }

    const usuarioId = usuario._id.toHexString();

    db.direcciones.deleteMany({ usuarioId });
    db.metodosPago.deleteMany({ usuarioId });

    db.direcciones.insertMany(
      direcciones.map(({ minutos, ...direccion }) =>
        ({ usuarioId, ...direccion, fechaCreacion: haceMinutos(minutos) }))
    );
    db.metodosPago.insertMany(
      metodosPago.map(({ codigoTipo, tipo, minutos, ...datos }) =>
        ({ usuarioId, codigoTipo, tipo, ...datos, fechaCreacion: haceMinutos(minutos) }))
    );

    print(
      usuario.email + " (" + usuarioId + "): " +
      db.direcciones.countDocuments({ usuarioId }) + " direcciones y " +
      db.metodosPago.countDocuments({ usuarioId }) + " métodos de pago."
    );
    return true;
  };

  // ------------------------------------------------------------
  // LAURA: la dirección más reciente es Calle Toledo, y la Visa ···4242 la tarjeta más reciente
  // ------------------------------------------------------------
  const tituladaLaura = "Laura García López";

  cargarDatosDe(
    "laura.cliente@esibuy.com",
    [
      { calle: "Calle Mayor", numero: "25", pisoPuerta: "1º A", codigoPostal: "13500",
        ciudad: "Puertollano", provincia: "Ciudad Real", minutos: 30 },
      { calle: "Paseo de la Universidad", numero: "4", pisoPuerta: null, codigoPostal: "13071",
        ciudad: "Ciudad Real", provincia: "Ciudad Real", minutos: 20 },
      { calle: "Calle Toledo", numero: "12", pisoPuerta: "3º B", codigoPostal: "13001",
        ciudad: "Ciudad Real", provincia: "Ciudad Real", minutos: 10 }
    ],
    [
      // Titular ("Laura García López") e IBAN ("ES91 2100 0418 4502 0005 1332") cifrados con la clave de
      // desarrollo de application.properties. Si se usa otra clave, la lista enseña la cuenta como "•••• 1332".
      { codigoTipo: "CUENTA_BANCARIA", tipo: "Cuenta bancaria", ultimosDigitos: "1332", minutos: 70,
        titular: "cif:v1:w0D80CLleihV3IypcSWdsluDbRLFgBh9bRiuC/Upg2UZse0H5QlihRr/gnj8I5Xt",
        iban: "cif:v1:AKGuYg2imer2hduo00m1nE73WmTqoyXhfQQ2uZYl34Omn9aVVjT3rWe2MT+eLCEJZJRFJgcb1Wqe" },
      { codigoTipo: "PAYPAL", tipo: "PayPal", correo: "laura.garcia@example.com", minutos: 60 },
      { codigoTipo: "BIZUM", tipo: "Bizum", telefono: "+34 612 345 678", ultimosDigitos: "678", minutos: 50 },
      { codigoTipo: "GOOGLE_PAY", tipo: "Google Pay", correo: "laura.lopez@example.org", minutos: 40 },
      { codigoTipo: "MASTERCARD", tipo: "Mastercard", titular: tituladaLaura,
        ultimosDigitos: "5454", caducidad: "09/27", minutos: 30 },
      { codigoTipo: "VISA", tipo: "Visa", titular: tituladaLaura,
        ultimosDigitos: "1881", caducidad: "03/29", minutos: 20 },
      { codigoTipo: "VISA", tipo: "Visa", titular: tituladaLaura,
        ultimosDigitos: "4242", caducidad: "12/28", minutos: 10 }
    ]
  );

  // ------------------------------------------------------------
  // PABLO: la dirección más reciente es Avenida de España, y la Visa ···4242 el método más reciente
  // ------------------------------------------------------------
  const tituladoPablo = "Pablo Sánchez Mora";

  cargarDatosDe(
    "pablo.cliente@esibuy.com",
    [
      { calle: "Avenida de España", numero: "18", pisoPuerta: "2º B", codigoPostal: "13002",
        ciudad: "Ciudad Real", provincia: "Ciudad Real", minutos: 5 },
      { calle: "Calle Alarcos", numero: "7", pisoPuerta: "1º C", codigoPostal: "13001",
        ciudad: "Ciudad Real", provincia: "Ciudad Real", minutos: 15 },
      { calle: "Calle Libertad", numero: "31", pisoPuerta: null, codigoPostal: "13004",
        ciudad: "Ciudad Real", provincia: "Ciudad Real", minutos: 25 },
      { calle: "Calle Cervantes", numero: "9", pisoPuerta: "Bajo", codigoPostal: "13200",
        ciudad: "Manzanares", provincia: "Ciudad Real", minutos: 35 }
    ],
    [
      { codigoTipo: "PAYPAL", tipo: "PayPal", correo: "pablo.sanchez@example.com", minutos: 40 },
      { codigoTipo: "BIZUM", tipo: "Bizum", telefono: "+34 600 111 222", ultimosDigitos: "222", minutos: 30 },
      { codigoTipo: "GOOGLE_PAY", tipo: "Google Pay", correo: "pablo.mora@example.org", minutos: 20 },
      { codigoTipo: "MASTERCARD", tipo: "Mastercard", titular: tituladoPablo,
        ultimosDigitos: "5555", caducidad: "06/29", minutos: 10 },
      { codigoTipo: "VISA", tipo: "Visa", titular: tituladoPablo,
        ultimosDigitos: "4242", caducidad: "12/28", minutos: 5 }
    ]
  );

  // ------------------------------------------------------------
  // ÁLEX: el cliente NORMAL fijo de la demo. Mismas direcciones y métodos de pago que Pablo, a su nombre
  // ------------------------------------------------------------
  const tituladoAlex = "Álex Martín Vega";

  cargarDatosDe(
    { rol: "CLIENTE", nombre: "Álex" },
    [
      { calle: "Avenida de España", numero: "18", pisoPuerta: "2º B", codigoPostal: "13002",
        ciudad: "Ciudad Real", provincia: "Ciudad Real", minutos: 5 },
      { calle: "Calle Alarcos", numero: "7", pisoPuerta: "1º C", codigoPostal: "13001",
        ciudad: "Ciudad Real", provincia: "Ciudad Real", minutos: 15 },
      { calle: "Calle Libertad", numero: "31", pisoPuerta: null, codigoPostal: "13004",
        ciudad: "Ciudad Real", provincia: "Ciudad Real", minutos: 25 },
      { calle: "Calle Cervantes", numero: "9", pisoPuerta: "Bajo", codigoPostal: "13200",
        ciudad: "Manzanares", provincia: "Ciudad Real", minutos: 35 }
    ],
    [
      { codigoTipo: "PAYPAL", tipo: "PayPal", correo: "alex.martin@example.com", minutos: 40 },
      { codigoTipo: "BIZUM", tipo: "Bizum", telefono: "+34 600 333 444", ultimosDigitos: "444", minutos: 30 },
      { codigoTipo: "GOOGLE_PAY", tipo: "Google Pay", correo: "alex.vega@example.org", minutos: 20 },
      { codigoTipo: "MASTERCARD", tipo: "Mastercard", titular: tituladoAlex,
        ultimosDigitos: "5555", caducidad: "06/29", minutos: 10 },
      { codigoTipo: "VISA", tipo: "Visa", titular: tituladoAlex,
        ultimosDigitos: "4242", caducidad: "12/28", minutos: 5 }
    ]
  );

  print("==============================================");
  print("Total de direcciones: " + db.direcciones.countDocuments());
  print("Total de métodos de pago: " + db.metodosPago.countDocuments());
  print("==============================================");
})();