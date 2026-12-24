@regression @mercadopago @kafka
Feature: Events of Mercado Pago orders

  # Mercado Pago needs a public address to send notifications, so these are samples.
  # The orders are real: the bridge checks every notification against the API.

  Background:
    * def order = call read('../mercadopago/create-order.feature') { amount: '250.50' }
    * match order.responseStatus == 201
    * def orderId = order.response.id
    * def notification = { type: 'order', data: { id: '#(orderId)', total_amount: '250.50' } }

  Scenario: Only the notification that matches the order is published
    # Nobody has paid this order.
    * set notification.action = 'order.processed'
    * set notification.data.status = 'processed'
    Given url bridgeUrl
    And path 'mercadopago'
    And request notification
    When method post
    Then status 401
    And match response.result == 'rejected'

    * def canceled = call read('../mercadopago/change-order.feature') { orderId: '#(orderId)', action: 'cancel' }
    * match canceled.responseStatus == 200
    * set notification.action = 'order.canceled'
    * set notification.data.status = 'canceled'
    Given url bridgeUrl
    And path 'mercadopago'
    And request notification
    When method post
    Then status 200
    And match response.result == 'published'

    * def published = call read('read-events.feature') { paymentId: '#(orderId)', expected: 1 }
    * match published.events ==
      """
      [{
        eventId: '#(orderId + ":order.canceled")',
        provider: 'mercadopago',
        type: 'CANCELED',
        paymentId: '#(orderId)',
        amountMinor: 25050,
        currency: 'ARS'
      }]
      """
