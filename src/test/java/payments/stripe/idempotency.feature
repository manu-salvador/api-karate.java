@regression @stripe
Feature: Stripe payment idempotency

  Background:
    * def key = java.util.UUID.randomUUID() + ''
    * def first = call read('create-payment.feature') { amount: 1800, paymentMethod: 'pm_card_visa', idempotencyKey: '#(key)' }
    * match first.responseStatus == 200

  Scenario: Repeating a request with the same key does not charge twice
    * def repeated = call read('create-payment.feature') { amount: 1800, paymentMethod: 'pm_card_visa', idempotencyKey: '#(key)' }
    * match repeated.responseStatus == 200
    * match repeated.responseHeaders['Idempotent-Replayed'][0] == 'true'
    * match repeated.response.id == first.response.id
    * match repeated.response.latest_charge == first.response.latest_charge

  Scenario: Reusing a key with a different amount is rejected
    * def reused = call read('create-payment.feature') { amount: 9900, paymentMethod: 'pm_card_visa', idempotencyKey: '#(key)' }
    * match reused.responseStatus == 400
    * match reused.response.error.type == 'idempotency_error'

  Scenario: The same payment with a new key is a different charge
    * def other = call read('create-payment.feature') { amount: 1800, paymentMethod: 'pm_card_visa' }
    * match other.responseStatus == 200
    * match other.response.id != first.response.id
