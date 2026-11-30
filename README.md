# 🔄 esiBuy · Mantenimiento de Software Heredado y Auditoría de Seguridad

[![Java](https://img.shields.io/badge/Java-17%2B-orange.svg)](https://www.oracle.com/java/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.x-brightgreen.svg)](https://spring.io/projects/spring-boot)
[![Angular](https://img.shields.io/badge/Angular-18%2B-DD0031.svg)](https://angular.dev/)
[![Security](https://img.shields.io/badge/Security-OWASP%20%7C%202FA%20%7C%20AES--256-red.svg)](https://owasp.org/)
[![Quality](https://img.shields.io/badge/Quality-SonarQube-4E9BCD.svg)](https://www.sonarqube.org/)
[![Mobile](https://img.shields.io/badge/Mobile-Capacitor%20%7C%20Ionic-3880FF.svg)](https://capacitorjs.com/)

Repositorio monorepo que recoge el **caso de estudio de mantenimiento de software legado, refactorización y auditoría de ciberseguridad** de la plataforma **esiBuy**, desarrollado en la **Escuela Superior de Informática (UCLM)**.

> [!IMPORTANT]
> ### ⚠️ Estado del Proyecto: Sprint 3 en Curso (Fase Activa de Mantenimiento)
> Este proyecto se encuentra actualmente en **fase activa de mantenimiento**. Por criterio metodológico estricto de **GitFlow**:
> * La rama **`main`** se mantiene intencionadamente en su estado base a la espera del **cierre oficial del Sprint 3**, pruebas de aceptación finales y release definitiva.
> * **Todo el trabajo activo de desarrollo y mantenimiento** (resolución de vulnerabilidades OWASP, 2FA/3FA, cifrado AES-256, corrección de SonarQube, integración móvil con Capacitor y resolución de HDUs) se encuentra integrado en la rama 👉 **[`develop`](https://github.com/dpm124/esibuy-legacy-maintenance/tree/develop)** y en las más de 35 ramas de funcionalidad asociadas.

---

## 🏛️ Contexto Académico y Metodología (Scrum · Sprint 3)

Este proyecto representa la fase culminante de integración entre 4 asignaturas oficiales del Grado en Ingeniería Informática (UCLM - ESI):

* 🛡️ **Seguridad del Software**
* 📊 **Calidad de Sistemas**
* 🎯 **Gestión de Proyectos**
* ⚙️ **Procesos Software**

### Dinámica de Traspaso de Código (Simulación Corporativa)

* **Sprints 1 y 2 (Desarrollo inicial):**
  Desarrollamos nuestra propia plataforma de comercio electrónico desde cero:
  * ⚙️ **Backend inicial propio:** [dpm124/esibuy-backend](https://github.com/dpm124/esibuy-backend)
  * 🖥️ **Frontend inicial propio:** [dpm124/esibuy-frontend](https://github.com/dpm124/esibuy-frontend)

* **Sprint 3 (Mantenimiento de Software Heredado - Este Repositorio):**
  Para reproducir la dinámica real de la industria del software —donde los ingenieros asumen bases de código preexistentes (*Legacy Code*)—, se realizó una permuta de proyectos entre equipos de desarrollo.

---

## 👥 Autoría y Reconocimiento de Equipos

### 🔹 Equipo Desarrollador Original (Sprints 1 y 2 · Base de Código Inicial)
Base de código creada y desarrollada originalmente por:
* `@lugs72`
* `@monicarcs-uclm`
* `@Jose-Antonio-Estevez-Lopez`
* `@LozanoL9`
* `@CUSCUSLLUELA`
* `@ManuelGrilloNavas`

### 🔹 Equipo de Mantenimiento, Ciberseguridad y Calidad (Sprint 3 · Auditoría y Evolución)
Equipo receptor encargado de la auditoría de seguridad, refactorización, resolución de SonarQube, mitigación de vulnerabilidades y extensión móvil:
* Diego Palomino Moreno ([@dpm124](https://github.com/dpm124))
* Alberto Rosa Ramírez ([@Berto845](https://github.com/Berto845))
* Vanesa García López ([@vanesaagl04](https://github.com/vanesaagl04))
* Inés de la Granja ([@iinees8](https://github.com/iinees8))
* Jorge Rodríguez Turrillo ([@jorgeRT00](https://github.com/jorgeRT00))
* Gonzalo López ([@ByGurixD095](https://github.com/ByGurixD095))

---

## 🛡️ Intervenciones Técnicas Principales (Sprint 3)

Durante esta fase de mantenimiento, nos focalizamos en elevar los estándares de seguridad, calidad y versatilidad de la plataforma:

### 1. Seguridad del Software y Ciberseguridad Aplicada
* **Autenticación Multifactor Avanzada (2FA / 3FA):** Activación/desactivación de segundo y tercer factor de autenticación para vendedores, incluyendo generación y validación de códigos de respaldo seguros.
* **Cifrado Criptográfico de Datos Sensibles (AES-256):** Cifrado transparente a nivel de persistencia de datos bancarios confidenciales (IBAN y titular de cuenta) en MongoDB mediante algoritmo simétrico AES-256.
* **Mitigación de Ataques de Fuerza Bruta:** Sistema de **bloqueo progresivo temporal** de cuentas ante intentos fallidos reiterados de inicio de sesión.
* **Seguridad en la Subida de Archivos:** Verificación profunda de cabeceras binarias (*Magic Bytes*) para garantizar que las imágenes subidas sean archivos de imagen legítimos y no scripts maliciosos camuflados.
* **Comunicaciones Seguras:** Aplicación de cabeceras **HSTS** (*Strict-Transport-Security*) forzando navegación HTTPS íntegra en la aplicación.

### 2. Calidad de Sistemas y Control de Deuda Técnica
* **Auditoría Continua con SonarQube:** Resolución sistemática de incidencias críticas, fallos de seguridad (*Vulnerabilities*) y *Code Smells* identificados en el código heredado.
* **Aumento de Cobertura de Pruebas:** Ampliación y estabilización de la batería de tests unitarios y de integración para asegurar que las refactorizaciones no introdujeran regresiones.

### 3. Procesos Software y Evolución Móvil
* **Extensión Móvil Híbrida:** Adaptación del frontend Angular a plataforma móvil mediante **Capacitor e Ionic** (`fix/hdu49-app-movil`).
* **Automatización CI/CD:** Mantenimiento y ejecución de pipelines de integración continua en **Azure DevOps** (`azure-pipelines-backend.yml`, `azure-pipelines-frontend.yml`).

---

## 📦 Estructura del Monorepo

```bash
├── backend/                  # API REST en Spring Boot y persistencia MongoDB
├── frontend/                 # Aplicación SPA en Angular + Capacitor
├── database/                 # Scripts de inicialización y esquemas de base de datos
├── documentación/            # Informes de análisis, métricas y especificaciones de HDUs
├── azure-pipelines-backend.yml   # Pipeline CI para el backend
└── azure-pipelines-frontend.yml  # Pipeline CI para el frontend
```

---

## 🛠️ Puesta en Marcha

Para instrucciones detalladas de ejecución de cada componente, consultar los manuales específicos dentro de las carpetas `/backend` y `/frontend`.
