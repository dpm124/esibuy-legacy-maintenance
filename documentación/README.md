# Guía de inicio de ESIBuy

Esta guía explica cómo preparar y ejecutar ESIBuy en local. Los comandos de terminal están pensados para PowerShell en Windows.

## A. Configuración inicial

1. **Antes de continuar, sigue la guía [Configuración local mfa.md](<skills-contexto/Configuración local mfa.md>)**. En ella encontrarás los requisitos y los pasos para configurar MongoDB como replica set, el correo y las variables necesarias para la autenticación multifactor.
2. Instala las dependencias del frontend desde la raíz del proyecto:

   ```powershell
   Set-Location .\frontend
   npm.cmd install
   ```

### Base de datos con MongoDB Compass

Abre MongoDB Compass y conéctate al servidor local configurado en la guía de MFA. En el shell integrado de Compass, ejecuta el contenido de [S2-010-inicializar-control-administradores.js](../database/S2-010-inicializar-control-administradores.js). Este script inicializa el control necesario para el bloqueo y la baja de administradores; puedes repetirlo sin reiniciar el contador.

Si quieres cargar datos de prueba, abre en orden los siguientes archivos de `database`, copia el contenido de cada uno y ejecútalo en el shell de Compass:

1. [S2-004-datos-prueba-p1-sin-correos-reales.js](../database/S2-004-datos-prueba-p1-sin-correos-reales.js): categorías y usuarios.
2. [S2-005-datos-prueba-p2.js](../database/S2-005-datos-prueba-p2.js): fichas de administradores, vendedores y clientes.
3. [S2-006-datos-prueba-p3.js](../database/S2-006-datos-prueba-p3.js): productos.
4. [S2-007-datos-prueba-p4.js](../database/S2-007-datos-prueba-p4.js): direcciones y métodos de pago.
5. Opcionalmente, [S2-009-datos-prueba-p6.js](../database/S2-009-datos-prueba-p6.js): pedidos y valoraciones; requiere las cuatro partes anteriores.

**Atención:** estos scripts seleccionan la base `esibuy` y pueden borrar o reemplazar datos. La parte de pedidos y valoraciones elimina los pedidos y valoraciones de los clientes afectados y modifica el stock. Ejecútalos solo en una instancia local de pruebas y consulta las advertencias de [database/README.md](../database/README.md) antes de hacerlo.

El script opcional [S2-008-datos-prueba-p5.js](../database/S2-008-datos-prueba-p5.js) activa TOTP para cuentas de ejemplo, pero **requiere `mongosh` en una terminal**, no el shell de Compass. Sus requisitos y comandos están en el README de la base de datos.

## B. Ejecutar la aplicación

Con MongoDB local iniciado y la configuración de MFA completada, abre dos terminales desde la raíz del proyecto:

1. **Backend**:

   ```powershell
   Set-Location .\backend
   .\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=smtp"
   ```

2. **Frontend**:

   ```powershell
   Set-Location .\frontend
   npm.cmd start
   ```

