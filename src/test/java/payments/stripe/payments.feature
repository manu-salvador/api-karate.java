@regression @stripe
Feature: Stripe card payments

  @smoke
  Scenario: An approved payment is charged in full and can be retrieved
    * def payment = call read('create-payment.feature') { amount: 2500, paymentMethod: 'pm_card_visa' }
    * match payment.responseStatus == 200
    * match payment.response contains read('schemas/payment-intent.json')
    * match payment.response contains { status: 'succeeded', amount: 2500, amount_received: 2500 }

    Given url stripeUrl
    And path 'v1/payment_intents', payment.response.id
    And header Authorization = 'Bearer ' + settings.stripeSecretKey()
    When method get
    Then status 200
    And match response contains { id: '#(payment.response.id)', status: 'succeeded', amount_received: 2500 }

  Scenario Outline: A payment is declined because of <reason>
    * def payment = call read('create-payment.feature') { amount: 2500, paymentMethod: '<paymentMethod>' }
    * match payment.responseStatus == 402
    * match payment.response.error contains { type: 'card_error', code: '<code>', message: '#string' }
    * match payment.response.error.decline_code == '<declineCode>'
    # Nothing is charged, and the customer can try again with another card.
    * match payment.response.error.payment_intent contains { status: 'requires_payment_method', amount_received: 0 }

    Examples:
      | reason             | paymentMethod                       | code          | declineCode        |
      | a generic decline  | pm_card_visa_chargeDeclined         | card_declined | generic_decline    |
      | insufficient funds | pm_card_visa_chargeDeclinedInsufficientFunds | card_declined | insufficient_funds |
      | a stolen card      | pm_card_visa_chargeDeclinedStolenCard | card_declined | stolen_card      |
