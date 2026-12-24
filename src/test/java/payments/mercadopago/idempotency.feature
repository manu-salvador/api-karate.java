@regression @mercadopago
Feature: Mercado Pago order idempotency

  Background:
    * def key = java.util.UUID.randomUUID() + ''
    * def reference = java.util.UUID.randomUUID() + ''
    * def first = call read('create-order.feature') { amount: '320.00', reference: '#(reference)', idempotencyKey: '#(key)' }
    * match first.responseStatus == 201

  Scenario: Repeating a request with the same key returns the same order
    * def repeated = call read('create-order.feature') { amount: '320.00', reference: '#(reference)', idempotencyKey: '#(key)' }
    * match repeated.responseStatus == 201
    * match repeated.response.id == first.response.id
    * match repeated.response.transactions.payments[0].id == first.response.transactions.payments[0].id

  Scenario: Reusing a key with a different amount is rejected
    * def reused = call read('create-order.feature') { amount: '999.00', reference: '#(reference)', idempotencyKey: '#(key)' }
    * match reused.responseStatus == 409
    * match reused.response.errors[0].code == 'idempotency_key_already_used'
