@regression @stripe
Feature: Stripe refunds

  Background:
    * def payment = call read('create-payment.feature') { amount: 3000, paymentMethod: 'pm_card_visa' }
    * match payment.responseStatus == 200
    * def paymentId = payment.response.id
    * def chargeId = payment.response.latest_charge

  Scenario: A full refund returns the whole payment
    * def refund = call read('create-refund.feature') { paymentIntent: '#(paymentId)' }
    * match refund.responseStatus == 200
    * match refund.response contains read('schemas/refund.json')
    * match refund.response contains { amount: 3000, payment_intent: '#(paymentId)', charge: '#(chargeId)' }

    * def charge = call read('get-charge.feature') { chargeId: '#(chargeId)' }
    * match charge.response contains { amount: 3000, amount_refunded: 3000, refunded: true }

  Scenario: A partial refund leaves the rest of the payment charged
    * def refund = call read('create-refund.feature') { paymentIntent: '#(paymentId)', refundAmount: 1000 }
    * match refund.responseStatus == 200
    * match refund.response contains read('schemas/refund.json')
    * match refund.response.amount == 1000

    * def charge = call read('get-charge.feature') { chargeId: '#(chargeId)' }
    * match charge.response contains { amount: 3000, amount_refunded: 1000, refunded: false }

  Scenario: Several partial refunds add up to the whole payment
    * def first = call read('create-refund.feature') { paymentIntent: '#(paymentId)', refundAmount: 1000 }
    * match first.responseStatus == 200
    # Without an amount, Stripe refunds what is left.
    * def second = call read('create-refund.feature') { paymentIntent: '#(paymentId)' }
    * match second.responseStatus == 200
    * match second.response.amount == 2000

    * def charge = call read('get-charge.feature') { chargeId: '#(chargeId)' }
    * match charge.response contains { amount_refunded: 3000, refunded: true }
