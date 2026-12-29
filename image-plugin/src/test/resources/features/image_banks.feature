@image @bank
Feature: Sourcing existing images from free image banks

  Scenario: Non commercial licenses are rejected by default
    Given an image bank candidate with license "cc-by-nc" and another with "cc0"
    When I search the bank for "forest"
    Then the sourced candidate license is "CC0"

  Scenario: Openverse results are mapped and downloaded
    Given an openverse result for "forest" with license "by"
    When I source from openverse for "forest"
    Then the sourced image comes from bank "openverse"
    And the attribution author is "Alice"
