@regression @stripe @kafka
Feature: Repeated and forged notifications

  Background:
    * def uuid = function(){ return java.util.UUID.randomUUID() + '' }
    * def paymentId = 'pi_sample_' + uuid()
    * def eventId = 'evt_sample_' + uuid()
    * def lastEventId = 'evt_sample_' + uuid()

  # Messages of one payment keep their order. If the unwanted event had been published,
  # it would appear before the last one, so there is no need to wait to prove it is missing.

  Scenario: A repeated notification is published only once
    * def first = call read('send-stripe-webhook.feature') { eventId: '#(eventId)', paymentId: '#(paymentId)' }
    * match first.responseStatus == 200
    * match first.response.result == 'published'
    * def repeated = call read('send-stripe-webhook.feature') { eventId: '#(eventId)', paymentId: '#(paymentId)' }
    * match repeated.responseStatus == 200
    * match repeated.response.result == 'duplicate'

    * def last = call read('send-stripe-webhook.feature') { eventId: '#(lastEventId)', paymentId: '#(paymentId)' }
    * match last.response.result == 'published'
    * def published = call read('read-events.feature') { paymentId: '#(paymentId)', expected: 2 }
    * match published.events[*].eventId == ['#(eventId)', '#(lastEventId)']

  Scenario: A notification with an invalid signature is never published
    * def rejected = call read('send-stripe-webhook.feature') { eventId: '#(eventId)', paymentId: '#(paymentId)', forged: true }
    * match rejected.responseStatus == 401
    * match rejected.response.result == 'rejected'

    * def last = call read('send-stripe-webhook.feature') { eventId: '#(lastEventId)', paymentId: '#(paymentId)' }
    * match last.response.result == 'published'
    * def published = call read('read-events.feature') { paymentId: '#(paymentId)', expected: 1 }
    * match published.events[*].eventId == ['#(lastEventId)']
