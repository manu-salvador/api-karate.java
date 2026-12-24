# Estrategia de pruebas

## Objetivo

Comprobar que un pago se crea, se rechaza, se cancela o se reembolsa correctamente, y que cada cambio llega **una sola vez, completo y desde un origen verificado** a los sistemas que lo consumen por Kafka.

## Riesgos y cobertura

| Riesgo | Cómo se cubre | Dónde |
|---|---|---|
| Cobrar dos veces por un reintento | Repetir el pedido con la misma clave de idempotencia y comparar el cargo | `stripe/idempotency`, `mercadopago/idempotency` |
| Dar por cobrado un pago rechazado | Tres motivos de rechazo; se comprueba que no se cobró nada | `stripe/payments` |
| Reembolsar de más | Exceder el total, exceder el saldo y reembolsar dos veces | `stripe/refund-limits` |
| Aceptar una orden inválida | Montos en cero, negativos, no numéricos o que no suman; caja inexistente | `mercadopago/invalid-orders` |
| Mostrar un QR que no se puede leer | Validar el código de control (CRC) del QR | `mercadopago/orders` |
| Procesar un aviso falso | Firma inválida, u orden que no coincide con la API | `events/webhook-security`, `events/mercadopago-events` |
| Publicar dos veces el mismo aviso | Reenviar el aviso y contar los eventos | `events/webhook-security` |
| Perder un aviso si Kafka no responde | El puente contesta `503` y acepta el reintento | `WebhookServerTest` |
| Informar un monto equivocado | Comparar el evento completo contra el pago real | `events/stripe-events` |

## Niveles

| Nivel | Qué comprueba | Herramienta | Servicios externos |
|---|---|---|---|
| Unitario | Firmas, conversión de avisos, respuestas del puente, configuración | JUnit | Ninguno |
| Integración | Publicación y lectura en Kafka | JUnit | Kafka |
| API | Contrato y reglas de negocio de cada proveedor | Karate | Stripe y Mercado Pago, en modo de prueba |
| Punta a punta | Del pago en Stripe al evento en Kafka | Karate | Stripe, Stripe CLI y Kafka |
| Manual | Pago con QR y su reembolso | Karate y una persona con la app | Mercado Pago |

## Suites

- **Smoke:** pocos casos y sin Kafka. Corre en cada Pull Request para dar una respuesta rápida.
- **Regresión:** todo menos lo manual. Corre en cada push a `dev` y `main`, y todos los lunes, para detectar cambios de los proveedores aunque no haya cambios en el código.

## Decisiones

- **Cada escenario crea sus propios datos.** Así pueden correr en paralelo y en cualquier orden.
- **Se usan las APIs de prueba reales, no simulaciones.** Una simulación solo repite lo que uno supone de la API. El costo es depender de la red y de los proveedores.
- **No se comprueba una ausencia esperando.** Para demostrar que un aviso falso no se publicó, se envía después uno válido del mismo pago. Como Kafka conserva el orden de los mensajes con la misma clave, el falso aparecería antes.
- **Cada prueba lee el tópico desde el principio y filtra por pago.** No comparten grupo de consumidores, así que no se quitan mensajes entre sí.
- **Los montos viajan en centavos, como enteros.** Se evitan errores de redondeo.
- **Los avisos de QR de Mercado Pago se verifican contra su API,** porque no llegan firmados.

## Fuera de alcance y limitaciones

- **Pago con QR en CI.** Mercado Pago solo lo completa desde su app. Los avisos de pago aprobado y de reembolso de Mercado Pago se prueban a nivel unitario, con datos de ejemplo.
- **Avisos reales de Mercado Pago.** Necesitan una dirección HTTPS pública. Se envían avisos de ejemplo sobre órdenes reales.
- **Reembolsos que Stripe deja pendientes.** El puente publica los que se crean ya aprobados.
- **Avisos repetidos después de un reinicio.** El puente los recuerda en memoria. En producción haría falta un almacenamiento compartido.
- **INT y UAT usan los mismos endpoints de prueba.** Se muestra cómo separar la configuración, no dos despliegues distintos.
- **Rendimiento y carga.** Los entornos de prueba de los proveedores no son para eso.

## Seguridad

- Solo credenciales de prueba, en archivos sin versionar o en los *environments* de GitHub. La suite rechaza una clave de Stripe que no sea de prueba.
- Los reportes son públicos: se ocultan la cabecera `Authorization` y los `client_secret`, y ninguna clave se escribe en los `.feature`.

## Ante una falla

1. En el reporte Allure, abrir el escenario y ver el paso, el pedido y la respuesta.
2. Si es de eventos, revisar `target/stripe-cli.log`: indica si Stripe mandó el aviso y qué respondió el puente.
3. Distinguir la causa: un defecto, un cambio del proveedor, un problema del ambiente o un error de la prueba.
4. No repetir la ejecución hasta que pase: una falla intermitente también se investiga.
