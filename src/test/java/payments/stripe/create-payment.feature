@ignore
Feature: Create and confirm a card payment (reusable)

  # Arguments: amount, paymentMethod, idempotencyKey (optional)
  Scenario:
    * def key = karate.get('idempotencyKey', java.util.UUID.randomUUID() + '')
    Given url stripeUrl
    And path 'v1/payment_intents'
    And header Authorization = 'Bearer ' + settings.stripeSecretKey()
    And header Idempotency-Key = key
    And form field amount = amount
    And form field currency = 'usd'
    And form field payment_method = paymentMethod
    # Without redirects the payment is confirmed in this same request.
    And form field automatic_payment_methods[enabled] = true
    And form field automatic_payment_methods[allow_redirects] = 'never'
    And form field confirm = true
    When method post
