@smoke
Feature: Environment configuration

  Scenario: The selected environment provides its own settings
    * match environment == '#regex int|uat'
    * match stripeUrl == '#regex https://.+'
    * match mercadoPagoUrl == '#regex https://.+'
    * match kafkaServers == '#regex .+:[0-9]+'
    * match kafkaTopic == 'payments.' + environment
