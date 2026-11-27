# ESIBuy: guia de setup y documentacion tecnica

## 1. Proposito

Este documento explica como preparar, ejecutar y validar el entorno inicial de ESIBuy.
Tambien sirve como referencia de la estructura del proyecto y de las decisiones tomadas durante la configuracion inicial.

ESIBuy es una plataforma universitaria de comercio electronico con:

- Backend en Java y Spring Boot.
- Persistencia en MongoDB.
- Frontend en Angular.
- Pruebas y control de calidad integrados en el flujo de desarrollo.
- Configuracion preparada para separar desarrollo local y futuros entornos de despliegue.

## 2. Estado actual

La configuracion inicial incluye:

- Proyecto Spring Boot 4.1.1.
- Java objetivo 21 en Maven. El entorno utilizado tambien permite ejecutar el proyecto con Java 25.
- Maven Wrapper (`mvnw` y `mvnw.cmd`), por lo que no es necesario instalar Maven globalmente.
- Spring Data MongoDB.
- Spring Web MVC.
- Validacion de datos.
- Actuator para comprobaciones basicas de estado.
- Proyecto Angular 21.2 con routing y estilos SCSS.
- Componente inicial de Angular sustituido por una vista minima de ESIBuy.
- Configuracion CORS para permitir peticiones desde Angular.
- Estructura de paquetes preparada para desarrollar las funcionalidades del sistema.


## 3. Requisitos previos

Se recomienda disponer de las siguientes herramientas:

| Herramienta | Version utilizada o recomendada     |
| ----------- | ----------------------------------- |
| Java        | 21 o superior                       |
| Node.js     | 24.x                                |
| npm         | 11.x                                |
| MongoDB     | Servidor local en el puerto 27017   |
| Git         | Version actual                      |
| mkcert      | Solo para el HTTPS local (seccion 11) |

Maven no es un requisito global porque el backend incluye Maven Wrapper.

Para comprobar las herramientas desde PowerShell:

```powershell
java -version
node --version
npm --version
git --version
```

## 4. MongoDB local

La configuracion por defecto espera una instancia local de MongoDB:

```text
mongodb://localhost:27017/esibuy
```

MongoDB debe estar iniciado antes de ejecutar el backend. La base de datos y sus colecciones se crearan cuando la aplicacion las necesite.

Si MongoDB se ejecuta con Docker, un ejemplo basico es:

```powershell
docker run --name esibuy-mongodb -p 27017:27017 -d mongo
```

Para utilizar otra instancia, se puede establecer `MONGODB_URI` antes de iniciar Spring Boot:

```powershell
$env:MONGODB_URI = "mongodb://usuario:contrasena@servidor:27017/esibuy?authSource=admin"
```

No se deben guardar credenciales reales en el repositorio.

## 5. Estructura del proyecto

```text
Proyecto-Integrado/
├── backend/
│   ├── mvnw
│   ├── mvnw.cmd
│   ├── pom.xml
│   └── src/
│       ├── main/
│       │   ├── java/esibuy/
│       │   │   ├── config/
│       │   │   ├── exception/
│       │   │   ├── identidad/
│       │   │   │   ├── config/
│       │   │   │   ├── controller/
│       │   │   │   ├── dto/
│       │   │   │   ├── mapper/
│       │   │   │   ├── model/
│       │   │   │   ├── repository/
│       │   │   │   └── service/
│       │   │   ├── security/
│       │   │   └── tienda/
│       │   │       ├── controller/
│       │   │       ├── dto/
│       │   │       ├── mapper/
│       │   │       ├── model/
│       │   │       ├── repository/
│       │   │       └── service/
│       │   └── resources/
│       │       ├── application.properties
│       │       └── static/
│       └── test/java/esibuy/
│           ├── config/
│           ├── identidad/
│           ├── security/
│           ├── TDD/
│           └── tienda/
├── frontend/
│   ├── angular.json
│   ├── package.json
│   ├── public/
│   └── src/
│       ├── app/              # Configuracion de la aplicacion y rutas
│       ├── components/       # Componentes reutilizables, incluido el AppShell
│       ├── pages/            # Vistas y funcionalidades individuales
│       ├── services/         # Servicios comunes, de identidad y de tienda
│       ├── styles/           # Estilos globales y tipografia
│       ├── types/            # Interfaces y modelos del frontend
│       └── utils/            # Utilidades compartidas
├── database/
│   ├── README.md             # Esquema y advertencias de los datos de prueba
│   └── S2-*.js              # Scripts de datos de prueba
└── documentación/
    ├── hdu/
    ├── reuniones/
    ├── seguridad/
    └── skills-contexto/
```

