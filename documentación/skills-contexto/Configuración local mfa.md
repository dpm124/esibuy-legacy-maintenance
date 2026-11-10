Esta guía explica cómo dejar un equipo de desarrollo (Windows) listo para probar el inicio de sesión con MFA
(código por correo + Google Authenticator) y la recuperación de contraseña.
Completa las instrucciones de SMTP que ya circulaban en el equipo con los pasos que faltaban y sin los que el
MFA no funciona:
Paso que faltaba	Qué pasa si no se hace
Ejecutar `npm install` tras actualizar `develop`	El frontend no compila: `TS2307: Cannot find module 'qrcode'`
Crear las claves `ESIBUY_OTP_HMAC_KEY` y `ESIBUY_TOTP_AES_KEY`	Al pulsar "Enviar código de verificación" sale "No se puede continuar con este proceso. Inicia la autenticación de nuevo."
Convertir MongoDB en replica set	Al introducir el código de Google Authenticator el backend falla con "Transaction numbers are only allowed on a replica set member or mongos"
> Tiempo estimado: 20–30 minutos la primera vez. Todo se hace **una sola vez** por equipo.
---
Índice
Requisitos previos
Instalar las dependencias nuevas del frontend
Crear la contraseña de aplicación de Gmail
Guardar las variables de correo (SMTP)
Crear las claves criptográficas del MFA
Reiniciar VS Code y comprobar las variables
Convertir MongoDB en replica set
Arrancar el backend con el perfil smtp
Probar el envío de correo (opcional)
Probar el inicio de sesión con MFA
Solución de problemas
Lista de comprobación final
---
0. Requisitos previos
Tener `develop` actualizado (incluye MFA, HU-02, y recuperación de contraseña, HU-06).
Java 21, Node.js y MongoDB instalados (ver `documentación/run.md`).
Una cuenta de Gmail personal. Las cuentas de la universidad suelen tener desactivadas las contraseñas de aplicación.
La app Google Authenticator (o Microsoft Authenticator) en el móvil.
> En todos los comandos se usa `.\mvnw.cmd` (el Maven que viene con el proyecto). Funciona aunque no tengas Maven
> instalado. Si `mvn` te funciona, también vale.
---
1. Instalar las dependencias nuevas del frontend
El MFA añadió la librería `qrcode` (genera el QR de Google Authenticator). Tras hacer pull o merge de `develop`:
```powershell
cd frontend
npm install
```
Usa `npm install` a secas (no `npm install qrcode`): así se instalan exactamente las versiones de `package-lock.json`.
> Regla general: **cada vez que cambie `package.json`, ejecuta `npm install`.**
---
2. Crear la contraseña de aplicación de Gmail
Activa la verificación en dos pasos: https://myaccount.google.com/security → Verificación en dos pasos.
Sin esto no aparece la opción del siguiente paso.
Entra en https://myaccount.google.com/apppasswords.
Escribe un nombre (por ejemplo `ESIBuy local`) y pulsa Crear.
Copia la contraseña de 16 letras (formato `abcd efgh ijkl mnop`). No se vuelve a mostrar.
> Nunca uses tu contraseña normal de Gmail, no la compartas con nadie y no la pegues en ningún fichero del proyecto.
---
3. Guardar las variables de correo (SMTP)
Abre PowerShell y ejecuta (cambia `tucorreo@gmail.com` por tu cuenta):
```powershell
[Environment]::SetEnvironmentVariable("ESIBUY_SMTP_HOST", "smtp.gmail.com", "User")
[Environment]::SetEnvironmentVariable("ESIBUY_SMTP_PORT", "587", "User")
[Environment]::SetEnvironmentVariable("ESIBUY_SMTP_USERNAME", "tucorreo@gmail.com", "User")
```
Guarda la contraseña de aplicación sin que quede a la vista:
```powershell
$segura = Read-Host "Contraseña de aplicación" -AsSecureString
```
Pega la contraseña (clic derecho o Ctrl+V) y pulsa Enter. No se ve nada mientras escribes; es normal. Después:
```powershell
$password = [System.Net.NetworkCredential]::new("", $segura).Password -replace '\s', ''
[Environment]::SetEnvironmentVariable("ESIBUY_SMTP_PASSWORD", $password, "User")
Remove-Variable segura, password
```
> Las variables quedan guardadas en tu usuario de Windows (sin cifrar). Es aceptable solo en tu propio equipo de
> desarrollo; nunca en equipos compartidos ni en producción.
---
4. Crear las claves criptográficas del MFA
Este paso no estaba en las instrucciones de SMTP y es imprescindible. El backend necesita dos claves:
Variable	Para qué sirve
`ESIBUY_OTP_HMAC_KEY`	Generar y comprobar los códigos de 6 dígitos que se envían por correo
`ESIBUY_TOTP_AES_KEY`	Cifrar en MongoDB el secreto de Google Authenticator
> **Ojo:** si falta `ESIBUY_OTP_HMAC_KEY`, el backend arranca sin avisar, pero al pedir el código de correo responde
> un 409 y el frontend muestra *"No se puede continuar con este proceso"*. El mensaje no dice que falte la clave.
En PowerShell, copia y pega este bloque completo:
```powershell
function Nueva-Clave {
    $bytes = New-Object byte[] 32
    $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    $rng.GetBytes($bytes)
    $rng.Dispose()
    [Convert]::ToBase64String($bytes)
}

[Environment]::SetEnvironmentVariable("ESIBUY_OTP_HMAC_KEY", (Nueva-Clave), "User")
[Environment]::SetEnvironmentVariable("ESIBUY_TOTP_AES_KEY", (Nueva-Clave), "User")
```
Genera dos claves aleatorias distintas (32 bytes en Base64) y las guarda sin mostrarlas.
> - **Ejecútalo una sola vez.** Si lo repites, la clave AES cambia y el Google Authenticator que ya hubieras
>   configurado deja de funcionar (habría que volver a vincularlo).
> - Son claves de desarrollo personales: no hace falta compartirlas, salvo que varias personas usen la **misma** base
>   de datos (en ese caso, todos deben usar las mismas).
> - Nunca se suben a GitHub ni a `application.properties`.
---
5. Reiniciar VS Code y comprobar las variables
Las variables solo las ven los programas que se abren después de crearlas.
Cierra todas las ventanas de VS Code y todas las terminales (PowerShell, CMD, Git Bash…).
Abre una PowerShell nueva y comprueba:
```powershell
echo $env:ESIBUY_SMTP_HOST            # smtp.gmail.com
echo $env:ESIBUY_SMTP_USERNAME        # tu correo
[bool]$env:ESIBUY_SMTP_PASSWORD       # True
[bool]$env:ESIBUY_OTP_HMAC_KEY        # True
[bool]$env:ESIBUY_TOTP_AES_KEY        # True
```
Si alguna sale vacía o `False`, repite el paso correspondiente (3 o 4) y vuelve a cerrar VS Code del todo.
---
6. Convertir MongoDB en replica set
Este paso tampoco estaba en las instrucciones y es imprescindible. Los pasos de Google Authenticator y la
finalización del inicio de sesión usan transacciones de MongoDB, y MongoDB solo las admite si funciona como
replica set. Un MongoDB normal ("standalone") las rechaza con:
```
Transaction numbers are only allowed on a replica set member or mongos
```
Primero averigua cómo tienes instalado MongoDB:
```powershell
Get-Service MongoDB    # si sale "Running" → opción A
docker ps              # si aparece un contenedor de mongo → opción B
```
Opción A — MongoDB instalado en Windows (servicio)
A.1. Editar la configuración
Abre el Bloc de notas como administrador (tecla Windows → escribe Bloc de notas → clic derecho →
Ejecutar como administrador).
Archivo → Abrir y pega la ruta (cambia `9.0` por tu versión si es otra):
```
   C:\Program Files\MongoDB\Server\9.0\bin\mongod.cfg
   ```
