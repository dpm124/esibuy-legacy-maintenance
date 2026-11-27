# ESIBuy 🛒

ESIBuy es una plataforma web de comercio electrónico desarrollada como parte de la **Práctica Integrada ISO** de la Escuela Superior de Informática.

El objetivo del proyecto es construir una aplicación de e-commerce segura, escalable y accesible desde navegador, que permita a clientes buscar y comprar productos, a vendedores gestionar su catálogo y pedidos, y a administradores supervisar y gestionar la plataforma.

---

## 📋 Descripción

ESIBuy proporciona las funcionalidades principales de una plataforma de comercio electrónico:

* Registro e inicio de sesión de usuarios.
* Gestión de perfiles, direcciones y métodos de pago.
* Búsqueda y filtrado de productos.
* Consulta detallada de productos.
* Gestión del carrito de compra.
* Gestión y seguimiento de pedidos.
* Favoritos y listas de deseos.
* Valoraciones de productos comprados.
* Gestión de productos, precios, stock y ofertas.
* Estadísticas para vendedores.
* Administración de usuarios, vendedores y categorías.
* Gestión de incidencias.
* Control de acceso basado en roles.
* Autenticación multifactor.
* Medidas específicas de seguridad y calidad del software.

---

## 👥 Roles

La plataforma contempla los siguientes tipos de usuario.

### Administrador

Responsable de la administración general de ESIBuy.

Entre sus responsabilidades se encuentran:

* Gestionar usuarios.
* Gestionar vendedores.
* Gestionar categorías.
* Gestionar incidencias.
* Gestionar la configuración general de la plataforma.
* Crear otros administradores.
* Consultar información gestionada por vendedores en modo de solo lectura.
* Bloquear y desbloquear usuarios.

### Vendedor

Responsable de gestionar los productos que comercializa.

Puede:

* Crear productos.
* Consultar productos.
* Modificar productos.
* Eliminar productos.
* Activar y desactivar productos.
* Gestionar precios.
* Gestionar stock y disponibilidad.
* Gestionar ofertas.
* Consultar los pedidos asociados a sus productos.
* Consultar estadísticas de ventas, valoraciones y stock.

### Cliente

Usuario que utiliza ESIBuy para consultar y comprar productos.

Puede:

* Buscar productos.
* Filtrar productos por diferentes criterios.
* Consultar información detallada.
* Añadir productos al carrito.
* Realizar pedidos.
* Gestionar direcciones.
* Gestionar métodos de pago.
* Consultar su historial de compras.
* Cancelar pedidos cuando sea posible.
* Realizar seguimiento de envíos.
* Guardar productos como favoritos o en listas de deseos.
* Valorar productos que haya comprado previamente.

Existen dos tipos de cliente:

* **Cliente Estándar**
* **Cliente Premium**

Las diferencias funcionales entre ambos se concretarán dentro de los requisitos del producto.

---

## 🔎 Búsqueda y catálogo

Los clientes podrán consultar el catálogo y aplicar filtros según:

* Categoría.
* Precio.
* Valoración.
* Disponibilidad.

Cada producto dispondrá de información detallada suficiente para permitir al cliente tomar una decisión de compra.

---

## 🛒 Carrito y pedidos

ESIBuy contará con un carrito de compra desde el que el cliente podrá preparar sus pedidos.

El sistema permitirá:

1. Añadir productos al carrito.
2. Gestionar los productos seleccionados.
3. Realizar un pedido.
4. Consultar pedidos anteriores.
5. Consultar el estado de un pedido.
6. Cancelar un pedido cuando su estado lo permita.
7. Realizar seguimiento del envío.

---

## ⭐ Valoraciones

Los clientes podrán valorar productos adquiridos a través de ESIBuy.

Como regla de negocio fundamental:

> Un cliente solo podrá valorar un producto si existe una compra previa de dicho producto asociada a su cuenta.

---

## 🔐 Seguridad

La seguridad constituye una parte fundamental del proyecto.

ESIBuy deberá incorporar, entre otras medidas:

* Control de acceso basado en roles mediante **RBAC**.
* Política segura de contraseñas.
* Registro seguro de usuarios.
* Recuperación segura de contraseñas.
* Gestión y protección de sesiones.
* Comunicaciones mediante **HTTPS**.
* Protección de información sensible almacenada en base de datos.
* Protección adecuada de los datos relacionados con pagos.
* Segundo factor de autenticación.
* Tercer factor de autenticación.
* Medidas de seguridad adicionales a nivel de base de datos.
* Análisis y Gestión de Riesgos conforme a **ISO/IEC 27001:2022**.
* Aplicación de principios de seguridad definidos en **CCN-CERT BP/28**.
* Análisis automatizado del código para detectar vulnerabilidades.

