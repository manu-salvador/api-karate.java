@manual @mercadopago
Feature: Pay and refund a QR order with the Mercado Pago app

  # Needs a person: Mercado Pago only completes QR payments from its mobile app.
  # Sign in there with the test buyer and scan the QR printed below. It waits 5 minutes.

  Scenario: A paid order can be refunded
    Given url mercadoPagoUrl
    And path 'pos'
    And param external_id = settings.get('MERCADOPAGO_EXTERNAL_POS_ID')
    And header Authorization = 'Bearer ' + settings.get('MERCADOPAGO_ACCESS_TOKEN')
    When method get
    Then status 200
    * def qrImage = response.results[0].qr.image

    * def order = call read('create-order.feature') { amount: '150.00', mode: 'static' }
    * match order.responseStatus == 201
    * def orderId = order.response.id
    * java.lang.System.out.println('SCAN AND PAY $150.00: ' + qrImage)

    * configure retry = { count: 100, interval: 3000 }
    Given url mercadoPagoUrl
    And path 'v1/orders', orderId
    And header Authorization = 'Bearer ' + settings.get('MERCADOPAGO_ACCESS_TOKEN')
    And retry until response.status == 'processed'
    When method get
    Then match response.transactions.payments[0].status_detail == 'accredited'

    * def refund = call read('change-order.feature') { orderId: '#(orderId)', action: 'refund' }
    * assert refund.responseStatus == 200 || refund.responseStatus == 201

    Given url mercadoPagoUrl
    And path 'v1/orders', orderId
    And header Authorization = 'Bearer ' + settings.get('MERCADOPAGO_ACCESS_TOKEN')
    And retry until response.status == 'refunded'
    When method get
    Then match response.total_amount == '150.00'
