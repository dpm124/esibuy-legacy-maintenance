# Integración y despliegue continuos

Este documento describe cómo se integran y despliegan los componentes de ESIBuy y qué configuración externa
necesitan. El frontend, el backend y MongoDB se alojan por separado:

| Componente | Servicio | Uso |
| --- | --- | --- |
| Frontend Angular | Firebase Hosting | Aplicación web pública |
| Backend Spring Boot | Render | API REST |
| Base de datos | MongoDB Atlas | Persistencia compartida del backend |
| CI/CD | Azure Pipelines | Compilar, probar y coordinar despliegue |

El frontend publicado está disponible en
[`https://proyecto-integrado-b729a.web.app`](https://proyecto-integrado-b729a.web.app). Los identificadores y
direcciones de despliegue no son credenciales; las contraseñas, cadenas de conexión, claves y URLs de hooks
secreto nunca deberían añadirse a este documento ni al repositorio. Aunque por hacer las cosas más prácticas, a veces se pueda hacer una excepción, debido a que estamos en un "proyecto de juguete".

## Arquitectura y flujo de peticiones

```text
Navegador
   │
   ├── aplicación Angular ───────────────────────────► Firebase Hosting
   │
   └── llamadas /api ────────────────────────────────► API Spring Boot en Render
                                                           │
                                                           └──► MongoDB Atlas
```

La URL base de la API se centraliza en
[`frontend/src/services/comunes/api.config.ts`](../../frontend/src/services/comunes/api.config.ts). Angular selecciona el valor
de `backendUrl` según la configuración de compilación:

- Desarrollo: `http://localhost:8081`, definido en
  [`frontend/src/environments/environment.ts`](../../frontend/src/environments/environment.ts).
- Producción: el host del backend de Render, definido en
  [`frontend/src/environments/environment.production.ts`](../../frontend/src/environments/environment.production.ts).

La sustitución del archivo de entorno de producción está configurada en
[`frontend/angular.json`](../../frontend/angular.json). Por eso, los servicios del frontend deben construir las
URLs de la API desde `URL_API`; no deben llamar a rutas relativas como `/api/...`. En desarrollo, el proxy
[`frontend/proxy.conf.json`](../../frontend/proxy.conf.json) también permite redirigir las rutas locales al backend.
Firebase, en cambio, no actúa como proxy de la API.

Firebase Hosting sirve una aplicación Angular de página única: las rutas web se reescriben a `index.html`, según
[`frontend/firebase.json`](../../frontend/firebase.json). Las peticiones `/api` deben ir directamente a Render,
no a Firebase Hosting.

## Pipelines de Azure DevOps

Hay dos pipelines independientes:

- [`azure-pipelines-backend.yml`](../../azure-pipelines-backend.yml)
- [`azure-pipelines-frontend.yml`](../../azure-pipelines-frontend.yml)

Ambos se ejecutan en agentes `ubuntu-latest` y tienen filtros de ruta para los archivos de su componente
(`/backend` y `/frontend`) y su propio YAML. También validan cambios de *pull request*. Los pasos de despliegue
solo se ejecutan si las validaciones anteriores terminan correctamente, la ejecución no es de un *pull request*
y la rama de origen es `release` o `main`. Las demás ramas siguen ejecutando las validaciones correspondientes,
pero no despliegan automáticamente.

Ambas ramas despliegan al **mismo entorno público**: el mismo servicio de Render, Firebase Hosting y MongoDB Atlas.
Un despliegue de cualquiera de ellas puede sustituir al anterior, incluso si es de una versión más antigua.
Los pipelines de frontend y backend son independientes, no esperan el uno al otro y pueden terminar en distinto
orden. Coordinar las publicaciones y evitar ejecuciones simultáneas de ambas ramas para no mezclar versiones.

### Backend

El pipeline del backend:

1. Inicia Java 21.
2. Levanta un contenedor MongoDB `mongo:7.0` efímero e inicializa un replica set de un nodo; no utiliza Atlas para
   validar cada cambio.
3. Espera a que el nodo sea primario, necesario para probar transacciones.
4. Ejecuta `./mvnw --batch-mode clean verify` desde `backend`.
5. Si todo termina correctamente y la rama es `release` o `main`, llama al Deploy Hook de Render,
   enviando el SHA del commit validado. La aceptación del hook inicia el despliegue, pero no confirma que la
   compilación y el arranque en Render hayan terminado correctamente: comprobar el estado en Render.

En las pruebas se configura `ESIBUY_RUN_MONGO_IT=true`, una URI local sin credenciales de producción y
`SPRING_MONGODB_DATABASE=esibuy_test` como base predeterminada. Las pruebas que definen una base específica
conservan su propia configuración. Así se ejecutan también las pruebas de integración habilitadas por esa variable.
El contenedor se elimina al terminar, incluso si fallan las pruebas. El envío SMTP real no se ejecuta en CI:
requiere habilitar expresamente `ESIBUY_RUN_SMTP_IT` y credenciales externas.

El hook se recibe mediante la variable secreta `RENDER_DEPLOY_HOOK_URL`. El YAML actual declara el grupo de
variables de Azure DevOps **`Backend`**; ese grupo debe contener la variable y estar autorizado para el pipeline.
La URL del hook no debe guardarse en el repositorio ni incluirse en logs o documentación.

El YAML no contiene la configuración completa del servicio de Render: no hay un `render.yaml` versionado. Los
parámetros del servicio y sus variables de entorno se administran en el panel de Render. Para evitar despliegues
que omitan la validación de Azure, el despliegue automático por cambios en Git de Render debe permanecer
desactivado; el pipeline inicia el despliegue mediante el hook.

### Frontend

El pipeline del frontend:

1. Instala Node.js 24.
2. Ejecuta `npm ci` desde `frontend`.
3. Ejecuta `npm run build`.
4. Ejecuta `npm test -- --watch=false`.
5. En `release` o `main`, descarga el archivo seguro de Azure DevOps llamado **`Frontend`** y ejecuta
   `firebase-tools@15.34.2` para publicar solo Hosting en el proyecto `proyecto-integrado-b729a`.

El archivo seguro contiene las credenciales de una cuenta de servicio de Google; no debe copiarse al repositorio.
La cuenta debe tener los permisos necesarios para desplegar a Firebase Hosting y usar las APIs del proyecto.
El paso de despliegue usa `GOOGLE_APPLICATION_CREDENTIALS` para localizar el archivo descargado durante la
ejecución.

Un fallo de compilación o de pruebas detiene el pipeline antes del despliegue. Los *warnings* de presupuesto de
Angular no impiden publicar si el build termina con éxito.

## Render: backend

Render aloja el backend Spring Boot. Las propiedades de conexión y CORS se externalizan mediante variables de
entorno; sus valores por defecto para desarrollo están en
[`backend/src/main/resources/application.properties`](../../backend/src/main/resources/application.properties).

Configurar en el servicio de Render, como mínimo:

| Variable | Propósito |
| --- | --- |
| `MONGODB_URI` | URI de conexión a MongoDB Atlas, con la base `esibuy` como destino |
| `FRONTEND_URL` | Origen autorizado del frontend, normalmente `https://proyecto-integrado-b729a.web.app` |
| `ESIBUY_CLAVE_CIFRADO` | Clave de producción para cifrar datos bancarios sensibles |
| `PORT` | Puerto asignado por Render; Spring Boot lo utiliza si está disponible |

`FRONTEND_URL` puede contener varios orígenes separados por comas si se necesitan, por ejemplo, un dominio
adicional y Firebase Hosting. La configuración CORS del backend se encuentra en
[`backend/src/main/java/esibuy/config/CorsConfig.java`](../../backend/src/main/java/esibuy/config/CorsConfig.java).

La clave `ESIBUY_CLAVE_CIFRADO` debe ser secreta y estable. Si se cambia sin migrar previamente los datos, los
valores cifrados con la clave anterior dejarán de poder descifrarse. La clave por defecto de
`application.properties` es solo para desarrollo y no debe usarse como clave de producción.

## MongoDB Atlas

Atlas es la base remota usada por el backend desplegado. Para conectar el servicio:

1. Crear o seleccionar un clúster en Atlas y crear un usuario de base de datos.
2. Obtener la URI desde **Connect** en Atlas y guardarla como `MONGODB_URI` en Render. No incluir usuario,
   contraseña ni URI completa en archivos versionados.
3. Añadir a la *IP Access List* de Atlas las direcciones de salida que Render documenta para el servicio, y la
   IP de desarrollo si se necesita conectar desde Compass. Revisar esta lista si cambian las direcciones de
   salida del servicio.
4. Asegurarse de que el usuario y los permisos corresponden a la operación que se vaya a ejecutar.

La aplicación obtiene `MONGODB_URI` del entorno. Si no está definida, el valor por defecto conecta con
`mongodb://localhost:27017/esibuy`; por tanto, un despliegue correcto en Render requiere definir la URI de Atlas.

## Autenticación multifactor y recuperación de contraseña

El inicio de sesión usa códigos por correo y TOTP. La recuperación de contraseña también necesita enviar correos.
Los secretos y el servicio de correo se configuran **en Render**, no en Firebase ni en los pipelines. No introducir
claves de producción en pruebas automáticas ni en el repositorio.

### Variables adicionales en Render

En **Environment** del servicio del backend, además de las variables anteriores, configurar:

- `SPRING_PROFILES_ACTIVE=smtp`: activa el perfil de correo del backend.
- `ESIBUY_OTP_HMAC_KEY`: clave independiente de 32 bytes aleatorios codificados en Base64 para los códigos OTP.
- `ESIBUY_TOTP_AES_KEY`: otra clave independiente de 32 bytes aleatorios codificados en Base64 para cifrar los
  secretos TOTP.
- `ESIBUY_FRONTEND_URL=https://proyecto-integrado-b729a.web.app`: dirección pública usada para generar los
  enlaces de recuperación. Es distinta de `FRONTEND_URL`, que configura los orígenes permitidos por CORS.
- `ESIBUY_SMTP_HOST`, `ESIBUY_SMTP_PORT`, `ESIBUY_SMTP_USERNAME` y `ESIBUY_SMTP_PASSWORD`: conexión y credenciales
  del proveedor de correo.
- `ESIBUY_SMTP_FROM`: dirección del remitente verificado por el proveedor. Si se omite, el perfil SMTP usa
  `ESIBUY_SMTP_USERNAME` como remitente, lo cual solo es válido si ese usuario también es una dirección admitida.

Generar las dos claves una sola vez, almacenarlas como secretos y mantenerlas estables entre despliegues e
instancias que compartan la base. Cambiar la clave AES impide descifrar las vinculaciones TOTP existentes; cambiar
la HMAC invalida los códigos pendientes. No reutilizar claves de desarrollo ni sustituir claves existentes sin
planificar la migración.

Si aún no hay claves de producción, se puede generar cada una en PowerShell copiándola al portapapeles, sin
escribirla en el repositorio:

```powershell
$bytes = New-Object byte[] 32
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($bytes)
$rng.Dispose()
[Convert]::ToBase64String($bytes) | Set-Clipboard
Remove-Variable bytes, rng
```

Pegarla en la variable `ESIBUY_OTP_HMAC_KEY` de Render y repetir el bloque para generar una clave diferente para
`ESIBUY_TOTP_AES_KEY`. Vaciar el portapapeles al terminar y no ejecutar de nuevo el procedimiento sobre una
instalación ya configurada sin planificar la rotación.

### Correo sin coste: opción Brevo

El servicio gratuito de Render bloquea los puertos SMTP 25, 465 y 587. Como alternativa sin modificar el transporte
SMTP existente, se puede probar el plan gratuito de Brevo mediante el puerto 2525; la activación del servicio,
verificación del remitente y límites dependen de Brevo. Consultar sus condiciones actuales antes de usarlo.

1. Crear una cuenta gratuita en Brevo y habilitar el envío transaccional.
2. Añadir y verificar un remitente y, cuando corresponda, autenticar el dominio según las instrucciones de Brevo.
3. En la sección SMTP de Brevo, obtener el **login SMTP** y crear una **clave SMTP**; no usar la clave API en su
   lugar.
4. En Render, configurar `ESIBUY_SMTP_HOST=smtp-relay.brevo.com`, `ESIBUY_SMTP_PORT=2525`,
   `ESIBUY_SMTP_USERNAME` con el login SMTP, `ESIBUY_SMTP_PASSWORD` con la clave SMTP y `ESIBUY_SMTP_FROM` con la
   dirección del remitente verificado. El perfil actual exige STARTTLS.
5. Guardar la configuración, desplegar y probar desde Render el envío de códigos y enlaces. El puerto y la
   activación del proveedor deben comprobarse en el servicio real; esta configuración no demuestra por sí sola
   que el correo se haya entregado.

Referencias: [límites de Render Free](https://render.com/docs/free),
[SMTP de Brevo](https://help.brevo.com/hc/en-us/articles/7924908994450-Send-transactional-emails-using-Brevo-SMTP)
y [puertos de Brevo](https://help.brevo.com/hc/en-us/articles/10905415650322).

### Atlas y Firebase

- MFA usa transacciones: confirmar que la conexión de Atlas apunta a un despliegue que las admita. No ejecutar
  `rs.initiate()` ni cambiar `mongod.cfg` en Atlas; esas instrucciones son para MongoDB local.
- El backend crea al arrancar los índices de autenticación y recuperación, incluidos los índices de caducidad.
  La cuenta de Atlas necesita poder crear colecciones e índices; un conflicto de índices o datos duplicados puede
  impedir el arranque. No ejecutar scripts destructivos para resolverlo.
- Firebase solo publica el frontend; no debe contener claves MFA ni credenciales de correo. El pipeline frontend
  instala `qrcode` desde `package-lock.json` mediante `npm ci`; el archivo de bloqueo debe incluir esa dependencia.
- Tras desplegar, verificar un inicio de sesión completo con correo y TOTP, el tercer factor si corresponde y la
  recuperación de contraseña, sin compartir códigos ni enlaces. Usar cuentas y buzones de prueba controlados.

## Firebase Hosting: frontend

Firebase Hosting publica los artefactos generados por Angular en
`frontend/dist/esibuy-frontend/browser`. El identificador del proyecto y la ruta de publicación se configuran
en [`frontend/firebase.json`](../../frontend/firebase.json) y en el pipeline.

El despliegue del frontend no incluye el backend ni la base de datos: solo actualiza los archivos estáticos de
Hosting. La URL pública es `https://proyecto-integrado-b729a.web.app`; las llamadas API del frontend se envían a
la URL de Render seleccionada en el entorno de producción.

## Activación de las ramas de despliegue

- **GitHub:** integrar los YAML actualizados en `release` y `main`. Cada ejecución usa la versión del YAML de la
  rama correspondiente; cambiarlo solo en `develop` no modifica lo que ejecutan las otras ramas.
- **Azure DevOps:** comprobar en cada pipeline que los triggers de la interfaz no estén sobrescribiendo el YAML,
  que se usan los archivos correctos y que los permisos de la conexión de GitHub permiten ejecutar ambas ramas.
  Mantener autorizados el grupo `Backend` y el archivo seguro `Frontend`. Comprobar también las políticas de
  aprobación y permisos de ejecución configuradas en la organización.
- **Render:** mantener desactivado el despliegue automático por Git y comprobar que el Deploy Hook guardado en
  Azure pertenece al servicio correcto. El hook recibe el SHA del commit validado, por lo que no es necesario
  cambiar la rama configurada en el servicio para este mecanismo. Si se regenera el hook, actualizar el secreto
  en Azure sin exponer su valor.
- **Firebase:** conservar el proyecto `proyecto-integrado-b729a` y la cuenta de servicio autorizada. Firebase
  Hosting no necesita configurar ramas: recibe los archivos que publica el pipeline.
- **Atlas:** no es necesario cambiar la base ni sus permisos solo por cambiar las ramas. Ambas ramas seguirán
  utilizando la misma configuración y los mismos datos del backend en Render.

Tras integrar los cambios en cada rama, ejecutar o verificar ambos pipelines para esa rama, confirmar en Render
que el despliegue terminó correctamente y comprobar la web publicada. Las ejecuciones manuales de `release` o
`main` también pueden desplegar si superan las validaciones. No iniciar una segunda publicación hasta verificar la
anterior; el YAML no impone una exclusión mutua entre ramas ni entre los dos pipelines.

## Flujo de entrega

1. Crear una rama o un *pull request* con cambios del backend o frontend.
2. Azure DevOps ejecuta el pipeline correspondiente según las rutas modificadas.
3. Revisar que compilación y pruebas pasen.
4. Al integrar o publicar cambios en `release` o `main`, cada pipeline afectado por los filtros de ruta ejecuta
   sus validaciones y, si las supera, solicita el despliegue de Render o publica en Firebase Hosting.
5. Comprobar el resultado desde la URL pública y revisar los logs del pipeline y del servicio correspondiente
   si algo falla.

El código puede estar integrado y, aun así, no estar desplegado: los despliegues automáticos están limitados a
las ramas indicadas y siempre dependen del éxito de las validaciones. Para activar esta configuración, los archivos
YAML actualizados deben estar presentes en cada rama que se vaya a desplegar. Los filtros de ruta pueden hacer que
solo se ejecute el pipeline del componente modificado; un cambio exclusivamente en la documentación no despliega.

## Diagnóstico rápido

| Síntoma | Comprobaciones |
| --- | --- |
| El frontend carga, pero las peticiones API fallan | Revisar `MONGODB_URI`, que las llamadas usen `URL_API`, el estado del servicio Render y el origen CORS `FRONTEND_URL` |
| Error CORS desde Firebase | Confirmar que `FRONTEND_URL` incluye el origen exacto de Hosting, sin rutas ni barras finales innecesarias |
| Render no conecta a Atlas | Revisar la URI, las credenciales configuradas como secreto y la *IP Access List* de Atlas |
| Atlas responde `not authorized` | Identificar la acción denegada (`createCollection`, `collMod`, `dropDatabase`, etc.) y conceder solo el permiso necesario; no asumir que `readWrite` cubre tareas administrativas |
| El pipeline valida, pero no despliega | Confirmar que el YAML actualizado está en `release` o `main`, que no es una ejecución de pull request, y que el grupo/archivo seguro está autorizado y los secretos requeridos están configurados |
| Firebase devuelve la aplicación al visitar una ruta Angular | Confirmar la regla SPA de `frontend/firebase.json`; las rutas de API deben apuntar a Render y no depender de esa reescritura |

## Gestión de secretos

- No versionar archivos `.env`, contraseñas, URI completas de MongoDB, claves de cifrado, JSON de cuentas de
  servicio ni URLs de Deploy Hook.
- Guardar secretos en variables protegidas de Azure DevOps y en la configuración privada del servicio de Render.
- Guardar la cuenta de servicio de Firebase como archivo seguro de Azure DevOps.
- No habilitar el acceso de Atlas desde cualquier IP para resolver problemas de conexión; ajustar la lista a las
  IPs necesarias.
- Si una contraseña o token se guarda o comparte accidentalmente en texto claro, revocarlo o rotarlo y revisar
  dónde se reutilizó.
