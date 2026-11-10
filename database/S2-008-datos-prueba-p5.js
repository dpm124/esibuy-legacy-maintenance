// ============================================================
// ESIBuy — Segundo factor (TOTP) ya activado en las cuentas de la demo
//
// Qué hace: deja guardada y ACTIVA la configuración TOTP (la de la app de autenticación y su QR) del administrador,
//   el cliente fijo y los dos vendedores. Así, al entrar piden la contraseña y el código de la app, sin pasar por la
//   confirmación del correo ni por el QR. El administrador, además, sigue recibiendo el código del tercer factor
//   en su correo real, porque a los administradores siempre se les exige.
//
// Requisitos: haber ejecutado las partes 1 y 2 de datos de prueba (S2-004 y S2-005).
//   Hay que repetir este script cada vez que se vuelvan a cargar los usuarios (cambian de id).
//
// Hay que ejecutarlo con mongosh en la consola, no con el shell de Compass (necesita "require" y "process"), y con
// la MISMA clave que usa el backend para cifrar los secretos TOTP (variable ESIBUY_TOTP_AES_KEY):
//
//   PowerShell:  $env:ESIBUY_TOTP_AES_KEY = "la-clave-en-base64"
//                mongosh "mongodb://localhost:27017" --file database/S2-008-datos-prueba-p5.js
//   Git Bash:    ESIBUY_TOTP_AES_KEY="la-clave-en-base64" mongosh "mongodb://localhost:27017" --file ...
//
// La clave no se escribe aquí para no subirla al repositorio. Si la base de datos es la de Render, es la que hay en
// sus variables de entorno. Si no coincide con la del backend, el login falla con "no se pudo descifrar".
//
// Al terminar enseña el secreto y el enlace otpauth:// para añadirlo a la app de autenticación (Google Authenticator,
// Microsoft Authenticator, Authy...): "Añadir cuenta" → "Introducir clave de configuración" → tipo "basado en tiempo".
// Una sola entrada vale para las cuatro cuentas, porque comparten el secreto.
// ============================================================
(() => {
  db = db.getSiblingDB("esibuy");
  const crypto = require("crypto");

  // 32 caracteres Base32 (A-Z y 2-7). Vacío = se genera uno nuevo en cada ejecución y se enseña al final.
  // Para reutilizar siempre el mismo (y no tener que volver a añadirlo a la app), pega aquí el que salga.
  const SECRETO_TOTP = "";

  // Cuentas que se dejan con el TOTP activo (las de correo real se buscan por rol y nombre)
  const CUENTAS = [
    { rol: "ADMIN", nombre: "Luis" },
    { rol: "CLIENTE", nombre: "Álex" },
    { rol: "VENDEDOR", nombre: "Carlos" },
    { rol: "VENDEDOR", nombre: "Héctor" }
  ];

  const ALFABETO_BASE32 = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
  const EMISOR = "ESIBuy";

  const claveBase64 = process.env.ESIBUY_TOTP_AES_KEY || "";
  if (claveBase64 === "") {
    throw new Error("Falta la variable de entorno ESIBUY_TOTP_AES_KEY (la clave de 32 bytes en Base64 del backend).");
  }
  const clave = Buffer.from(claveBase64, "base64");
  if (clave.length !== 32) {
    throw new Error("ESIBUY_TOTP_AES_KEY no tiene 32 bytes en Base64. Copia la clave exacta del backend.");
  }

  const codificarBase32 = (bytes) => {
    let acumulador = 0;
    let bits = 0;
    let texto = "";
    for (const byte of bytes) {
      acumulador = ((acumulador << 8) | byte) & 0xffff;
      bits += 8;
      while (bits >= 5) {
        bits -= 5;
        texto += ALFABETO_BASE32[(acumulador >>> bits) & 31];
      }
    }
    return texto;
  };

  const secreto = SECRETO_TOTP !== "" ? SECRETO_TOTP : codificarBase32(crypto.randomBytes(20));
  if (!/^[A-Z2-7]{32}$/.test(secreto)) {
    throw new Error("El secreto TOTP debe tener exactamente 32 caracteres Base32 (A-Z y 2-7).");
  }

  // Igual que CifradoTotpService: AES-256-GCM, vector de 12 bytes, etiqueta de 128 bits al final del texto cifrado
  // y el id del usuario como dato asociado (por eso un secreto cifrado solo sirve para su usuario)
  const cifrar = (usuarioId) => {
    const vector = crypto.randomBytes(12);
    const cifrador = crypto.createCipheriv("aes-256-gcm", clave, vector);
    cifrador.setAAD(Buffer.from(usuarioId, "utf8"));
    const cifrado = Buffer.concat([cifrador.update(secreto, "utf8"), cifrador.final()]);
    return {
      secretoCifrado: Buffer.concat([cifrado, cifrador.getAuthTag()]).toString("base64"),
      vectorInicializacion: vector.toString("base64")
    };
  };

  const ahora = new Date();
  const dentroDeUnDia = new Date(ahora.getTime() + 24 * 60 * 60 * 1000);
  let activadas = 0;

  CUENTAS.forEach((cuenta) => {
    const usuario = db.usuarios.findOne(cuenta);
    if (usuario === null) {
      print("AVISO: no existe " + JSON.stringify(cuenta) + ". Ejecuta antes los scripts de datos de prueba.");
      return;
    }

    db.configuraciones_totp.deleteMany({ usuarioId: usuario._id });
    db.configuraciones_totp.insertOne({
      hashTokenProcesoConfiguracion: crypto.randomBytes(32).toString("hex"),
      usuarioId: usuario._id,
      ...cifrar(usuario._id.toHexString()),
      fechaCreacion: ahora,
      fechaExpiracionConfiguracion: dentroDeUnDia,
      fechaActivacion: ahora,
      ultimoPeriodoAceptado: null,
      _class: "esibuy.identidad.model.ConfiguracionTotp"
    });
    activadas++;
    print("TOTP activo: " + usuario.email + " (" + usuario.rol + ")");
    print("  enlace para el QR o la app: otpauth://totp/" + EMISOR + ":" + encodeURIComponent(usuario.email)
      + "?secret=" + secreto + "&issuer=" + EMISOR + "&algorithm=SHA1&digits=6&period=30");
  });

  print("==============================================");
  print("TOTP ACTIVADO en " + activadas + " de " + CUENTAS.length + " cuentas");
  print("Secreto (clave de configuración): " + secreto);
  print("Si lo has generado nuevo, copia el secreto en SECRETO_TOTP para reutilizarlo.");
  print("==============================================");
})();