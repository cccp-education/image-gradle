@image
Feature: Image generation behind a provider pool

  Scenario: fal generation downloads the generated image
    Given a fal provider with the key from the environment
    And a generation response at "https://cdn.fal.ai/out.png"
    And the download returns a PNG image
    When I generate an image for "a red fox"
    Then the asset provider is "fal"
    And the asset bytes are the downloaded image

  Scenario: fal generation is not retried when the POST times out
    Given a fal provider with the key from the environment
    And the generation call fails with "an I/O timeout"
    When I generate an image for "a red fox"
    Then the generation fails with "fal generation failed"
    And exactly 1 HTTP request was made

  Scenario: fal downloads retry transient failures then succeed
    Given a fal provider with the key from the environment
    And a generation response at "https://cdn.fal.ai/out.png"
    And the download returns HTTP 429
    And the download returns HTTP 503
    And the download returns a PNG image
    When I generate an image for "a red fox"
    Then the asset provider is "fal"
    And exactly 4 HTTP requests were made

  Scenario: the provider resolver is free-first with fal last
    Given all provider credentials are available
    When the providers are resolved
    Then the provider order is "pollinations,huggingface,qwen-image,cloudflare-flux,gemini,fal"

  Scenario: the daily budget stops further provider attempts
    Given a daily budget of 1 and two failing providers
    When I generate an image for "a red fox"
    Then the generation fails with "budget exhausted"
    And exactly 1 provider attempt was made

  Scenario: deriving an OG card center-crops the source to 1200x630
    Given a source PNG image of 300x200
    When I derive an OG card
    Then the derived image is 1200x630