En el desplegable de abajo a la derecha elige "Todos los archivos (*.*)" para que aparezca.
Busca la línea `#replication:` y sustitúyela por estas dos (la segunda con 2 espacios, nunca tabulador):
```yaml
   replication:
     replSetName: rs0
   ```
Si no existe `#replication:`, añade las dos líneas al final.
Guarda (Ctrl+S).
A.2. Reiniciar el servicio (PowerShell como administrador):
```powershell
Restart-Service MongoDB
Get-Service MongoDB    # debe seguir en "Running"
```
Si queda en `Stopped`, casi siempre es la sangría: revisa que `replSetName` lleve exactamente 2 espacios.
A.3. Inicializar el replica set
> **Importante:** justo después de reiniciar, conectarse a `localhost:27017` en Compass da **timeout**. Es normal:
> el replica set todavía no está inicializado y Compass no encuentra un servidor principal. Hay que conectarse en
> modo directo.
En Compass: New connection → en el campo URI pega:
```
   mongodb://localhost:27017/?directConnection=true
   ```
y pulsa Connect.
Abre el shell (>_, abajo a la izquierda) y ejecuta:
```js
   rs.initiate({ _id: "rs0", members: [{ _id: 0, host: "localhost:27017" }] })
   ```
Debe responder `{ ok: 1 }`.
Espera unos segundos y comprueba:
```js
   db.hello().setName           // 'rs0'
   db.hello().isWritablePrimary // true
   ```
