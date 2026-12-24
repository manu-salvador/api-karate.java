@regression @mercadopago
Feature: Mercado Pago invalid orders

  Scenario Outline: An order is rejected when the amount is <reason>
    * def order = call read('create-order.feature') { amount: '<amount>', totalAmount: '<total>' }
    * match order.responseStatus == 400
    * match order.response.errors[0].code == 'property_value'
    * match order.response.errors[0].details contains '#regex .*total_amount.*'

    Examples:
      | reason                       | amount | total  |
      | zero                         | 0.00   | 0.00   |
      | negative                     | -10.00 | -10.00 |
      | not a number                 | abc    | abc    |
      | different from its payments  | 50.00  | 60.00  |

  Scenario: An order is rejected for an unknown point of sale
    * def order = call read('create-order.feature') { amount: '50.00', posId: 'UNKNOWNPOS999' }
    * match order.responseStatus == 404
    * match order.response.errors[0].code == 'pos_not_found'

  Scenario: An unknown order is not found
    * def found = call read('get-order.feature') { orderId: 'ORDTST00000000000000000000000000' }
    * match found.responseStatus == 404
    * match found.response.errors[0].code == 'order_not_found'

  Scenario: An invalid credential is rejected
    Given url mercadoPagoUrl
    And path 'v1/orders/ORDTST00000000000000000000000000'
    And header Authorization = 'Bearer APP_USR-invalid'
    When method get
    Then assert responseStatus == 401 || responseStatus == 403
