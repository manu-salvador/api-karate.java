@ignore
Feature: Create a QR order (reusable)

  # Arguments: amount, and optionally totalAmount, mode, posId, reference and idempotencyKey
  Scenario:
    * def uuid = function(){ return java.util.UUID.randomUUID() + '' }
    * def order =
      """
      {
        type: 'qr',
        total_amount: '#(karate.get("totalAmount", amount))',
        external_reference: '#(karate.get("reference", uuid()))',
        config: {
          qr: {
            external_pos_id: '#(karate.get("posId", settings.get("MERCADOPAGO_EXTERNAL_POS_ID")))',
            mode: '#(karate.get("mode", "dynamic"))'
          }
        },
        transactions: { payments: [{ amount: '#(amount)' }] }
      }
      """
    Given url mercadoPagoUrl
    And path 'v1/orders'
    And header Authorization = 'Bearer ' + settings.get('MERCADOPAGO_ACCESS_TOKEN')
    And header X-Idempotency-Key = karate.get('idempotencyKey', uuid())
    And request order
    When method post