### 5.1. Backend

El backend se organiza por modulos funcionales dentro del mismo proyecto Spring Boot:

- `identidad`: registro, inicio de sesion, usuarios, roles y autenticacion.
- `tienda`: catalogo, productos, categorias, carrito y operaciones de tienda.
- `config`: configuraciones generales de Spring, como CORS.
- `exception`: excepciones y respuestas de error compartidas.
- `security`: autenticacion, autorizacion y medidas de seguridad compartidas.

Cada modulo funcional contiene sus propias capas:

- `controller`: endpoints HTTP del modulo.
- `service`: reglas de negocio del modulo.
- `dto`: objetos intercambiados con el frontend.
- `model`: entidades y documentos MongoDB del modulo.
- `repository`: acceso a MongoDB del modulo.
- `mapper`: conversion entre modelos internos y DTOs.

Esta organizacion evita mezclar la logica de identidad con la logica de tienda y permite que ambos modulos evolucionen dentro del mismo backend.

### 5.2. Frontend

El frontend se organiza por responsabilidad:

- `app`: configuracion de Angular, rutas y guards.
- `components`: codigo reutilizado por varias paginas o compartido por toda la aplicacion, como `AppShell`.
- `pages`: vistas y funcionalidades individuales, incluido el registro.
- `services`: llamadas a la API y el interceptor HTTP de autenticacion.
- `styles`: tipografia, variables de diseño y estilos comunes.
- `types`: interfaces y modelos utilizados por el frontend.

No se mantienen carpetas `assets`, `hooks`, `layouts` ni `store`: los recursos multimedia de productos se sirven desde el backend, y actualmente no hay hooks, layouts o estado global que justifiquen esas ubicaciones. La estructura de pagina compartida vive en `components`.

`utils` se reserva para funciones auxiliares genericas y puras que no pertenecen a una pagina, servicio, componente o configuracion concreta. Los guards forman parte de `app` y los interceptors de `services`; como no hay utilidades puras compartidas actualmente, no se crea esa carpeta.

### 5.3. Documentacion y calidad

La carpeta `docs` recoge los entregables de las asignaturas y del proyecto:

- Requisitos funcionales y no funcionales.
- Riesgos.
- Preguntas y acuerdos de Inception.
- Historias de usuario.
- Tareas de implementacion.
- Arquitectura.
- Seguridad.
- Calidad y reuniones.

## 6. Configuracion del backend

El archivo `backend/src/main/resources/application.properties` contiene:

```properties
spring.application.name=ESIBuyBackend
spring.mongodb.uri=${MONGODB_URI:mongodb://localhost:27017/esibuy}
server.port=${SERVER_PORT:8081}
esibuy.cors.allowed-origin=${FRONTEND_URL:http://localhost:4200}
```

Las variables disponibles son:

| Variable | Valor por defecto | Uso |
| --- | --- | --- |
| `MONGODB_URI` | `mongodb://localhost:27017/esibuy` | Conexion con MongoDB |
| `SERVER_PORT` | `8081` | Puerto HTTP del backend |
| `FRONTEND_URL` | `https://localhost:4200,http://localhost:4200` y el dominio de Firebase | Origenes permitidos por CORS |

### CORS

`CorsConfig` permite peticiones al backend desde el origen configurado en `FRONTEND_URL`.
La configuracion se aplica a las rutas `/api/**` y permite los metodos `GET`, `POST`, `PUT`, `PATCH`, `DELETE` y `OPTIONS`.