Abre [http://localhost:4200](http://localhost:4200). El backend utiliza por defecto `http://localhost:8081`. Para detener la aplicación, pulsa `Ctrl+C` en ambas terminales.

## C. Índice de documentación

Las historias, actas y documentos de contexto recogen decisiones y estados de momentos concretos; pueden contener información histórica.

### Guías generales

| Documento | Contenido |
| --- | --- |
| [Configuración local mfa.md](<skills-contexto/Configuración local mfa.md>) | Configuración local de dependencias, correo, MFA y MongoDB. |
| [setup.md](skills-contexto/setup.md) | Guía técnica inicial, dependencias y estructura del frontend y backend. |
| [Integración y Despliegue.md](<skills-contexto/Integración y Despliegue.md>) | Pipelines, Render, MongoDB Atlas, Firebase, MFA y gestión de secretos. |
| [INTEGRACION-DEVELOP.md](skills-contexto/INTEGRACION-DEVELOP.md) | Referencia histórica de integración y pruebas de la rama `develop`. |

### Contexto, diseño y seguridad

| Documento | Contenido |
| --- | --- |
| [Contexto del trabajo enunciado.txt](<skills-contexto/Contexto del trabajo enunciado.txt>) | Contexto original del proyecto y prompt para planificación y apoyo con IA. |
| [Explicación de directorios de frontend y backend.txt](<skills-contexto/Explicación de directorios de frontend y backend.txt>) | Responsabilidades de las carpetas y capas del frontend y backend. |
| [Reglas visuales.txt](<skills-contexto/Reglas visuales.txt>) | Guía de identidad visual y reglas para generar o modificar vistas. |
| [RULESET.pdf](skills-contexto/RULESET.pdf) | Reglas de nomenclatura, estilo y convenciones de desarrollo. |
| [politica-contrasenas.md](seguridad/politica-contrasenas.md) | Requisitos, validación y mantenimiento de la política de contraseñas. |

### Historias de usuario

| Documento | Contenido |
| --- | --- |
| [Historias de usuario seleccionadas - 1er Sprint.pdf](<hdu/Historias de usuario seleccionadas - 1er Sprint.pdf>) | Historias seleccionadas para el primer sprint y sus condiciones de satisfacción. |
| [Historias de usuario seleccionadas - 2do Sprint.pdf](<hdu/Historias de usuario seleccionadas - 2do Sprint.pdf>) | Historias recopiladas para el segundo sprint y sus condiciones de satisfacción. |

### Reuniones del Sprint 1

| Documento | Contenido |
| --- | --- |
| [Preparación Inception.md](<reuniones/Sprint 1/Preparación Inception.md>) | Preguntas y temas preparados para la reunión inicial. |
| [Inception.md](<reuniones/Sprint 1/Inception.md>) | Acta de la reunión inicial sobre las bases y necesidades del proyecto. |
| [Preparación Sprint 1.md](<reuniones/Sprint 1/Preparación Sprint 1.md>) | Acuerdos sobre el alcance e historias del primer sprint. |
| [Daily 1.md](<reuniones/Sprint 1/Daily 1.md>) | Avance inicial de paneles y página principal. |
| [Daily 2.md](<reuniones/Sprint 1/Daily 2.md>) | Avance en alta de productos y cierre de sesión. |
| [Daily 3.md](<reuniones/Sprint 1/Daily 3.md>) | Estado del inicio de sesión, paneles y altas. |
| [Daily 4.md](<reuniones/Sprint 1/Daily 4.md>) | Avances en autenticación y ajustes derivados de feedback. |
| [Daily 5.md](<reuniones/Sprint 1/Daily 5.md>) | Integración de altas y avance en autenticación. |
| [Daily 6.md](<reuniones/Sprint 1/Daily 6.md>) | Finalización de los trabajos de login y altas mencionados en el acta. |
| [Planificación Integración Sprint 1.md](<reuniones/Sprint 1/Planificación Integración Sprint 1.md>) | Coordinación de la integración de ramas y resolución de conflictos. |
| [Preparación Revisión Sprint 1.md](<reuniones/Sprint 1/Preparación Revisión Sprint 1.md>) | Reparto de problemas pendientes y preparación de la presentación. |

### Reuniones del Sprint 2

| Documento | Contenido |
| --- | --- |
| [Reparto de HdU Sprint 2.md](<reuniones/Sprint 2/Reparto de HdU Sprint 2.md>) | Revisión, estimación, dependencias y primera asignación de historias. |
| [Daily 7.md](<reuniones/Sprint 2/Daily 7.md>) | Seguimiento de historias y ajuste del plazo intermedio. |
| [Reparto de HdU Sprint 2 - 2.md](<reuniones/Sprint 2/Reparto de HdU Sprint 2 - 2.md>) | Revisión y reparto de historias pendientes del segundo sprint. |
| [Daily 8.md](<reuniones/Sprint 2/Daily 8.md>) | Seguimiento de trabajo pendiente y fecha de integración acordada. |
| [Preparación Revisión Sprint 2.md](<reuniones/Sprint 2/Preparación Revisión Sprint 2.md>) | Reparto de la exposición y asignación de los últimos fallos detectados. |
