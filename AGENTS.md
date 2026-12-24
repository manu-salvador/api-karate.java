# Instrucciones para agentes

Suite de automatización de APIs de pago: Java 21, Karate 2, Kafka, Allure y GitHub Actions. Prueba órdenes QR de Mercado Pago, pagos y reembolsos de Stripe, y los eventos que un puente propio publica en Kafka.

## Dónde está cada cosa

| Ruta | Contenido |
|---|---|
| `src/main/java/payments/bridge/` | Puente: recibe webhooks, los verifica, los convierte y los publica en Kafka |
| `src/main/java/payments/config/EnvConfig.java` | Lee `.env.<ambiente>`; las variables del sistema tienen prioridad |
| `src/test/java/karate-config.js` | Variables comunes de los `.feature` |
| `src/test/java/payments/stripe/`, `mercadopago/` | Pruebas de API de cada proveedor y sus `schemas/` |
| `src/test/java/payments/events/` | Pruebas de punta a punta, hasta el evento en Kafka |
| `src/test/java/payments/support/` | Apoyo en Java. `EventPipeline` arranca el puente y la Stripe CLI |
| `src/test/java/payments/runners/` | Suites `SmokeTest`, `RegressionTest` y `ManualRun` |
| `.github/workflows/tests.yml` | CI y publicación del reporte |

Recorrido de un evento: Karate crea el pago → Stripe → Stripe CLI → `WebhookServer` → `WebhookProcessor` (verificador, conversor, repetidos) → `KafkaEventPublisher` → `KafkaEventReader` → Karate compara.

## Comandos

En Windows, `.\mvnw.cmd`; en Linux, macOS o Git Bash, `./mvnw`. Necesita `JAVA_HOME` con JDK 21.

| Objetivo | Comando |
|---|---|
| Smoke (sin Kafka ni Stripe CLI) | `./mvnw -B -ntp test` |
| Levantar Kafka | `docker compose up -d --wait kafka` |
| Regresión (con Kafka y Stripe CLI) | `./mvnw -B -ntp test -Pregression` |
| Ambiente INT (sin indicarlo, corre en UAT) | agregar `-Dkarate.env=int` |
| Una clase de JUnit | `./mvnw -B -ntp test -Dtest=WebhookServerTest` |

Dos ejecuciones a la vez en la misma carpeta se pisan, porque comparten `target/`.

## Reglas

**Seguridad**
- No leer, mostrar ni modificar `.env.int` y `.env.uat`: tienen credenciales. Las variables nuevas van en los `.example`, sin valor.
- Solo credenciales de prueba. Nunca escribir una clave en un `.feature`: el texto de los pasos aparece en el reporte, que es público.
- Las claves se leen con `settings.get(...)` o `settings.stripeSecretKey()`.

**Pruebas**
- Cada escenario crea sus datos y no depende de otro: corren en paralelo.
- Tags: `@smoke`, `@regression`, `@stripe`, `@mercadopago`, `@kafka`, `@manual`.
- Los features reutilizables llevan `@ignore` y documentan sus argumentos en un comentario.
- Nada de pausas fijas. Un evento se espera por ID con `read-events.feature`. Para probar que algo no se publicó, enviar después un aviso válido del mismo pago y comprobar el orden.
- Si una prueba falla, buscar la causa. No repetirla hasta que pase ni debilitar la comprobación.

**Trampas conocidas de Karate**
- `read` y `karate` son nombres reservados: no usarlos en `def`.
- Un feature llamado con `call` ve las variables de quien lo llama. No nombrar un resultado igual que un argumento opcional.
- Las cabeceras de respuesta distinguen mayúsculas: `Idempotent-Replayed`.

**Código**
- Verificar, convertir y publicar son clases separadas, detrás de interfaces de un método. Un proveedor nuevo agrega un `WebhookVerifier` y un `EventMapper`, y se conecta en `BridgeApplication.createServer`.
- Los montos son enteros en centavos.
- Mercado Pago no firma los avisos de QR: se verifican consultando la orden en su API.
- Código y comentarios en inglés; documentación en español.

**Git**
- Las ramas salen de `dev` y vuelven a `dev` por Pull Request, con merge commit. `dev` pasa a `main` al cerrar una entrega.
- Conventional Commits en inglés. Un commit por grupo de pruebas relacionadas.
- No commitear, subir ni mergear sin que la persona lo pida.

## Qué modelo usar

En Claude Code, los subagentes de `.claude/agents/` tienen un modelo asignado. Usar el más económico que resuelva bien la tarea:

| Tarea | Subagente | Modelo |
|---|---|---|
| Buscar algo en varios archivos | `code-finder` | Haiku |
| Ejecutar suites y resumir el resultado | `test-runner` | Haiku |
| Escribir o ajustar pruebas con un patrón que ya existe | `test-writer` | Sonnet |
| Seguridad, concurrencia, diseño del puente o fallas sin causa clara | `bridge-expert` | Opus |

- **No delegar** una pregunta, una lectura corta o un cambio de pocas líneas. Cada subagente arranca sin contexto, y eso cuesta más que hacerlo directamente.
- **Delegar** lo que genera mucho texto, como la salida de Maven, o una tarea completa que se puede explicar en pocas líneas.
- Pasar en el pedido los archivos y el resultado esperado, para que no tenga que buscarlos.
- Subir de modelo solo si el anterior no pudo resolverlo, y contarle qué se intentó.
- No lanzar dos subagentes que editen los mismos archivos o ejecuten Maven a la vez.
