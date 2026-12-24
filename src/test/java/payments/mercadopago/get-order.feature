@ignore
Feature: Retrieve an order (reusable)

  # Arguments: orderId
  Scenario:
    Given url mercadoPagoUrl
    And path 'v1/orders', orderId
    And header Authorization = 'Bearer ' + settings.get('MERCADOPAGO_ACCESS_TOKEN')
    When method get
