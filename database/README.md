# Base de datos de ESIBuy (MongoDB)

El backend utiliza Spring Data MongoDB. La conexión se configura con `MONGODB_URI`; en local, si no se
define, usa `mongodb://localhost:27017/esibuy`. Las entidades y los servicios del backend son la referencia
para el esquema actual: los scripts de esta carpeta **cargan datos de prueba**, no crean un esquema completo
con validadores para todas las colecciones.

MongoDB puede crear colecciones al crear índices o al insertar el primer documento. Por eso, en una base
nueva no tienen por qué aparecer todas las colecciones desde el primer arranque. Los documentos creados por
Spring Data pueden incluir el campo `_class`.

Algunas operaciones, como la autenticación multifactor y la baja de usuarios, utilizan transacciones de
MongoDB y necesitan un despliegue que las admita, por ejemplo un replica set, también en local.

## Colecciones

### Identidad y seguridad

| Colección | Contenido y relaciones principales |
| --- | --- |
| `usuarios` | Cuenta común: correo, hash BCrypt de la contraseña, rol, estado, nombre, apellidos, imagen y fecha de registro. |
| `clientes` | Ficha del cliente: `usuarioId` como texto, fecha de nacimiento, DNI, teléfono y tipo `NORMAL` o `PREMIUM`. |
| `vendedores` | Ficha del vendedor: `usuarioId` y `categoria` como texto, nombre comercial, DNI y teléfono. |
| `administradores` | Ficha del administrador: `usuarioId` como `ObjectId`, sede y fecha de incorporación. |
| `sesiones` | Sesiones con `usuarioId` como `ObjectId`, hash del token, fechas de creación y expiración y estado activo. |
| `direcciones` | Direcciones de envío asociadas a un `usuarioId` de texto, con calle, número, piso o puerta opcional, código postal, ciudad, provincia y fecha de creación. |
| `tiposMetodoPago` | Catálogo de tipos disponibles: código, nombre, categoría, logo, orden y estado activo. |
| `metodosPago` | Métodos guardados por cada cliente, con `usuarioId` de texto, `codigoTipo` y los datos específicos del tipo. |
| `configuraciones_totp` | Configuración del segundo factor: `usuarioId` como `ObjectId`, secreto cifrado, vector de inicialización, fechas y último periodo aceptado. |
| `autenticaciones_pendientes` | Procesos temporales de autenticación multifactor, con `usuarioId` como `ObjectId`, hash del token, estado, caducidad e información del código de correo. |
| `contadores_intentos_autenticacion` | Contadores de intentos de autenticación y fecha de eliminación. |
| `recuperaciones_contrasena` | Procesos de recuperación con `usuarioId` de texto, hash del token, fechas y estado de consumo. |
| `controles_concurrencia` | Control de operaciones simultáneas sobre administradores. Contiene el documento `administradores_activos`, con un contador `revision`, para evitar que bloqueos o bajas concurrentes dejen la plataforma sin administradores activos. |

El backend prepara al arrancar los seis tipos de pago que falten: Visa, Mastercard, Bizum, PayPal,
Google Pay y cuenta bancaria. No modifica los tipos existentes. En tarjetas no se guarda el número completo
ni el CVC; en cuentas bancarias se cifran el titular y el IBAN con `ESIBUY_CLAVE_CIFRADO`. Cambiar esa clave
impide descifrar los datos ya guardados con la anterior.

### Tienda

| Colección | Contenido y relaciones principales |
| --- | --- |
| `categorias` | Nombre, descripción y fechas de creación y modificación. |
| `productos` | Nombre, descripción, precio, descuentos, stock, disponibilidad, exclusividad Premium, imagen y fecha de creación. `vendedorId` es el `ObjectId` del usuario vendedor y `categorias` es una lista de `ObjectId`. |
| `listas_productos` | Listas del cliente, incluida Favoritos: `usuarioId` y los identificadores de `productosId` se guardan como texto. Favoritos se crea cuando se consulta si aún no existe. |
| `valoraciones` | Puntuación y fecha, con `productoId` y `clienteId` como `ObjectId`. |
| `pedidos` | Pedido de un cliente a un vendedor, con sus líneas, total, estado, fechas y, cuando se seleccionan, dirección de envío y resumen del método de pago. |

La cesta no tiene colección propia: se representa como un pedido `EN_PROCESO` por cliente y vendedor.
Los demás estados son `PAGADO`, `TRAMITADO`, `FINALIZADO` y `CANCELADO`. Las líneas conservan datos del
producto y del precio para que el pedido no dependa únicamente de los valores actuales del catálogo.
Los importes y descuentos de productos y pedidos se almacenan como números BSON `double`.

