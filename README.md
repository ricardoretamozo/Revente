# Revente Backend API 🎟️

[![CI](https://github.com/ricardoretamozo/Revente/actions/workflows/ci.yml/badge.svg)](https://github.com/ricardoretamozo/Revente/actions/workflows/ci.yml)
![Java 17](https://img.shields.io/badge/Java-17-orange) ![Spring Boot 3.2](https://img.shields.io/badge/Spring%20Boot-3.2-brightgreen) ![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-blue)

Bienvenido al backend de **Revente**, el marketplace secundario de entradas seguro y confiable. Este proyecto está construido con **Java 17 (Spring Boot)** y **PostgreSQL**, utilizando **Docker** para un despliegue sencillo.

## ⚡ Probar en 1 minuto (modo demo, sin Firebase)

```bash
DB_PASSWORD=demo JWT_SECRET=$(openssl rand -base64 48) \
  docker compose -f docker-compose.demo.yml up --build
```

**Demo en vivo:** https://revente.richidev.cloud (redirige a Swagger UI).

En local, abre **Swagger UI** en `http://localhost:8080/swagger-ui.html` (si expones el puerto) y sigue el flujo:

1. `POST /api/v1/auth/send-otp` con `{"phone": "+51999888777"}`.
2. `POST /api/v1/auth/login-with-phone` con el código **`123456`** (OTP simulado).
3. Copia el `token`, pulsa **Authorize** y prueba `GET /api/v1/events`, `PATCH /api/v1/users/profile` o `POST /api/v1/tickets`.

El perfil `demo` no necesita credenciales de Firebase: Firebase solo se inicializa si existe `firebase-adminsdk.json`.

## 🧪 Tests y CI

```bash
./mvnw verify
```

* **Unitarios** (JUnit 5 + Mockito): `AuthService`, `TicketService`, `UserService`, `EventService`, `JwtService` y el OTP simulado.
* **Integración** (Testcontainers + PostgreSQL 16): levanta la app completa, aplica las migraciones Flyway y recorre el flujo OTP → JWT → eventos → perfil. Se omite si no hay Docker.
* **GitHub Actions** ejecuta todo en cada push y PR, y construye la imagen Docker.

## 📋 Requisitos Previos

*   **Docker Desktop** (asegúrate de que esté corriendo).
*   **Git**.

## ⚙️ Archivos Necesarios (Configuración Secreta)

Por seguridad, hay archivos con credenciales que **NO** están en el repositorio y debes crearlos manualmente antes de iniciar:

### 1. Variables de Entorno (`.env`)
Crea un archivo llamado `.env` en la raíz del proyecto (al lado de `docker-compose.yml`). Copia el contenido de `.env.example` y rellena tus claves:

```ini
JWT_SECRET=tu_secreto_super_seguro_para_tokens
FIREBASE_API_KEY=tu_api_key_de_google_cloud
```

### 2. Firebase Admin SDK (`firebase-adminsdk.json`)
Necesitas el archivo de credenciales de servicio de Google.
1.  Ve a la Consola de Firebase -> Project Settings -> Service Accounts.
2.  Genera una nueva Private Key (descarga el JSON).
3.  Renombra el archivo a `firebase-adminsdk.json`.
4.  Colócalo en la carpeta: `src/main/resources/`.

> **Nota:** Si este archivo no existe, el backend fallará al iniciar porque no podrá conectarse a Firebase Auth/Storage.

## 🚀 Cómo Levantar el Proyecto

Simplemente ejecuta:

```bash
docker-compose up --build -d
```

Esto levantará:
1.  **Base de Datos (PostgreSQL)** en el puerto `5432`.
2.  **Backend (Spring Boot)** en el puerto `8080`.

La primera vez, se ejecutarán automáticamente las migraciones (`Flyway`) para crear las tablas y se insertarán datos de prueba (**Usuarios, Eventos y Tickets**). No necesitas ejecutar ningún script SQL manualmente.

Si deseas reiniciar la base de datos desde cero (borrar todo y volver a insertar datos de prueba), ejecuta:
```bash
docker-compose down -v
docker-compose up -d --build
```

## 📚 Documentación de la API

La documentación interactiva (OpenAPI 3) está en `/swagger-ui.html` y el JSON en `/v3/api-docs`.

### Autenticación
*   `POST /api/v1/auth/check-status`: Verifica si un teléfono ya está registrado.
*   `POST /api/v1/auth/login-with-phone`: Login/Registro con OTP.

*   `POST /api/v1/auth/refresh`: Renueva un token todavía válido (requiere `Authorization: Bearer`).

### Usuario
*   `GET /api/v1/users/me`: Perfil del usuario autenticado.
*   `PATCH /api/v1/users/profile`: Actualiza username, bio e imagen.

### Eventos
*   `GET /api/v1/events`: Lista eventos activos (conciertos, deportes, etc.).

### Tickets
*   `POST /api/v1/tickets`: Publicar una entrada para venta.
    *   Requiere `Multipart` (JSON `data` + Archivo `file`).

### Ofertas (Próximamente)
*   `POST /api/v1/offers`: Ofertar por una entrada.

## 🛠️ Pruebas con Postman
En la carpeta `artifacts/` de este repositorio (o proporcionado por el desarrollador) encontrarás:
*   `revente_postman_collection.json`: Colección completa lista para importar.

## 🌐 Integración con el frontend

*   **CORS:** define `CORS_ALLOWED_ORIGINS` con los dominios del front separados por comas (por defecto se permiten `localhost:5173`, `3000` y `4200`).
*   **Errores:** sin token o con token vencido la API responde `401` con `{"codigo":"UNAUTHORIZED", ...}`.
*   **OTP:** el código vence a los 5 minutos y se invalida tras 5 intentos fallidos.
*   **Respuestas:** los endpoints devuelven DTOs; nunca se exponen datos privados del vendedor (DNI, teléfono, hash).

## 🐛 Solución de Problemas Comunes

*   **Error "Could not resolve placeholder JWT_SECRET"**: Te falta el archivo `.env`.
*   **Error "firebase-adminsdk.json not found"**: Te falta el archivo JSON en `src/main/resources`.
*   **Error Docker en Mac M1/M2/M3/M4**: Asegúrate de tener "Use Rosetta" activado en Docker Desktop o usa las imágenes proporcionadas en el Dockerfile (ya optimizadas).
