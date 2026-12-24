@ignore
Feature: Send a sample Stripe notification to the bridge (reusable)

  # Arguments: eventId, paymentId, forged (optional, true to use an invalid signature)
  Scenario:
    * def StripeSigner = Java.type('payments.support.StripeSigner')
    * def payment = { id: '#(paymentId)', amount: 2500, amount_received: 2500, currency: 'usd' }
    * def notification = { id: '#(eventId)', type: 'payment_intent.succeeded', data: { object: '#(payment)' } }
    # The signature covers the exact text, so the same text must be sent.
    * def body = karate.toString(notification)
    Given url bridgeUrl
    And path 'stripe'
    And header Content-Type = 'application/json'
    And header Stripe-Signature = karate.get('forged', false) ? StripeSigner.forge(body) : StripeSigner.sign(body)
    And request body
    When method post
