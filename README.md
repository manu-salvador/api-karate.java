# api-karate

[![API tests](https://github.com/manu-salvador/api-karate.java/actions/workflows/tests.yml/badge.svg?branch=dev)](https://github.com/manu-salvador/api-karate.java/actions/workflows/tests.yml)

Suite de automatización de APIs de pago con **Java 21**, **Karate 2**, **Kafka** y reportes **Allure**.

- **Mercado Pago:** órdenes QR, cancelación, idempotencia y errores.
- **Stripe:** pagos aprobados y rechazados, reembolsos totales y parciales, e idempotencia.
- **Kafka:** cada cambio de un pago se publica una sola vez y desde un origen verificado.

[Último reporte](https://manu-salvador.github.io/api-karate.java/) · [Estrategia de pruebas](docs/test-strategy.md)

## Requisitos

- JDK 21, con `JAVA_HOME` apuntando a esa instalación
- Docker, para levantar Kafka
- [Stripe CLI](https://docs.stripe.com/stripe-cli), para recibir los avisos de Stripe en la regresión

Maven no hace falta: el proyecto usa Maven Wrapper.

## Configuración

Hay dos ambientes, `int` y `uat`. Copiar el ejemplo de cada uno y completar **solo credenciales de prueba**:

```powershell
Copy-Item .env.int.example .env.int
Copy-Item .env.uat.example .env.uat
```

Los `.env.int` y `.env.uat` no se versionan. Las variables de entorno del sistema tienen prioridad sobre el archivo.

Ambos ambientes apuntan a los mismos endpoints de prueba de los proveedores. Cambian las credenciales y el tópico de Kafka.

## Ejecución

En Linux o macOS, usar `./mvnw`.

| Objetivo | Comando |
|---|---|
| Smoke en UAT (por defecto) | `.\mvnw.cmd test` |
| Smoke en INT | `.\mvnw.cmd test "-Dkarate.env=int"` |
| Levantar Kafka | `docker compose up -d --wait kafka` |
| Regresión (necesita Kafka y Stripe CLI) | `.\mvnw.cmd test -Pregression` |
| Pago QR manual | `.\mvnw.cmd test "-Dtest=ManualRun"` |
| Generar y abrir Allure | `.\mvnw.cmd allure:serve` |

Mercado Pago solo completa los pagos con QR desde su app, por eso esa prueba no corre en CI. El comando muestra el link de un QR: hay que escanearlo y pagarlo con la app, usando la cuenta **compradora de prueba**. Después, la prueba verifica el pago y lo reembolsa.

Karate también genera su propio reporte en `target/karate-reports/karate-summary.html`.

## Puente de webhooks

Los proveedores avisan los cambios de un pago por HTTP. El puente recibe esos avisos, comprueba que sean auténticos, descarta los repetidos y publica en Kafka un evento con el mismo formato para todos:

```
Stripe / Mercado Pago -> POST /webhooks/{proveedor} -> puente -> Kafka (payments.<ambiente>)
```

- **Stripe** firma sus avisos: se valida la firma con `STRIPE_WEBHOOK_SECRET`.
- **Mercado Pago** no firma los avisos de QR: se consulta la orden en su API y se comparan estado y monto.

La regresión arranca sola el puente y la Stripe CLI, y comprueba en Kafka los eventos de pagos reales de prueba. No usa `STRIPE_WEBHOOK_SECRET`: se lo pide a la Stripe CLI.

Para correr el puente por separado, con Kafka levantado y las variables `BRIDGE_PORT` y `STRIPE_WEBHOOK_SECRET` completas:

```powershell
.\mvnw.cmd compile exec:java
```

Si Kafka no confirma un evento, el puente responde `503` para que el proveedor reintente.

## Integración continua

El workflow [`tests.yml`](.github/workflows/tests.yml) corre en GitHub Actions:

| Evento | Suite | Ambiente |
|---|---|---|
| Pull Request a `dev` o `main` | Smoke | UAT |
| Push a `dev` o `main`, y todos los lunes | Regresión | UAT |
| Ejecución manual | A elección | A elección |

Los reportes de Allure y Karate se guardan como artifact aunque fallen los tests. Salvo en los Pull Requests, el de Allure se publica con su historial en [GitHub Pages](https://manu-salvador.github.io/api-karate.java/).

## Estructura

```
src/main/java/payments/
  bridge/               puente de webhooks a Kafka
  config/               lectura de la configuración de cada ambiente
src/test/java/
  karate-config.js      configuración común de Karate
  payments/common/      features compartidos
  payments/stripe/      pagos, reembolsos e idempotencia
  payments/mercadopago/ órdenes QR
  payments/events/      eventos en Kafka, avisos repetidos y falsificados
  payments/runners/     suites smoke y regresión
  payments/support/     código Java de apoyo
```