El objetivo del proyecto es mantener:

* **0 vulnerabilidades de severidad bloqueante.**
* **0 vulnerabilidades de severidad crítica.**

Las vulnerabilidades detectadas deberán ser analizadas por el equipo antes de aplicar cualquier corrección propuesta automáticamente.

---

## 🧪 Testing

El proyecto seguirá una estrategia basada parcialmente en **Test Driven Development (TDD)**.

### Requisitos

* Al menos el **50 % de las funcionalidades** deberán desarrollarse siguiendo TDD.
* Se utilizará **JUnit** para las pruebas del backend.
* Las pruebas unitarias deberán cubrir al menos el **60 % del código**.
* Se realizarán también pruebas dirigidas o asistidas mediante IA.
* Todo caso de prueba generado mediante IA deberá ser revisado y validado por un desarrollador.

El ciclo de desarrollo TDD utilizado será:

```text
RED → GREEN → REFACTOR
```

1. **RED:** escribir una prueba que inicialmente falla.
2. **GREEN:** implementar el código mínimo necesario para superarla.
3. **REFACTOR:** mejorar el código manteniendo todas las pruebas correctas.

---

## 📊 Calidad del software

La calidad del código será analizada de forma continua durante el desarrollo.

Entre los criterios establecidos se encuentran:

| Métrica                            | Objetivo |
| ---------------------------------- | -------: |
| Cobertura de pruebas               |   ≥ 60 % |
| Código duplicado                   |   < 10 % |
| Complejidad ciclomática por método |     ≤ 15 |
| Vulnerabilidades críticas          |        0 |
| Vulnerabilidades bloqueantes       |        0 |
| Código no utilizado                |        0 |

Se utilizarán herramientas como:

* **Sonar**
* **SonarLint**

El equipo definirá perfiles de calidad para:

* Java
* HTML
* CSS

Estos perfiles funcionarán como un contrato de calidad durante el desarrollo del proyecto.

Los resultados de calidad obtenidos durante el **Sprint 1** no deberán empeorar en los siguientes Sprints.

---

## 🤖 Uso de Inteligencia Artificial

El proyecto contempla el uso de herramientas de IA generativa como apoyo al desarrollo.

Se utilizará principalmente **GitHub Copilot** para tareas como:

* Generación de componentes de interfaz.
* Mejora de la usabilidad.
* Mejora del aspecto visual.
* Generación de pruebas unitarias.
* Generación de pruebas de integración.
* Apoyo al análisis y revisión del código.

Antes de utilizar IA para el desarrollo se definirán instrucciones, especificaciones, prompts o skills que determinen cómo debe utilizarse.

### Responsabilidad sobre el código generado

El uso de IA no sustituye la responsabilidad del equipo de desarrollo.

Todo código generado con ayuda de IA deberá ser:

1. Revisado.
2. Entendido.
3. Adaptado cuando sea necesario.
4. Probado.
5. Validado antes de integrarse en el proyecto.

El uso de IA realizado durante el proyecto será documentado.

---

## 🛡️ Análisis de vulnerabilidades

El proyecto integrará al menos una herramienta de análisis de seguridad del código fuente asistida por IA.

Entre las herramientas consideradas se encuentran:

* GitHub CodeQL + Copilot Autofix.
* Semgrep.
* Snyk Code.
* Herramientas equivalentes.

Para las vulnerabilidades relevantes se documentará:

* Fecha del análisis.
* Vulnerabilidad detectada.
* Severidad.
* Propuesta de corrección.
* Decisión adoptada por el equipo.

Las recomendaciones automáticas nunca serán aceptadas sin revisión por parte de los desarrolladores.

---

## 🧰 Tecnologías

### Backend

* Java
* Spring Framework

### Base de datos

* MongoDB

### Testing

* JUnit
* TDD

### Control de versiones

* Git
* GitHub

### Gestión del proyecto

* Scrum
* Azure DevOps

### Calidad

* Sonar
* SonarLint

### Inteligencia Artificial

* GitHub Copilot

### Frontend