Las credenciales estan habilitadas para poder trabajar posteriormente con sesiones o mecanismos de autenticacion que las necesiten.
En produccion, `FRONTEND_URL` debe apuntar al dominio real del frontend y no debe configurarse con un comodin.

## 7. Ejecucion del backend

Desde PowerShell:

```powershell
Set-Location .\backend
.\mvnw.cmd spring-boot:run
```

El backend quedara disponible en:

```text
http://localhost:8081
```

Para trabajar con HTTPS local (HDU 399, seccion 11) se arranca con el perfil `https` y el backend queda en `https://localhost:8081`.

El endpoint de Actuator puede utilizarse para una comprobacion basica:

```text
http://localhost:8081/actuator/health
```

Para crear un paquete ejecutable:

```powershell
Set-Location .\backend
.\mvnw.cmd clean package
```

Para ejecutar las pruebas:

```powershell
Set-Location .\backend
.\mvnw.cmd test
```

## 8. Ejecucion del frontend

Instalar las dependencias desde la carpeta del frontend:

```powershell
Set-Location .\frontend
npm install
```

Iniciar el servidor de desarrollo:

```powershell
npm start
```

Angular sirve por HTTPS (HDU 399) y quedara disponible normalmente en:

```text
https://localhost:4200
```

Si `npm start` falla por no encontrar `certs/localhost.pem`, generar los certificados siguiendo la seccion 11.2.

Para compilar el frontend:

```powershell
npm run build
```

Para ejecutar las pruebas configuradas por Angular:

```powershell
npm test
```

## 9. Flujo de trabajo recomendado

1. Iniciar MongoDB.
2. Abrir una terminal para el backend y ejecutar `./mvnw.cmd spring-boot:run` con el perfil `https` (seccion 11.3).
3. Abrir otra terminal para el frontend y ejecutar `npm start`.
4. Crear primero las pruebas cuando la funcionalidad forme parte del porcentaje definido para TDD.
5. Implementar el flujo completo siguiendo la historia de usuario y sus tareas.
6. Validar backend y frontend antes de integrar los cambios.
7. Revisar seguridad, calidad y cobertura antes de cerrar la tarea.


## 10. Consideraciones de seguridad

- No subir contrasenas, tokens ni cadenas de conexion con credenciales.
- Usar variables de entorno para configuracion sensible.
- Mantener `FRONTEND_URL` restringida a los dominios necesarios.
- No subir certificados ni claves privadas: `certs/`, `*.p12` y `*-key.pem` estan en `.gitignore` (seccion 11).
- Validar todos los datos recibidos desde el frontend.
- No considerar CORS como un mecanismo de autenticacion o autorizacion.
- Aplicar RBAC en los endpoints cuando se implemente la seguridad.
- Revisar las dependencias y ejecutar analisis de vulnerabilidades antes de integrar cambios.


## 11. HTTPS local, cabeceras de seguridad y sesion (HDU 399)

### 11.1 Que se consigue

| Parte | Direccion | Que ocurre |
| --- | --- | --- |
| Backend | `https://localhost:8081` | Spring Boot sirve por HTTPS con un certificado PKCS12 local |
| Backend (HTTP) | `http://localhost:8080` | Solo redirige (302) a `https://localhost:8081`; no sirve nada |
| Frontend | `https://localhost:4200` | `npm start` sirve por HTTPS (`ng serve` con SSL) |
| Cabeceras | todas las respuestas | HSTS (solo por HTTPS) y CSP, ver 11.5 |

El HTTPS de produccion ya lo ponen Render (API) y Firebase Hosting (web): esta seccion es para trabajar en local.

### 11.2 Generar y confiar en el certificado (una vez por persona)

Instalar mkcert y crear la autoridad local de confianza. `mkcert -install` pide confirmacion porque anade una CA a Windows y a los navegadores:

```powershell
winget install FiloSottile.mkcert
mkcert -install
```

Si no existe `winget`, instalarlo con `choco install mkcert`. Despues, desde la raiz del repositorio, generar los certificados en la carpeta `certs/`:

