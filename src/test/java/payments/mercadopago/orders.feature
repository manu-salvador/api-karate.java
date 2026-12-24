@regression @mercadopago
Feature: Mercado Pago QR orders

  # The ORDTST prefix in the schema proves that orders are created in the test environment.

  @smoke
  Scenario: A dynamic order returns a payable QR and can be retrieved
    * def reference = java.util.UUID.randomUUID() + ''
    * def order = call read('create-order.feature') { amount: '1500.50', reference: '#(reference)' }
    * match order.responseStatus == 201
    * match order.response contains deep read('schemas/order.json')
    * match order.response contains { status: 'created', total_amount: '1500.50', external_reference: '#(reference)' }

    * def QrCode = Java.type('payments.support.QrCode')
    * def qr = order.response.type_response.qr_data
    * assert QrCode.hasValidChecksum(qr)

    * def found = call read('get-order.feature') { orderId: '#(order.response.id)' }
    * match found.responseStatus == 200
    * match found.response contains { id: '#(order.response.id)', status: 'created', total_amount: '1500.50' }

  Scenario: A static order is assigned to the QR of the point of sale
    * def order = call read('create-order.feature') { amount: '100.00', mode: 'static' }
    * match order.responseStatus == 201
    * match order.response contains deep read('schemas/order.json')
    * match order.response.config.qr.mode == 'static'
    # The customer scans the QR printed at the point of sale, so there is no new one.
    * match order.response.type_response == '#notpresent'
