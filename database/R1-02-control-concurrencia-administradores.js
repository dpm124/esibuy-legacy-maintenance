
/**
 * R1-02 - Control de concurrencia de administradores.
 *
 * Inicializa el documento compartido utilizado para impedir
 * que operaciones simultáneas de bloqueo o baja dejen
 * ESIBuy sin administradores activos.
 *
 * Ejecutar sobre la base de datos de ESIBuy.
 * Es seguro ejecutarlo varias veces.
 */

const coleccion = db.getCollection("controles_concurrencia");

coleccion.updateOne(
    { _id: "administradores_activos" },
    {
        $setOnInsert: {
            revision: NumberLong("0")
        }
    },
    { upsert: true }
);

print("Control de concurrencia de administradores inicializado.");

printjson(
    coleccion.findOne({ _id: "administradores_activos" })
);
