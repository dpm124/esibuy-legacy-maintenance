// ESIBuy - Control de concurrencia de administradores (R1-02)
// Se ejecuta una vez por base de datos, y puede repetirse sin reiniciar el contador.
// Debe conectarse al mismo servidor/cluster MongoDB que utiliza el backend.
(() => {
    const base = db.getSiblingDB("esibuy");
    const resultado = base.controles_concurrencia.updateOne(
        { _id: "administradores_activos" },
        { $setOnInsert: { revision: NumberLong(0) } },
        { upsert: true }
    );
    const control = base.controles_concurrencia.findOne({
        _id: "administradores_activos"
    });
    if (control === null) {
        throw new Error("No se pudo inicializar el control de administradores");
    }
    print("CONTROL ADMIN OK: " + EJSON.stringify(control));
})();
