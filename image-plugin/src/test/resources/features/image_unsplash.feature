@image @bank @unsplash
Feature: Sourcing images from Unsplash with the official API guidelines

  Scenario: Unsplash search maps purpose orientation and filters
    Given an unsplash search response for "forest"
    When I search unsplash for "forest" as "OG_CARD"
    Then the unsplash search request contains "orientation=landscape"
    And the unsplash search request contains "content_filter=high"
    And the unsplash search request contains "lang=en"

  Scenario: Unsplash tracks the download before fetching the imgix image
    Given an unsplash search response for "forest"
    And an unsplash download tracking response
    And an unsplash image response
    When I source from unsplash for "forest"
    Then the second unsplash request is the download tracking endpoint
    And the third unsplash request uses the imgix url with "w=1200" and "h=630"
    And the unsplash attribution author is "Carol"
    And the unsplash attribution source page contains "utm_source=cccp-education"
