@regression @mercadopago
Feature: Mercado Pago order cancellation

  Background:
    * def order = call read('create-order.feature') { amount: '250.00' }
    * match order.responseStatus == 201
    * def orderId = order.response.id

  Scenario: An unpaid order can be canceled
    * def canceled = call read('change-order.feature') { orderId: '#(orderId)', action: 'cancel' }
    * match canceled.responseStatus == 200

    * def found = call read('get-order.feature') { orderId: '#(orderId)' }
    * match found.response.status == 'canceled'
    * match found.response.transactions.payments[0] contains { status: 'canceled', status_detail: 'canceled_by_api' }

  Scenario: An order cannot be canceled twice
    * call read('change-order.feature') { orderId: '#(orderId)', action: 'cancel' }
    * def repeated = call read('change-order.feature') { orderId: '#(orderId)', action: 'cancel' }
    * match repeated.responseStatus == 409
    * match repeated.response.errors[0].code == 'order_already_canceled'

  Scenario: An unpaid order cannot be refunded
    * def refund = call read('change-order.feature') { orderId: '#(orderId)', action: 'refund' }
    * match refund.responseStatus == 409
    * match refund.response.errors[0].code == 'cannot_refund_order'

    * def found = call read('get-order.feature') { orderId: '#(orderId)' }
    * match found.response.status == 'created'
