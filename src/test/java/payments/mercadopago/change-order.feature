@ignore
Feature: Cancel or refund an order (reusable)

  # Arguments: orderId, action ('cancel' or 'refund')
  Scenario:
    Given url mercadoPagoUrl
    And path 'v1/orders', orderId, action
    And header Authorization = 'Bearer ' + settings.get('MERCADOPAGO_ACCESS_TOKEN')
    And header X-Idempotency-Key = java.util.UUID.randomUUID() + ''
    And request ''
    When method post
