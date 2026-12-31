Feature: Payment microservice intents and admin transaction analytics RBAC

  Background:
    * url baseUrl

  Scenario: Unauthenticated payment calls fail and admin transaction/analytics endpoints guard residents
    * configure headers = null
    Given path '/api/payments/admin/transactions'
    When method GET
    Then match [401, 403] contains responseStatus

    Given path '/api/payments/admin/transactions'
    And header Authorization = 'Bearer ' + residentToken
    When method GET
    Then status 403

    Given path '/api/payments/admin/transactions'
    And header Authorization = 'Bearer ' + adminToken
    When method GET
    Then status 200

    Given path '/api/payments/admin/analytics'
    And header Authorization = 'Bearer ' + adminToken
    When method GET
    Then status 200
