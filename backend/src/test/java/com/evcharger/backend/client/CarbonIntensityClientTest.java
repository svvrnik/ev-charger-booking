package com.evcharger.backend.client;

import com.evcharger.backend.dto.EnergyDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class CarbonIntensityClientTest {

    private MockRestServiceServer server;
    private CarbonIntensityClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new CarbonIntensityClient(builder);
    }

    @Test
    void getCarbonIntensity_formatsUrlAndParsesTimestampsWithoutSeconds() {
        String body = """
                {
                  "data": [
                    {
                      "from": "2026-12-18T23:30Z",
                      "to": "2026-12-19T00:00Z",
                      "generationmix": [
                        { "fuel": "wind", "perc": 55.5 },
                        { "fuel": "gas", "perc": 44.5 }
                      ]
                    }
                  ]
                }
                """;

        server.expect(requestTo("https://api.carbonintensity.org.uk/generation/2026-12-18T00:00Z/2026-12-19T00:00Z"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

        List<EnergyDTO> result = client.getCarbonIntensity(
                Instant.parse("2026-12-18T00:00:00Z"),
                Instant.parse("2026-12-19T00:00:00Z")
        );

        server.verify();
        assertEquals(1, result.size());
        assertEquals(Instant.parse("2026-12-18T23:30:00Z"), result.get(0).getFrom());
        assertEquals(Instant.parse("2026-12-19T00:00:00Z"), result.get(0).getTo());
        assertEquals(2, result.get(0).getGenerationmix().size());
    }

    @Test
    void getCarbonIntensity_whenApiReturns500_throwsServiceUnavailable() {
        server.expect(requestTo("https://api.carbonintensity.org.uk/generation/2026-12-18T00:00Z/2026-12-19T00:00Z"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> client.getCarbonIntensity(
                        Instant.parse("2026-12-18T00:00:00Z"),
                        Instant.parse("2026-12-19T00:00:00Z")
                )
        );

        server.verify();
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatusCode());
    }

    @Test
    void getCarbonIntensity_whenApiReturns400_throwsServiceUnavailable() {
        server.expect(requestTo("https://api.carbonintensity.org.uk/generation/2026-12-18T00:00Z/2026-12-19T00:00Z"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST));

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> client.getCarbonIntensity(
                        Instant.parse("2026-12-18T00:00:00Z"),
                        Instant.parse("2026-12-19T00:00:00Z")
                )
        );

        server.verify();
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatusCode());
    }

    @Test
    void getCarbonIntensity_splitsRangeOver24HoursMergesAndDeduplicatesByFrom() {
        String chunk1 = """
                {
                  "data": [
                    { "from": "2026-12-18T23:30Z", "to": "2026-12-19T00:00Z", "generationmix": [] },
                    { "from": "2026-12-19T00:00Z", "to": "2026-12-19T00:30Z", "generationmix": [] }
                  ]
                }
                """;
        String chunk2 = """
                {
                  "data": [
                    { "from": "2026-12-19T00:00Z", "to": "2026-12-19T00:30Z", "generationmix": [] },
                    { "from": "2026-12-19T00:30Z", "to": "2026-12-19T01:00Z", "generationmix": [] }
                  ]
                }
                """;

        server.expect(requestTo("https://api.carbonintensity.org.uk/generation/2026-12-18T00:00Z/2026-12-19T00:00Z"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(chunk1, MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://api.carbonintensity.org.uk/generation/2026-12-19T00:00Z/2026-12-20T00:00Z"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(chunk2, MediaType.APPLICATION_JSON));

        List<EnergyDTO> result = client.getCarbonIntensity(
                Instant.parse("2026-12-18T00:00:00Z"),
                Instant.parse("2026-12-20T00:00:00Z")
        );

        server.verify();
        assertEquals(3, result.size());
        Set<Instant> timestamps = result.stream().map(EnergyDTO::getFrom).collect(Collectors.toSet());
        assertEquals(Set.of(
                Instant.parse("2026-12-18T23:30:00Z"),
                Instant.parse("2026-12-19T00:00:00Z"),
                Instant.parse("2026-12-19T00:30:00Z")
        ), timestamps);
    }
}