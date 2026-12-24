@regression @stripe @kafka
Feature: Events of real Stripe payments

  # Stripe sends each notification to the bridge through the Stripe CLI.

  Scenario: An approved payment and its refund are published with their amounts
    * def payment = call read('../stripe/create-payment.feature') { amount: 2500, paymentMethod: 'pm_card_visa' }
    * match payment.responseStatus == 200
    * def paymentId = payment.response.id

    * def approved = call read('read-events.feature') { paymentId: '#(paymentId)', expected: 1 }
    * match approved.events ==
      """
      [{
        eventId: '#regex evt_.+',
        provider: 'stripe',
        type: 'APPROVED',
        paymentId: '#(paymentId)',
        amountMinor: 2500,
        currency: 'USD'
      }]
      """

    # Stripe does not guarantee the order of its notifications: refund once the payment has arrived.
    * def refund = call read('../stripe/create-refund.feature') { paymentIntent: '#(paymentId)', refundAmount: 1000 }
    * match refund.responseStatus == 200
    * def all = call read('read-events.feature') { paymentId: '#(paymentId)', expected: 2 }
    * match all.events[*].type == ['APPROVED', 'REFUNDED']
    * match all.events[1] contains { paymentId: '#(paymentId)', amountMinor: 1000, currency: 'USD' }
    * match all.events[1].eventId != all.events[0].eventId

  Scenario: A declined payment is published as failed
    * def payment = call read('../stripe/create-payment.feature') { amount: 2500, paymentMethod: 'pm_card_visa_chargeDeclined' }
    * match payment.responseStatus == 402
    * def paymentId = payment.response.error.payment_intent.id

    * def failed = call read('read-events.feature') { paymentId: '#(paymentId)', expected: 1 }
    * match failed.events[0] contains { type: 'FAILED', paymentId: '#(paymentId)', amountMinor: 2500 }