Los identificadores anteriores no tienen todos el mismo tipo: al importar o consultar datos manualmente,
hay que respetar si cada relación utiliza texto u `ObjectId`. La existencia de una cuenta en `usuarios` no
sustituye a su correspondiente ficha en `clientes`, `vendedores` o `administradores`.

## Índices y creación al arrancar

- `ConfiguracionIndicesMfa` crea explícitamente índices de unicidad para el hash del proceso de autenticación,
  el usuario de la configuración TOTP y el hash de recuperación. También crea un índice para buscar
  recuperaciones por usuario e índices TTL para autenticaciones pendientes, contadores y recuperaciones.
  La eliminación TTL de MongoDB es automática, pero no necesariamente inmediata.
- `CargaTiposMetodoPago` intenta crear un índice único para `tiposMetodoPago.codigo` y completar el catálogo;
  si falla, registra un aviso. Los índices de seguridad anteriores, en cambio, deben poder crearse para que
  finalice el arranque.
- Algunas entidades declaran otros índices con `@Indexed`. La creación automática general no está activada
  en la configuración predeterminada del proyecto, por lo que esas anotaciones por sí solas no garantizan
  que el índice exista en una base nueva. Una base existente puede conservar índices o validadores anteriores.


## Inicialización del control de administradores (R1-02)

El bloqueo y la baja de administradores utilizan transacciones MongoDB y un documento compartido para garantizar que siempre quede al menos un administrador activo, incluso ante operaciones simultáneas.

Antes de utilizar estas funcionalidades, debe ejecutarse el script:

`R1-02-control-concurrencia-administradores.js`

Desde la raíz del proyecto, para la base de datos local `esibuy`:

```powershell
mongosh "mongodb://localhost:27017/esibuy" --file "database\R1-02-control-concurrencia-administradores.js"
```

El script crea, si no existe, el siguiente documento en `controles_concurrencia`:

```json
{
  "_id": "administradores_activos",
  "revision": 0
}
```

El script no elimina datos y puede ejecutarse varias veces sin reiniciar el contador.

**Importante:** debe ejecutarse en cada base de datos utilizada por ESIBuy, incluida la de despliegue. La base de datos debe admitir transacciones MongoDB (por ejemplo, mediante un replica set).

El script utiliza la base de datos indicada en la conexión de `mongosh`. Es necesario verificar el destino antes de ejecutarlo.

Como alternativa, [S2-010-inicializar-control-administradores.js](S2-010-inicializar-control-administradores.js)
realiza el mismo `upsert`, comprueba que existe el documento y muestra `CONTROL ADMIN OK`. A diferencia del
script R1-02, selecciona explícitamente la base **`esibuy`**, independientemente de la base indicada en la
URI. Verifica siempre el servidor de destino. No es necesario ejecutar ambos scripts.


## Scripts de datos de prueba

Los archivos actuales se encuentran directamente en esta carpeta:

| Orden | Archivo | Qué hace |
| --- | --- | --- |
| 1 | [S2-004-datos-prueba-p1-sin-correos-reales.js](S2-004-datos-prueba-p1-sin-correos-reales.js) | Vacía varias colecciones y crea 10 categorías y 11 usuarios. |
| 2 | [S2-005-datos-prueba-p2.js](S2-005-datos-prueba-p2.js) | Añade las fichas: 2 administradores, 5 vendedores y 4 clientes. Depende de la parte 1. |
| 3 | [S2-006-datos-prueba-p3.js](S2-006-datos-prueba-p3.js) | Vacía `productos` e inserta 33 productos de los cinco vendedores. Depende de las partes anteriores. |
| 4 | [S2-007-datos-prueba-p4.js](S2-007-datos-prueba-p4.js) | Añade direcciones y métodos de pago para Laura, Pablo y Álex. Reemplaza los datos de esas colecciones para cada usuario encontrado. |
| 5, opcional | [S2-008-datos-prueba-p5.js](S2-008-datos-prueba-p5.js) | Activa TOTP de demostración para Luis, Álex, Carlos y Héctor. Requiere `mongosh` y la clave del backend. |
| 6, opcional | [S2-009-datos-prueba-p6.js](S2-009-datos-prueba-p6.js) | Crea pedidos y valoraciones de demostración. Requiere las partes 1 a 4; no necesita TOTP. Borra pedidos y valoraciones de los cuatro clientes afectados y ajusta stock. |

El script [S2-010-inicializar-control-administradores.js](S2-010-inicializar-control-administradores.js)
es de inicialización del control de administradores, no de carga de datos de prueba; se describe en la
sección anterior.

**Precaución: son scripts destructivos, solo para una base de prueba.** Todos seleccionan explícitamente
la base llamada `esibuy` mediante `db.getSiblingDB("esibuy")`, independientemente de la base indicada en
la URI de conexión. No los ejecutes contra un servidor compartido, Atlas o producción por accidente.
Revisa el servidor y haz una copia de seguridad antes de ejecutarlos.