A partir de aquí ya puedes conectarte normalmente a `localhost:27017`. Los datos se conservan y el cambio es
permanente (sobrevive a reinicios de Windows).
Opción B — MongoDB en Docker
Si usas el contenedor de `run.md`, créalo como replica set conservando los datos:
```powershell
# 1. Nombre del volumen con tus datos
docker inspect esibuy-mongodb --format "{{range .Mounts}}{{.Name}}{{end}}"

# 2. Parar el contenedor viejo (no se borra) y crear uno nuevo con el mismo volumen
docker stop esibuy-mongodb
docker run --name esibuy-mongodb-rs -p 27017:27017 -v NOMBRE_DEL_VOLUMEN:/data/db -d mongo --replSet rs0

# 3. Inicializar el replica set
docker exec -it esibuy-mongodb-rs mongosh --eval "rs.initiate({_id:'rs0',members:[{_id:0,host:'localhost:27017'}]})"
```
Desde entonces se arranca con `docker start esibuy-mongodb-rs`.
Si empiezas de cero (sin datos que conservar):
```powershell
docker run --name esibuy-mongodb -p 27017:27017 -d mongo --replSet rs0
docker exec -it esibuy-mongodb mongosh --eval "rs.initiate({_id:'rs0',members:[{_id:0,host:'localhost:27017'}]})"
```
> En ambos casos el backend sigue usando `mongodb://localhost:27017/esibuy`; no hay que cambiar nada en el código.
---
7. Arrancar el backend con el perfil smtp
Desde ahora, el backend se arranca siempre así:
```powershell
cd backend
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=smtp"
```
Al principio de la consola debe aparecer:
```
The following 1 profile is active: "smtp"
```
Si pone `No active profile set`, no se enviarán correos y el MFA no podrá mandar códigos.
El frontend se arranca como siempre (`cd frontend` → `npm start`).
---
8. Probar el envío de correo (opcional)
Sirve para comprobar que la configuración de Gmail es correcta sin pasar por el navegador. En una terminal, dentro
de `backend`:
```powershell
$env:ESIBUY_RUN_SMTP_IT = "true"
$env:ESIBUY_SMTP_TEST_TO = "tucorreo@gmail.com"
.\mvnw.cmd "-Dtest=CorreoSmtpIntegracionTest" test
```
Resultado esperado: `Tests run: 1, Failures: 0, Errors: 0, Skipped: 0` y `BUILD SUCCESS`, y un correo con el código
de prueba `000000` (mira también en Spam).
Estas dos variables `$env:` solo duran mientras la terminal esté abierta; no hacen falta para el uso normal.
---
9. Probar el inicio de sesión con MFA
Abre http://localhost:4200 → Iniciar sesión con un usuario de prueba (contraseña `Esibuy2026`).
Pulsa Enviar código de verificación una sola vez y escribe el código que llega al correo.
Escanea el QR con Google Authenticator e introduce el código de 6 dígitos que muestra la app.
Si el usuario lo requiere (los administradores, siempre), confirma el tercer factor con el nuevo código de correo.
Entrarás en la página principal de tu rol.
> - Desde que escribes la contraseña tienes **10 minutos** para completar el proceso. Si caduca, vuelve a empezar.
> - Si un intento falla a mitad, borra de Google Authenticator la entrada de ESIBuy de ese intento antes de reintentar.
---
10. Solución de problemas
Síntoma	Causa	Solución
`TS2307: Cannot find module 'qrcode'` al compilar el frontend	Falta la dependencia nueva	`npm install` en `frontend` (paso 1)
"No se puede continuar con este proceso. Inicia la autenticación de nuevo." al pulsar Enviar código	Falta `ESIBUY_OTP_HMAC_KEY`, el backend no ve las variables, el proceso caducó (10 min) o se pulsó dos veces	Pasos 4 y 5; cerrar VS Code del todo; empezar el inicio de sesión de nuevo y pulsar una sola vez
Error 500 con `Transaction numbers are only allowed on a replica set member or mongos` al introducir el código de Google Authenticator	MongoDB no es replica set	Paso 6
Compass da timeout al conectar a `localhost:27017` tras configurar el replica set	El replica set aún no está inicializado	Conectar con `mongodb://localhost:27017/?directConnection=true` y ejecutar `rs.initiate(...)` (paso 6, A.3)
El servicio MongoDB queda en `Stopped` tras editar `mongod.cfg`	Sangría incorrecta (tabulador o nº de espacios)	Dejar `replication:` pegado a la izquierda y `replSetName: rs0` con 2 espacios; ver `C:\Program Files\MongoDB\Server\9.0\log\mongod.log`
`535 Username and Password not accepted`	Se usó la contraseña normal de Gmail o está mal copiada	Repetir los pasos 2 y 3
`Could not resolve placeholder 'ESIBUY_SMTP_HOST'`	La terminal no ve las variables	Cerrar VS Code por completo y volver a abrirlo (paso 5)
`Connection timed out` al enviar correo	La red bloquea el puerto 587 (algunas wifis de la universidad)	Probar con otra red o con los datos del móvil
No llega el correo	Filtro de spam	Revisar la carpeta Spam
En Google no aparece "Contraseñas de aplicación"	Falta la verificación en dos pasos o es una cuenta de la universidad	Activarla o usar una cuenta de Gmail personal
El test `CorreoSmtpIntegracionTest` sale `Skipped: 1`	Falta `ESIBUY_RUN_SMTP_IT` en esa terminal	`$env:ESIBUY_RUN_SMTP_IT = "true"` (paso 8)
---
11. Lista de comprobación final
[ ] `npm install` ejecutado en `frontend` tras actualizar `develop`.
[ ] Contraseña de aplicación de Gmail creada.
[ ] Variables `ESIBUY_SMTP_HOST`, `ESIBUY_SMTP_PORT`, `ESIBUY_SMTP_USERNAME` y `ESIBUY_SMTP_PASSWORD` guardadas.
[ ] Claves `ESIBUY_OTP_HMAC_KEY` y `ESIBUY_TOTP_AES_KEY` generadas una sola vez.
[ ] VS Code cerrado y abierto de nuevo; las cinco comprobaciones del paso 5 son correctas.
[ ] MongoDB como replica set: `db.hello().setName` devuelve `'rs0'`.
[ ] Backend arrancado con `"-Dspring-boot.run.profiles=smtp"` y el log muestra `profile is active: "smtp"`.
[ ] Inicio de sesión con MFA completado de principio a fin.
---
Notas para el responsable del despliegue
En Render hay que configurar como variables de entorno del servicio las mismas claves (`ESIBUY_OTP_HMAC_KEY`,
`ESIBUY_TOTP_AES_KEY`), la conexión de MongoDB y el correo. Ver el documento de variables de entorno del MFA.
La base de datos del despliegue también debe admitir transacciones (replica set; por ejemplo, MongoDB Atlas lo
es por defecto).
El plan gratuito de Render bloquea los puertos SMTP (25, 465 y 587): el envío de correo por SMTP no funcionará ahí
sin cambiar de plan o de proveedor de correo.