La tecnología de frontend será seleccionada por el equipo de desarrollo dentro de las alternativas permitidas para el proyecto.

---

## 🏗️ Arquitectura

La arquitectura concreta del sistema será definida por el equipo durante las primeras fases del proyecto.

De forma general, ESIBuy separará las responsabilidades correspondientes a:

```text
┌──────────────────────────┐
│        Frontend          │
└────────────┬─────────────┘
             │
┌────────────▼─────────────┐
│      Aplicación Web      │
│      Java / Spring       │
└────────────┬─────────────┘
             │
┌────────────▼─────────────┐
│        MongoDB           │
└──────────────────────────┘
```

La arquitectura deberá facilitar:

* Mantenibilidad.
* Testabilidad.
* Escalabilidad.
* Seguridad.
* Separación de responsabilidades.
* Aplicación de patrones de ingeniería del software.

---

## 🔄 Metodología de desarrollo

El proyecto se gestionará siguiendo **Scrum**.

El trabajo se organizará mediante:

* Product Backlog.
* Historias de usuario.
* Sprints.
* Sprint Planning.
* Sprint Backlog.
* Incrementos de producto.
* Revisión y retrospectiva.

Las tareas y el progreso del proyecto se gestionarán mediante **Azure DevOps**.

---

## 🌿 Gestión de versiones

El código fuente será gestionado mediante **Git**.

El equipo establecerá una estrategia común para:

* Creación de ramas.
* Desarrollo de nuevas funcionalidades.
* Corrección de errores.
* Pull Requests.
* Revisiones de código.
* Integración de cambios.

---

## 📂 Estructura del repositorio

La estructura definitiva dependerá de la arquitectura y tecnologías seleccionadas.

Una organización aproximada podrá ser:

```text
ESIBuy/
├── backend/
│   ├── src/
│   │   ├── main/
│   │   └── test/
│   └── ...
│
├── frontend/
│   └── ...
│
├── docs/
│   ├── requirements/
│   ├── security/
│   ├── quality/
│   ├── ai/
│   └── risk-analysis/
│
├── README.md
└── ...
```

---

## 🚀 Instalación y ejecución

> Esta sección se completará cuando queden definidas definitivamente las tecnologías, versiones y herramientas necesarias para ejecutar ESIBuy.

### Requisitos previos

Como mínimo serán necesarios:

* Java
* MongoDB
* Git

Las versiones concretas se documentarán una vez estabilizado el entorno de desarrollo.

---

## 🔧 Configuración

Las variables de configuración, credenciales y secretos **no deberán almacenarse directamente en el repositorio**.

El backend necesita `ESIBUY_PASSWORD_PEPPER` para registrar contraseñas nuevas y restablecerlas. Configura fuera del repositorio un secreto aleatorio de al menos 32 bytes y mantenlo estable entre despliegues; no reutilices la clave de cifrado AES ni incluyas el valor real en `.env.example`.

Cuando sea necesario se proporcionará un archivo de ejemplo, por ejemplo:

```text
.env.example
```

sin incluir información sensible real.

---

## 📈 Evolución futura

El proyecto contempla como posibles tareas de mantenimiento y evolución:

### Sistema de recomendaciones

Recomendación de productos teniendo en cuenta:

* Preferencias del cliente.
* Historial de compras.
* Historial de búsquedas.

### Alertas

Notificaciones cuando:

* Baje el precio de un producto.
* Se reponga el stock de un producto.

### Dispositivos móviles

Adaptación de la aplicación para facilitar su utilización desde dispositivos móviles.

---

## 👨‍💻 Equipo

Proyecto desarrollado por el equipo de ESIBuy dentro de la Práctica Integrada ISO.

### Desarrolladores

* `@lugs72`
* `@monicarcs-uclm`
* `@Jose-Antonio-Estevez-Lopez`
* `@LozanoL9`
* `@CUSCUSLLUELA`
* `@ManuelGrilloNavas`

> Sustituir por los integrantes y usuarios de GitHub reales del equipo.

---

## 📚 Contexto académico

Proyecto correspondiente a la **Práctica Integrada ISO**, que integra contenidos relacionados con:

* Gestión de Proyectos Software.
* Seguridad de Sistemas Software.
* Procesos de Ingeniería del Software.
* Calidad de Sistemas Software.

---

## 📄 Licencia

Proyecto desarrollado con fines académicos.

La política de distribución y licencia del código se establecerá de acuerdo con las condiciones aplicables al proyecto.
