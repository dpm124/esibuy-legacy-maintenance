// ESIBuy · Datos de prueba (3/3). Debe salir "DATOS 3 OK".
(() => {
  db = db.getSiblingDB("esibuy");
  const ahora = new Date();

  // Una cuenta se indica con su correo o, las de correo real, con { rol, nombre } (el correo solo está en el script 1)
  const idUsuario = (cuenta) => {
    const usuario = db.usuarios.findOne(typeof cuenta === "string" ? { email: cuenta } : cuenta);
    if (usuario === null) throw new Error("No existe el usuario: " + JSON.stringify(cuenta));
    return usuario._id;
  };
  const idCategoria = (nombre) => {
    const categoria = db.categorias.findOne({ nombre });
    if (categoria === null) throw new Error("No existe la categoría: " + nombre);
    return categoria._id;
  };

  const C = { rol: "VENDEDOR", nombre: "Carlos" };
  const S = "sonia.vendedor@esibuy.com";
  const H = { rol: "VENDEDOR", nombre: "Héctor" };
  const M = "marta.vendedor@esibuy.com";
  const R = "ricardo.vendedor@esibuy.com";

  // [nombre, descripcion, categoria, precio, descuento, descuentoPremium, stock, imagen, vendedor, soloPremium]
  // disponible se deduce del stock (stock 0 → no disponible); soloPremium es false si se omite
  const productos = [
    // Carlos — TechStore Carlos
    ["Auriculares Bluetooth", "Auriculares inalámbricos con cancelación de ruido.", "Audio y sonido", 49.99, 10, 20, 50, "auriculares-bluetooth", C],
    ["Teclado mecánico", "Teclado mecánico con retroiluminación.", "Informática", 79.90, 0, 5, 25, "teclado-mecanico", C],
    ["Ratón inalámbrico", "Ratón ergonómico de 2400 DPI.", "Informática", 19.50, 5, 10, 0, "raton-inalambrico", C],
    ["Monitor 24 pulgadas", "Monitor Full HD IPS.", "Informática", 139.00, 10, 15, 8, "monitor-24-pulgadas", C],
    ["Webcam profesional 4K", "Webcam 4K con enfoque automático y micrófono integrado.", "Informática", 89.99, 0, 5, 0, "webcam-4k", C],
    ["Altavoz Bluetooth", "Altavoz portátil Bluetooth con sonido estéreo.", "Audio y sonido", 39.99, 0, 5, 18, "altavoz-bluetooth", C],
    ["Alfombrilla XL para escritorio", "Alfombrilla extragrande antideslizante para teclado y ratón.", "Informática", 19.50, 0, 5, 40, "alfombrilla-xl-escritorio", C],

    // Sonia — Hogar Sonia
    ["Lámpara de escritorio", "Lámpara LED regulable para estudiar o trabajar.", "Hogar", 27.90, 5, 10, 16, "lampara-de-escritorio", S],
    ["Lámpara de techo LED", "Lámpara LED de techo de bajo consumo.", "Hogar", 34.99, 0, 5, 15, "lampara-techo-led", S],
    ["Cafetera de cápsulas", "Cafetera compacta de cápsulas para el hogar.", "Cocina", 49.99, 0, 5, 0, "cafetera-capsulas", S],
    ["Ventilador de sobremesa", "Ventilador compacto con varias velocidades.", "Hogar", 29.90, 10, 15, 0, "ventilador-sobremesa", S],
    ["Aspiradora inalámbrica", "Aspiradora inalámbrica compacta para el hogar.", "Hogar", 79.90, 0, 10, 0, "aspiradora-inalambrica", S],

    // Héctor — Deportes Héctor (7: 1 sin stock, 3 solo premium con 2 de ellos con descuento premium, 4 normales)
    ["Balón de fútbol profesional", "Balón de fútbol cosido a máquina, talla 5.", "Deportes", 24.95, 0, 0, 40, "balon-futbol", H],
    ["Mancuernas ajustables 20 kg", "Par de mancuernas con discos intercambiables.", "Deportes", 54.90, 0, 0, 15, "mancuernas-ajustables", H],
    ["Zapatillas de running", "Zapatillas ligeras con amortiguación para correr.", "Deportes", 69.90, 15, 0, 20, "zapatillas-running", H],
    ["Esterilla de yoga antideslizante", "Esterilla de 6 mm para yoga y pilates.", "Deportes", 22.50, 0, 0, 18, "esterilla-yoga", H],
    ["Bicicleta estática plegable", "Bicicleta estática con 8 niveles de resistencia.", "Deportes", 189.00, 0, 15, 6, "bicicleta-estatica", H, true],
    ["Reloj deportivo con GPS", "Reloj con GPS, pulsómetro y resistencia al agua.", "Deportes", 129.90, 0, 10, 10, "reloj-deportivo", H, true],
    ["Raqueta de pádel de carbono", "Raqueta de carbono de gama alta para jugadores avanzados.", "Deportes", 99.90, 0, 0, 12, "raqueta-padel", H, true],

    // Marta — Librería Marta (8: 4 solo premium con 2 de ellos con descuento premium, 4 normales con 2 con descuento)
    ["Don Quijote de la Mancha", "Edición con notas del texto original.", "Libros", 24.90, 10, 0, 30, "don-quijote", M],
    ["Harry Potter y la piedra filosofal", "Primera novela de la saga de J. K. Rowling, en tapa blanda.", "Libros", 17.95, 10, 0, 35, "harry-potter", M],
    ["La casa de Bernarda Alba", "Drama de Federico García Lorca, edición de bolsillo.", "Libros", 9.90, 0, 0, 30, "casa-bernarda-alba", M],
    ["Bodas de sangre", "Tragedia de Federico García Lorca, edición de bolsillo.", "Libros", 9.90, 0, 0, 30, "bodas-sangre", M],
    ["Asesinato en el Orient Express", "Clásico de Agatha Christie con el detective Hércules Poirot.", "Libros", 14.90, 0, 0, 28, "asesinato-orient", M, true],
    ["Los juegos del hambre", "Primera novela de la trilogía de Suzanne Collins.", "Libros", 16.90, 0, 0, 24, "juegos-hambre", M, true],
    ["Dune", "Novela de ciencia ficción de Frank Herbert, edición de bolsillo.", "Libros", 19.90, 0, 10, 18, "dune", M, true],
    ["El Señor de los Anillos: edición de coleccionista", "Trilogía completa con mapas desplegables y estuche numerado.", "Libros", 139.00, 0, 15, 4, "senor-anillos", M, true],

    // Ricardo — Joyería Ricardo (6, los más caros: 3 solo premium con 2 con descuento premium, 3 normales sin descuento)
    ["Pulsera de plata de ley", "Pulsera de plata 925 con cierre de seguridad.", "Relojes y joyería", 149.00, 0, 0, 15, "pulsera-plata", R],
    ["Pendientes de perlas cultivadas", "Pendientes de perlas de agua dulce con plata de ley.", "Relojes y joyería", 189.00, 0, 0, 10, "pendientes-perla", R],
    ["Reloj de cuarzo clásico", "Reloj de pulsera de cuarzo con correa de piel.", "Relojes y joyería", 245.00, 0, 0, 12, "reloj-cuarzo", R],
    ["Reloj automático de acero", "Reloj automático con caja de acero y cristal de zafiro.", "Relojes y joyería", 890.00, 0, 10, 4, "reloj-automatico", R, true],
    ["Collar de oro de 18 quilates", "Collar de oro amarillo con colgante de diseño.", "Relojes y joyería", 1250.00, 0, 8, 3, "collar-oro", R, true],
    ["Anillo de platino con diamante", "Anillo solitario de platino con diamante de 0,5 quilates.", "Relojes y joyería", 2400.00, 0, 0, 2, "anillo", R, true]
  ];

  db.productos.deleteMany({});

  db.productos.insertMany(productos.map(
    ([nombre, descripcion, categoria, precio, descuento, descuentoPremium, stock, imagen, vendedor, soloPremium = false]) => ({
      nombre,
      descripcion,
      precio: Double(precio),
      descuento: Double(descuento),
      descuentoPremium: Double(descuentoPremium),
      stock: NumberInt(stock),
      disponible: stock > 0,
      soloPremium,
      imagen: "/imagenes/productos/" + imagen + ".jpg",
      vendedorId: idUsuario(vendedor),
      categorias: [idCategoria(categoria)],
      fechaCreacion: ahora
    })
  ));

  const contar = (cuenta) => db.productos.countDocuments({ vendedorId: idUsuario(cuenta) });

  print("DATOS 3 OK: " + db.productos.countDocuments() + " productos (Carlos: " + contar(C)
    + ", Sonia: " + contar(S) + ", Héctor: " + contar(H) + ", Marta: " + contar(M)
    + ", Ricardo: " + contar(R) + "). ¡Base de datos lista!");
})();