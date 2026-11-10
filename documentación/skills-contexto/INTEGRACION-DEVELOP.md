# Integración de `develop` — cómo arrancar y probar ESIBuy completo

Este documento recoge cómo quedó `develop` al juntar todas las historias (menos el **alta de usuarios /
administradores**, que la termina otro compañero y no se ha tocado) y cómo probarlo de principio a fin.

> Nota: este documento conserva el contexto histórico de aquella integración. Para la configuración y
> los datos de prueba actuales, consulta [run.md](../run.md) y [database/README.md](../../database/README.md).

## Recorrido de la aplicación

```
Home (HU-00) ──► Iniciar sesión (HU-02) ──► según el rol:
   │                                         ADMIN    → Panel de control (/panel-admin)
   └──► Registrarse (HU-01)                             pestañas: Usuarios · Categorías (HU-26) · Productos (catálogo)
          (queda INACTIVO hasta que                VENDEDOR → Mis productos (/vendedor/productos)
           un administrador lo active)             CLIENTE  → Catálogo (/catalogo)
                                                   INACTIVO / BLOQUEADO → pantalla informativa (/cuenta-inactiva)
Cabecera (en todas las páginas con sesión): nombre, rol, enlace a su página y "Cerrar sesión" (HU-07) → vuelta a la Home
```

## Qué se ha cambiado para que todo funcione junto

**Base de datos**
- Se usa la estructura nueva del equipo (`database/README.md`). Se han quitado los scripts antiguos (`001` viejos,
  `002`, `normalizar-estados-usuarios.js` y los seeds), que eran del esquema anterior y lo rompían.
- Datos de prueba nuevos con contraseñas cifradas con BCrypt (contraseña de todos: `Esibuy2026`).

**Backend**
- Una sola configuración de Spring Security (había dos `SecurityFilterChain` y la aplicación no arrancaba).
  Reglas por rol: `/api/usuarios/**`, `/api/categorias/**`, `/api/admin/**` → ADMIN; `/api/productos/**` → VENDEDOR.
- Login y sesiones conectados: el login guarda la sesión en `sesiones` (hash del token) y el filtro
  `FiltroAutenticacionSesion` identifica al usuario en cada petición. Cerrar sesión invalida el token de verdad.
- El login acepta el correo en mayúsculas o con espacios, distingue cuenta inactiva / bloqueada (403) y devuelve
  rol, email y nombre para la cabecera.
- Registro: funciona con MongoDB local (las transacciones exigían un *replica set*), devuelve 409 si el email o el
  nombre comercial ya existen y guarda nombre y fecha de registro en el usuario. Ruta movida a `/api/registro/...`.
- Recuperados `UsuarioResumenDto` y `UsuarioMapper`, que se perdieron en el merge (sin ellos no compilaba).
- `rol` y `estado` como enum en todo el código (`UsuarioService`, `ProductoAdminService`, pruebas).
- Categorías: `GET /api/categorias/publicas` para el desplegable del registro de vendedores; el borrado comprueba
  `vendedores.categoria` (campo del esquema nuevo).
- Un único formato de error para los datos no válidos (`{ estado, mensaje }`).
- Pruebas: las de controlador desactivan los filtros de seguridad; nuevas pruebas de seguridad (`ConfiguracionSeguridadTest`)
  y de login (`LoginServiceTest`).

**Frontend**
- Una sola cabecera (la de HU-07 dentro del `AppShell`); antes salían dos.
- Login → guarda la sesión y lleva a cada rol a su página. Enlace "Regístrate" en el login.
- El administrador entra al **Panel de control** del compañero; Categorías (HU-26) es una de sus pestañas.
  La ventana suelta `/admin/categorias` se ha quitado (la dirección antigua redirige a la pestaña).
- El interceptor `services/identidad/autenticacion.interceptor.ts` envía el token en cada petición y, si la sesión ha caducado,
  vuelve al login.
- La Home no se muestra con la sesión iniciada (lleva a la página del rol).
- Registro: carga las categorías reales y usa los colores del proyecto.
- "Mis productos" del vendedor llama al backend correcto (`http://localhost:8081/api/...`).

## 1. Crear la base de datos

Los scripts y su orden están descritos en [database/README.md](../../database/README.md). Son destructivos:
revisa sus advertencias antes de ejecutarlos y utilízalos solo con datos de prueba.

## 2. Arrancar

Dos ventanas de `cmd` en la carpeta del proyecto:

```bat
cd backend
mvnw.cmd spring-boot:run
```

```bat
cd frontend
npm install
npm start
```

Abrir http://localhost:4200

## 3. Probar

**Home y registro**
- [ ] http://localhost:4200 → Home con "Iniciar sesión" y "Registrarse".
- [ ] Registrarse → Vendedor → el desplegable "Categoría" muestra las categorías de la BBDD → crear cuenta →
      "Cuenta creada correctamente…". En Compass aparece en `usuarios` (INACTIVO) y en `vendedores`.
- [ ] Iniciar sesión con esa cuenta → pantalla "Cuenta pendiente de verificación".

**Login**
- [ ] Contraseña incorrecta → "El correo electrónico o la contraseña no son correctos."
- [ ] `hector.vendedor@esibuy.com` → "Cuenta bloqueada".

**Administrador** (`ana.admin@esibuy.com` / `Esibuy2026`)
- [ ] Entra al **Panel de control**; la cabecera muestra "Ana · Administrador" y "Cerrar sesión".
- [ ] Pestaña **Usuarios**: lista, filtros, bloquear / desbloquear.
- [ ] Pestaña **Categorías**: añadir, buscar, ordenar, 👁️ ver, ✏️ editar, 🗑️ borrar
      (borrar "Informática" → avisa de que está en uso; borrar "Papelería" → se borra).
- [ ] Pestaña **Productos**: catálogo de los vendedores en solo lectura.

**Vendedor** (`carlos.vendedor@esibuy.com`) → "Mis productos" con sus 5 productos.
**Cliente** (`laura.cliente@esibuy.com`) → página "Catálogo".

**Cierre de sesión (HU-07)**
- [ ] "Cerrar sesión" → "¿Estás seguro…?" → Cancelar no hace nada; "Sí, cerrar sesión" → Home + "Has cerrado sesión correctamente".
- [ ] En Compass, `sesiones`: la sesión pasa a `activa: false`.
- [ ] Con la sesión cerrada, http://localhost:4200/panel-admin ya no deja entrar.

## 4. Pruebas automáticas

```bat
cd backend
mvnw.cmd test
```

```bat
cd frontend
npm test
```