La parte 1 elimina **todos** los documentos de `sesiones`, `productos`, `clientes`, `vendedores`,
`administradores`, `usuarios`, `categorias` y `configuraciones_totp`. La parte 3 vuelve a vaciar
`productos`. Las partes 2 y 3 dependen de los datos generados anteriormente; no se deben repetir de forma
aislada sobre datos que se quieran conservar.

La recarga **no limpia toda la base**: por ejemplo, pueden quedar pedidos, listas, valoraciones,
direcciones, métodos de pago u otros documentos asociados a identificadores antiguos. La parte 4 solo
reemplaza direcciones y métodos de los usuarios actuales encontrados; no elimina los documentos huérfanos
de usuarios anteriores. Para un entorno de prueba limpio es necesario planificar por separado su limpieza,
sin afectar a datos ajenos.

La parte 6 elimina **todos** los pedidos y valoraciones de Álex, Laura, Pablo y Carlos Premium, incluidos
los que no haya creado el propio script. Antes de borrarlos, devuelve al stock las cantidades de los pedidos
pagados o tramitados; a continuación crea los nuevos pedidos y resta stock para los pagados. No es una
transacción: si falla después de empezar a modificar datos, pueden quedar cambios parciales. Sus comentarios
mencionan nombres antiguos de scripts: las direcciones y métodos necesarios proceden de `S2-007`, no de
`S2-008`. No se debe repetir sobre información que se quiera conservar.

### Ejecución en local

1. Comprueba que MongoDB está accesible en el servidor local y que la base `esibuy` no contiene datos que
   necesites conservar.
2. Revisa las cuatro constantes de correo al principio de la parte 1. Son valores de ejemplo; para recibir
   correos de autenticación deben sustituirse por direcciones distintas a las que se tenga acceso. La
   comprobación del script no garantiza que los valores de ejemplo sean bandejas tuyas o funcionales.
3. Desde la raíz del repositorio, ejecuta las cuatro primeras partes **en orden** con `mongosh`:

   ```powershell
   mongosh "mongodb://localhost:27017" --file "database\S2-004-datos-prueba-p1-sin-correos-reales.js"
   mongosh "mongodb://localhost:27017" --file "database\S2-005-datos-prueba-p2.js"
   mongosh "mongodb://localhost:27017" --file "database\S2-006-datos-prueba-p3.js"
   mongosh "mongodb://localhost:27017" --file "database\S2-007-datos-prueba-p4.js"
   ```

   Detente si una parte falla antes de continuar con la siguiente. Las cuatro también se pueden ejecutar
   pegando su contenido, en orden, en el shell de MongoDB Compass.
4. Arranca el backend para que prepare los tipos de método de pago que falten. La contraseña común de
   las cuentas de prueba está indicada en la parte 1; úsala únicamente en entornos de prueba.

Los datos de la parte 4 incluyen 3 direcciones y 7 métodos para Laura, y 4 direcciones y 5 métodos
para cada uno de Pablo y Álex. Su cuenta bancaria de ejemplo está cifrada con la clave de desarrollo
prevista por el script; con otra clave no se podrá descifrar su información.

### TOTP de demostración opcional

La parte 5 requiere que existan las cuentas de las partes 1 y 2 y que `ESIBUY_TOTP_AES_KEY` contenga
la **misma clave AES de 32 bytes en Base64** que utiliza el backend. Configúrala en el entorno local sin
añadirla al repositorio y ejecuta:

```powershell
mongosh "mongodb://localhost:27017" --file "database\S2-008-datos-prueba-p5.js"
```

El script reemplaza las configuraciones TOTP de esas cuatro cuentas, genera por defecto un secreto común
y muestra el secreto y enlaces de configuración. Son datos sensibles: no los compartas ni los guardes en el
repositorio. El administrador mantiene el tercer factor por correo. Tras recargar la parte 1, habría que
repetir esta preparación si se desea volver a usarla, ya que las cuentas reciben nuevos identificadores.

### Pedidos y valoraciones opcionales

Después de las partes 1 a 4, y solo en una instancia local de pruebas cuyos datos puedan reemplazarse,
puede ejecutarse:

```powershell
mongosh "mongodb://localhost:27017" --file "database\S2-009-datos-prueba-p6.js"
```

El script crea dos pedidos pagados de Álex y pedidos finalizados con valoraciones de Laura, Pablo y Carlos
Premium. Espera el mensaje `PEDIDOS Y VALORACIONES OK` y revisa antes las advertencias de eliminación y
stock anteriores. La guía de [inicio local](../documentación/README.md) explica cómo cargar estos datos
desde MongoDB Compass.
