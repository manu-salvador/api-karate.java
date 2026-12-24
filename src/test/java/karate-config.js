function fn() {
  var EnvConfig = Java.type('payments.config.EnvConfig');
  var env = karate.env || EnvConfig.DEFAULT_ENVIRONMENT;
  var settings = EnvConfig.load(env);

  karate.configure('connectTimeout', 10000);
  karate.configure('readTimeout', 30000);
  // Keep credentials out of the logs and the reports.
  karate.configure('logging', {
    mask: {
      headers: ['Authorization'],
      jsonPaths: ['$.client_secret', '$.error.payment_intent.client_secret'],
      replacement: '***'
    }
  });

  // Credentials are read by the features that need them, not here.
  return {
    environment: env,
    settings: settings,
    stripeUrl: settings.get('STRIPE_BASE_URL'),
    mercadoPagoUrl: settings.get('MERCADOPAGO_BASE_URL'),
    kafkaServers: settings.get('KAFKA_BOOTSTRAP_SERVERS'),
    kafkaTopic: settings.get('KAFKA_TOPIC'),
    bridgeUrl: karate.properties['bridge.url'] // only set while the bridge is running
  };
}
