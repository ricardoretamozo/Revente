# Revente Backend API 🎟️

[![CI](https://github.com/ricardoretamozo/Revente/actions/workflows/ci.yml/badge.svg)](https://github.com/ricardoretamozo/Revente/actions/workflows/ci.yml)
![Java 17](https://img.shields.io/badge/Java-17-orange) ![Spring Boot 3.2](https://img.shields.io/badge/Spring%20Boot-3.2-brightgreen) ![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-blue)

Backend de **Revente**, un marketplace secundario de entradas. Hecho con **Java 17 (Spring Boot)**, **PostgreSQL** y **Docker**.

**Demo en vivo:** https://revente.richidev.cloud (redirige a Swagger UI).

## ⚡ Probar en 1 minuto (modo demo)

```bash
DB_PASSWORD=demo JWT_SECRET=$(openssl rand -base64 48) \
  docker compose -f docker-compose.demo.yml up --build
```

En Swagger UI (`/swagger-ui.html`):

1. `POST /api/v1/auth/email/send-code` con `{"email": "tu@correo.com"}`.
2. `POST /api/v1/auth/email/login` con el código **`123456`** (en la demo no se envían correos).
3. Copia el `token`, pulsa **Authorize** y prueba el resto. Entra con `admin@revente.com` para probar como administrador.

## 🔐 Autenticación

Sin SMS ni contraseñas:

*   **Código por correo:** 6 dígitos, vence a los 5 minutos y se anula tras 5 intentos fallidos. Se envía con [Resend](https://resend.com) (plan gratuito) si hay `RESEND_API_KEY`; sin ella, la demo usa siempre `123456`.
*   **Login con Google:** el front obtiene el ID token con "Sign in with Google" y lo envía a `POST /api/v1/auth/google`. Requiere `GOOGLE_CLIENT_ID`.
*   **Verificación en dos pasos (opcional):** con una app autenticadora (Google Authenticator, Authy). Si está activa, el login responde `twoFactorRequired: true` y un `challengeId`, y se completa en `POST /api/v1/auth/2fa/verify`. Incluye 8 códigos de respaldo de un solo uso.
*   **Roles:** `USER` y `ADMIN`. Los correos de `ADMIN_EMAILS` reciben el rol de administrador al entrar.

## 🛒 Compra y custodia

Funciona como una bolsa de entradas: el vendedor pone su precio y el comprador puede comprar ya u ofertar. Si una oferta llega al precio (o el vendedor baja el precio hasta la mejor oferta), la venta se cierra sola.

1. La entrada queda **reservada 15 minutos** para el comprador.
2. Al pagar, el dinero queda **en custodia** del proveedor de pagos y el comprador descarga su entrada.
3. El dinero pasa al vendedor **48 horas después del evento**, o antes si el comprador confirma que funcionó. Si reclama, queda congelado hasta que un admin decida.
4. Revente se queda con una comisión del 10% (`app.marketplace.fee-percent`).

Los pagos están **simulados** (`FakePaymentGateway`, siempre aprobados). Para cobrar de verdad se implementa la interfaz `PaymentGateway` con Mercado Pago.

## 📚 Endpoints

Documentación interactiva en `/swagger-ui.html` y contrato OpenAPI en `/v3/api-docs`.

| Método | Ruta | Acceso | Para qué |
| --- | --- | --- | --- |
| POST | `/api/v1/auth/email/send-code` | Público | Envía el código de acceso |
| POST | `/api/v1/auth/email/login` | Público | Entra o se registra con el código |
| POST | `/api/v1/auth/google` | Público | Entra o se registra con Google |
| POST | `/api/v1/auth/2fa/verify` | Público | Segundo paso cuando hay 2FA |
| POST | `/api/v1/auth/refresh` | Usuario | Renueva un token vigente |
| GET | `/api/v1/users/me` | Usuario | Perfil actual |
| PATCH | `/api/v1/users/profile` | Usuario | Edita username, bio e imagen |
| POST | `/api/v1/users/me/2fa/setup` · `enable` · `disable` | Usuario | Activa o desactiva 2FA con QR |
| GET | `/api/v1/events?category=&q=&page=&size=` | Público | Eventos activos, paginados |
| GET | `/api/v1/events/{id}` | Público | Detalle de evento |
| GET | `/api/v1/events/{id}/tickets` | Público | Entradas disponibles, de menor a mayor precio |
| POST · PATCH | `/api/v1/events` · `/api/v1/events/{id}` | Admin | Crea, edita o cancela eventos |
| POST | `/api/v1/tickets` | Usuario | Publica una entrada (JSON, o multipart con archivo) |
| GET | `/api/v1/tickets/mine` | Usuario | Mis publicaciones |
| GET · PATCH · DELETE | `/api/v1/tickets/{id}` | Usuario | Ver, editar precio, pausar o retirar (solo el vendedor) |

| POST | `/api/v1/tickets/{id}/offers` | Usuario | Ofertar; si llega al precio, la venta se cierra sola |
| GET | `/api/v1/tickets/{id}/offers` · `/api/v1/offers/mine` | Usuario | Ofertas recibidas (vendedor) y mis ofertas |
| POST | `/api/v1/offers/{id}/accept` · `reject` · `cancel` | Usuario | Responder o retirar una oferta |
| GET | `/api/v1/events/{id}/market` | Público | Precio más bajo, mejor oferta y última venta |
| POST | `/api/v1/orders/buy/{ticketId}` | Usuario | Comprar ya: reserva la entrada 15 minutos |
| POST | `/api/v1/orders/{id}/pay` | Usuario | Pagar (simulado); el dinero queda en custodia |
| GET | `/api/v1/orders/{id}/ticket-file` | Usuario | Descargar la entrada, solo después de pagar |
| POST | `/api/v1/orders/{id}/confirm` · `dispute` | Usuario | Liberar el pago al vendedor o reclamar |
| GET | `/api/v1/orders/purchases` · `/api/v1/orders/sales` | Usuario | Historial de compras y ventas |
| POST | `/api/v1/orders/{id}/release` · `refund` | Admin | Resolver un reclamo |

Respuestas: `{ "success", "message", "data" }`. Errores: `{ "codigo", "mensaje", "detalles" }` con `401` sin token, `403` sin permiso y `400` en datos inválidos. Las listas paginadas devuelven `{ content, page, size, totalElements, totalPages }`.

## 🧰 Probar con Bruno

La carpeta `bruno/` es una colección de [Bruno](https://www.usebruno.com) con todos los endpoints. En Bruno: **Open Collection** → elige `bruno/`, selecciona el entorno **Local** o **Demo**, y ejecuta *Auth / Enviar código* y *Auth / Login con código*. El login guarda el token y el resto de peticiones lo usan solas.

## ⚙️ Variables de entorno

Copia `.env.example` a `.env`:

| Variable | Obligatoria | Uso |
| --- | --- | --- |
| `JWT_SECRET` | Sí | Base64 de 32 bytes o más (`openssl rand -base64 48`) |
| `RESEND_API_KEY` | No | Envío real de códigos por correo |
| `EMAIL_FROM` | No | Remitente de los correos (dominio verificado en Resend) |
| `GOOGLE_CLIENT_ID` | No | Habilita el login con Google |
| `ADMIN_EMAILS` | No | Correos con rol ADMIN (por defecto `admin@revente.com`) |
| `CORS_ALLOWED_ORIGINS` | No | Dominios del front, separados por comas |

## 🚀 Levantar en local

```bash
echo "JWT_SECRET=$(openssl rand -base64 48)" > .env   # solo la primera vez
docker compose up --build -d
```

Abre `http://localhost:8080/swagger-ui.html` y entra con cualquier correo y el código `123456` (perfil `demo`). Para apagarlo: `docker compose down`.

Levanta PostgreSQL (puerto `5432`) y el backend (puerto `8080`). Flyway crea las tablas e inserta datos de prueba. Para empezar de cero: `docker compose down -v`.

## 🧪 Tests y CI

```bash
./mvnw verify
```

*   **Unitarios** (JUnit 5 + Mockito): autenticación y 2FA, tickets, eventos, usuarios, JWT, sesiones de código y almacenamiento.
*   **Integración** (Testcontainers + PostgreSQL 16): levanta la app completa y recorre login, 2FA, catálogo, administración y publicaciones. Se omite si no hay Docker.
*   **GitHub Actions** ejecuta todo en cada push y PR, y construye la imagen Docker.
