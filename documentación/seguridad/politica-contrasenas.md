# Política de contraseñas — ESIBuy

**Área:** Seguridad y autenticación  
**Estado:** Implementada en el registro de usuarios  
**Versión:** 1.0

## 1. Objetivo

Establecer las reglas de seguridad que deben cumplir las contraseñas de los usuarios de ESIBuy, reduciendo el riesgo de utilización de credenciales débiles, predecibles o relacionadas con los datos personales del usuario.

La política se aplica tanto al registro de clientes como al de vendedores.

## 2. Requisitos de la contraseña

Toda contraseña debe cumplir las siguientes condiciones:

| Requisito | Descripción |
|---|---|
| Longitud mínima | Al menos 8 caracteres Unicode |
| Mayúsculas | Al menos una letra mayúscula |
| Minúsculas | Al menos una letra minúscula |
| Números | Al menos un dígito |
| Caracteres especiales | Al menos un símbolo o carácter especial reconocido |
| Datos personales | No puede contener el correo electrónico completo ni el nombre del usuario, conforme a las reglas de comparación |
| Identificador del correo | No puede contener la parte anterior a `@` si su versión normalizada tiene al menos 4 caracteres |

La validación no se limita al alfabeto ASCII, sino que incorpora compatibilidad con caracteres Unicode, incluyendo letras acentuadas y símbolos de distintos alfabetos.

## 3. Detección de contraseñas predecibles

Para evitar el uso de contraseñas relacionadas directamente con los datos personales, se incorpora un mecanismo de normalización que permite detectar variantes sencillas.

La normalización consiste en:

- Convertir el texto a minúsculas.
- Eliminar marcas diacríticas, como las tildes.
- Ignorar puntos, guiones y guiones bajos durante la comparación.

**Ejemplo:**

Para el correo `juan.garcia@gmail.com`, se rechazan contraseñas como:

- `JuanGarcia123!`
- `JUAN_GARCIA123!`
- `Juán-García123!`

La normalización se utiliza exclusivamente para efectuar las comprobaciones de seguridad. **La contraseña original no se modifica mediante este proceso.**

No se incluyen actualmente técnicas avanzadas de detección de sustituciones de letras por números, ni comprobaciones contra bases de datos de contraseñas comprometidas.

## 4. Arquitectura y validación

La política se implementa en dos niveles complementarios.

**Backend — Spring Boot**

La clase `PoliticaContrasena`, ubicada en `esibuy.security`, centraliza la validación. La lógica de registro debe invocarla antes de persistir las credenciales.

El incumplimiento de los requisitos provoca el rechazo de la solicitud con un código HTTP `400 Bad Request`.

**Frontend — Angular**

La validación se integra en los formularios de registro de clientes y vendedores mediante Reactive Forms y validadores reutilizables.

El frontend permite:

- Visualizar los requisitos de contraseña.
- Actualizar su cumplimiento durante la escritura.
- Detectar coincidencias con los datos personales introducidos.
- Impedir el envío de formularios que incumplan las validaciones locales.
- Mostrar los errores de validación comunicados por el backend.

La validación del backend es la autoridad definitiva, de manera que las restricciones no pueden eludirse simplemente omitiendo las comprobaciones del navegador.

## 5. Consideraciones y mejoras futuras

La presente política constituye una mejora respecto a la implementación inicial, que únicamente reconocía un conjunto limitado de caracteres especiales y letras ASCII.

Como posibles evoluciones se identifican:

- Incorporar comprobaciones frente a contraseñas conocidas o comprometidas.
- Revisar la longitud mínima y las reglas de composición siguiendo recomendaciones actuales de NIST.
- Reutilizar la política en los procesos de cambio y restablecimiento de contraseña.
- Mantener pruebas automatizadas para verificar la coherencia entre frontend y backend.

## 6. Mantenimiento

Cualquier modificación de los requisitos deberá reflejarse tanto en los validadores de Angular como en la política de Spring Boot.

Los cambios de seguridad deberán revisarse por el equipo de desarrollo y comunicarse a los stakeholders de seguridad cuando afecten a las condiciones de autenticación.

---

**Proyecto:** ESIBuy  
**Componente:** Autenticación y registro de usuarios
