@ignore
Feature: Retrieve a charge (reusable)

  # Arguments: chargeId
  Scenario:
    Given url stripeUrl
    And path 'v1/charges', chargeId
    And header Authorization = 'Bearer ' + settings.stripeSecretKey()
    When method get
    Then status 200