```powershell
New-Item -ItemType Directory -Force .\certs | Out-Null
Set-Location .\certs
mkcert -pkcs12 -p12-file localhost.p12 localhost 127.0.0.1 ::1
mkcert -cert-file localhost.pem -key-file localhost-key.pem localhost 127.0.0.1 ::1
Set-Location ..
```

- `localhost.p12` lo usa el backend y `localhost.pem` / `localhost-key.pem` los usa Angular.
- La contrasena del `.p12` que crea mkcert es `changeit`.
- `certs/`, `*.p12` y `*-key.pem` estan en `.gitignore`: nunca se suben. Tampoco se comparte la carpeta que muestra `mkcert -CAROOT` (contiene la clave de la CA local).
- Cerrar y volver a abrir el navegador despues de `mkcert -install`. Si Firefox sigue avisando, instalar `certutil` o importar la CA desde `mkcert -CAROOT`.

### 11.3 Arrancar con HTTPS

Backend (el perfil `https` carga `application-https.properties`):

```powershell
Set-Location .\backend
$env:ESIBUY_SSL_KEYSTORE_PASSWORD = "changeit"
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=https"
```

Si ademas hay que iniciar sesion (el MFA envia codigos por correo con el perfil `smtp`, ver `Configuración local mfa.md`), se arrancan los dos perfiles a la vez:

```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=smtp,https"
```

Frontend:

```powershell
Set-Location .\frontend
npm start
```

Abrir `https://localhost:4200`. Sin el perfil `https` el backend sigue en `http://localhost:8081` (asi arrancan los tests, Render y Azure Pipelines), pero el frontend ya no podria llamarle desde una pagina HTTPS: para trabajar en local usar siempre el perfil `https`.

Variables del perfil `https`:

| Variable | Valor por defecto | Uso |
| --- | --- | --- |
| `ESIBUY_SSL_KEYSTORE_PASSWORD` | sin valor (obligatoria) | Contrasena del `.p12` (`changeit` si lo creo mkcert) |
| `ESIBUY_SSL_KEYSTORE` | `file:../certs/localhost.p12` | Ruta del `.p12`; el valor por defecto vale si se arranca desde `backend/` |
| `ESIBUY_HTTP_PORT` | `8080` | Puerto HTTP que solo redirige a HTTPS |
| `ESIBUY_HSTS_MAX_AGE` | `300` en local, `31536000` sin perfil | Segundos de HSTS |
| `FRONTEND_URL` | incluye `https://localhost:4200` | Origenes permitidos por CORS |

### 11.4 Como comprobarlo

```powershell
curl.exe -i --ssl-no-revoke https://localhost:8081/api/categorias/publicas
curl.exe -i http://localhost:8080/api/categorias/publicas
```

- `--ssl-no-revoke` hace falta en Windows: `curl.exe` intenta comprobar la revocacion del certificado y los de mkcert no tienen donde consultarla. Solo se salta esa comprobacion; el certificado y su CA se siguen validando.
- La primera debe dar `200` con `Strict-Transport-Security` y `Content-Security-Policy` y sin avisos de certificado.
- La segunda debe dar `302` con `Location: https://localhost:8081/api/categorias/publicas`.
- En el navegador: candado sin aviso en `https://localhost:4200`, y en DevTools la pestana Console sin mensajes `Refused to ...` (esos mensajes son la CSP bloqueando algo).
- Pruebas automaticas: `CabecerasSeguridadTest`, `RedireccionHttpAHttpsTest` y `PropiedadesHttpsTest` en el backend.

### 11.5 Cabeceras: HSTS y CSP

| Cabecera | Donde se configura | Valor |
| --- | --- | --- |
| HSTS de la API | `ConfiguracionSeguridad` (`esibuy.seguridad.hsts-max-age`) | `max-age` de 1 ano e `includeSubDomains`; 300 s con el perfil `https` |
| CSP de la API | `ConfiguracionSeguridad.POLITICA_CSP_API` | `default-src 'none'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'` |
| HSTS y CSP de la web en produccion | `frontend/firebase.json` | `script-src 'self'`; solo permite conectar con la API de Render |
| CSP de la web en local | `frontend/angular.json` (`serve.options.headers`) | Igual que produccion, pero con `https://localhost:8081` y `wss://localhost:4200` |

