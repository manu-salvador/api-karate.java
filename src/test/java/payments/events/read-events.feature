@ignore
Feature: Read the events of a payment from Kafka (reusable)

  # Arguments: paymentId, expected (how many events to wait for)
  Scenario:
    * def KafkaEventReader = Java.type('payments.support.KafkaEventReader')
    * def reader = new KafkaEventReader(kafkaServers, kafkaTopic)
    * def messages = reader.waitForEvents(paymentId, expected)
    * def events = karate.map(messages, function(message){ return JSON.parse(message) })
    * print events
