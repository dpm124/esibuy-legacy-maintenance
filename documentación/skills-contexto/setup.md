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
| `FRONTEND_URL` | `http://localhost:4200` | Origen permitido por CORS |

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

Angular quedara disponible normalmente en:

```text
http://localhost:4200
```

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
2. Abrir una terminal para el backend y ejecutar `./mvnw.cmd spring-boot:run`.
3. Abrir otra terminal para el frontend y ejecutar `npm start`.
4. Crear primero las pruebas cuando la funcionalidad forme parte del porcentaje definido para TDD.
5. Implementar el flujo completo siguiendo la historia de usuario y sus tareas.
6. Validar backend y frontend antes de integrar los cambios.
7. Revisar seguridad, calidad y cobertura antes de cerrar la tarea.


## 10. Consideraciones de seguridad

- No subir contrasenas, tokens ni cadenas de conexion con credenciales.
- Usar variables de entorno para configuracion sensible.
- Mantener `FRONTEND_URL` restringida a los dominios necesarios.
- Validar todos los datos recibidos desde el frontend.
- No considerar CORS como un mecanismo de autenticacion o autorizacion.
- Aplicar RBAC en los endpoints cuando se implemente la seguridad.
- Revisar las dependencias y ejecutar analisis de vulnerabilidades antes de integrar cambios.