- Spring Security solo envia HSTS en respuestas servidas por HTTPS. En local se acorta a 300 s porque el navegador recuerda HSTS por nombre de host y con un ano dejaria todo `localhost` forzado a HTTPS. En Render el proxy termina el HTTPS y `server.forward-headers-strategy=native` hace que el servidor lo sepa.
- La CSP de la web solo permite ejecutar scripts del propio origen (`script-src 'self'`, sin `unsafe-inline` ni `unsafe-eval`). `style-src` admite `unsafe-inline` porque Angular inserta los estilos de los componentes en linea y en un hosting estatico no puede haber un nonce por respuesta.
- Por esa misma CSP, el build de produccion tiene `optimization.styles.inlineCritical: false` en `angular.json`: si no, Angular anade `onload="this.media='all'"` al `<link>` de estilos, el navegador bloquea ese manejador y la web saldria sin estilos.
- Si la web necesita cargar algo de otro origen (una API, imagenes, fuentes), hay que anadir ese origen en `angular.json` y en `firebase.json`.

### 11.6 Proteccion de la sesion (tarea 402)

Alternativa aplicada: el token de sesion se sigue guardando en el navegador (`localStorage`, clave `esibuy_sesion`) y se envia en la cabecera `Authorization: Bearer`. Lo que lo protege:

1. Viaja cifrado: API y web van por HTTPS y HSTS evita volver a HTTP.
2. La CSP impide ejecutar scripts que no sean de la aplicacion, que es la via con la que se robaria un token de `localStorage`.
3. El frontend no tiene sumideros habituales de XSS: no usa `innerHTML`, `bypassSecurityTrust*`, `eval` ni `iframe`, y Angular escapa las plantillas.
4. La sesion se controla en el servidor (HU-07): se guarda el hash del token en la coleccion `sesiones`, caduca y se invalida al cerrar sesion, asi que un token robado deja de servir.
5. El token nunca va en la URL.

Limite conocido: `localStorage` lo puede leer cualquier script que si llegue a ejecutarse en la pagina. La CSP lo reduce, no lo elimina.

Alternativa descartada por coste: cookie `HttpOnly; Secure; SameSite=Strict`, que JavaScript no puede leer. Obliga a activar la proteccion CSRF (hoy desactivada porque el token va en cabecera), cambiar `FiltroAutenticacionSesion`, el login y el cierre de sesion para usar la cookie, y enviar `withCredentials` desde el frontend (el CORS ya permite credenciales). Se estima en unas 8 horas entre backend y frontend.

### 11.7 Problemas frecuentes

| Sintoma | Causa y solucion |
| --- | --- |
| El backend no arranca con `keystore password was incorrect` | Falta `ESIBUY_SSL_KEYSTORE_PASSWORD` o no es la del `.p12` (`changeit` si lo creo mkcert) |
| El backend no arranca con `localhost.p12` no encontrado | Arrancar desde `backend/` o definir `ESIBUY_SSL_KEYSTORE` con la ruta completa |
| `npm start` falla con `ENOENT` sobre `certs/localhost.pem` | Faltan los certificados: repetir 11.2 |
| `curl.exe` falla con `CRYPT_E_NO_REVOCATION_CHECK` | Anadir `--ssl-no-revoke` al comando (el navegador no tiene este problema) |
| El navegador avisa de que la conexion no es privada | Ejecutar `mkcert -install` y reiniciar el navegador |
| `http://localhost:8081` responde 400 | Es lo esperado con el perfil `https`: usar `https://localhost:8081` (o `http://localhost:8080`, que redirige) |
| La web sale sin datos y la consola muestra `Refused to connect` | La CSP bloquea un origen: anadirlo en `angular.json` (local) y `firebase.json` (produccion) |
| Otras aplicaciones de `localhost` se abren por HTTPS | El navegador recuerda HSTS por host: borrarlo en `chrome://net-internals/#hsts` (`localhost`) |
