@regression @stripe
Feature: Stripe refund limits

  Background:
    * def payment = call read('create-payment.feature') { amount: 3000, paymentMethod: 'pm_card_visa' }
    * match payment.responseStatus == 200
    * def paymentId = payment.response.id
    * def chargeId = payment.response.latest_charge

  Scenario: A refund above the paid amount is rejected
    * def refund = call read('create-refund.feature') { paymentIntent: '#(paymentId)', refundAmount: 3001 }
    * match refund.responseStatus == 400
    * match refund.response.error contains { type: 'invalid_request_error', param: 'amount' }

    * def charge = call read('get-charge.feature') { chargeId: '#(chargeId)' }
    * match charge.response contains { amount_refunded: 0, refunded: false }

  Scenario: A refund above the remaining amount is rejected
    * def partial = call read('create-refund.feature') { paymentIntent: '#(paymentId)', refundAmount: 2000 }
    * match partial.responseStatus == 200
    * def excessive = call read('create-refund.feature') { paymentIntent: '#(paymentId)', refundAmount: 1001 }
    * match excessive.responseStatus == 400
    * match excessive.response.error contains { type: 'invalid_request_error', param: 'amount' }

    * def charge = call read('get-charge.feature') { chargeId: '#(chargeId)' }
    * match charge.response contains { amount_refunded: 2000, refunded: false }

  Scenario: A payment cannot be refunded in full twice
    * def refund = call read('create-refund.feature') { paymentIntent: '#(paymentId)' }
    * match refund.responseStatus == 200
    * def repeated = call read('create-refund.feature') { paymentIntent: '#(paymentId)' }
    * match repeated.responseStatus == 400
    * match repeated.response.error.code == 'charge_already_refunded'
