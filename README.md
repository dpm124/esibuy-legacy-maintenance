# 🔄 esiBuy · Mantenimiento de Software Heredado y Auditoría de Seguridad

[![Java](https://img.shields.io/badge/Java-17%2B-orange.svg)](https://www.oracle.com/java/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.x-brightgreen.svg)](https://spring.io/projects/spring-boot)
[![Angular](https://img.shields.io/badge/Angular-18%2B-DD0031.svg)](https://angular.dev/)
[![Security](https://img.shields.io/badge/Security-OWASP%20%7C%202FA%20%7C%20AES--256-red.svg)](https://owasp.org/)
[![Quality](https://img.shields.io/badge/Quality-SonarQube-4E9BCD.svg)](https://www.sonarqube.org/)
[![Mobile](https://img.shields.io/badge/Mobile-Capacitor%20%7C%20Ionic-3880FF.svg)](https://capacitorjs.com/)

Repositorio monorepo que recoge el **caso de estudio de mantenimiento de software legado, refactorización y auditoría de ciberseguridad** de la plataforma **esiBuy**, desarrollado en la **Escuela Superior de Informática (UCLM)**.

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
  
  **Reconocimiento de autoría:** La base de código inicial de este repositorio fue desarrollada por los compañeros del equipo original. Nuestro equipo asumió la custodia del proyecto durante el Sprint 3 con la misión de ejecutar **mantenimiento correctivo, preventivo, evolutivo y mitigación exhaustiva de vulnerabilidades y deuda técnica**.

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
