@ignore
Feature: Refund a payment (reusable)

  # Arguments: paymentIntent, refundAmount (optional, the whole remainder when omitted)
  Scenario:
    * def refundAmount = karate.get('refundAmount', null)
    * def fields = { payment_intent: '#(paymentIntent)', amount: '##(refundAmount)' }
    Given url stripeUrl
    And path 'v1/refunds'
    And header Authorization = 'Bearer ' + settings.stripeSecretKey()
    And header Idempotency-Key = java.util.UUID.randomUUID() + ''
    And form fields fields
    When method post
