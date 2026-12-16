package com.evcharger.backend.client;

import com.evcharger.backend.dto.CarbonIntensityResponseDTO;
import com.evcharger.backend.dto.EnergyDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
public class CarbonIntensityClient {
    private final RestClient restClient;
    private static final DateTimeFormatter API_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm'Z'").withZone(ZoneOffset.UTC);

    public CarbonIntensityClient() {
        this(RestClient.builder());
    }

    public CarbonIntensityClient(RestClient.Builder builder) {
        this.restClient = builder.baseUrl("https://api.carbonintensity.org.uk").build();
    }

    public List<EnergyDTO> getCarbonIntensity(Instant from, Instant to) {
        try {
            Map<Instant, EnergyDTO> uniqueIntervals = new HashMap<>();
            Instant current = from;

            while (current.isBefore(to)) {
                Instant chunkEnd = current.plus(24, ChronoUnit.HOURS);
                if (chunkEnd.isAfter(to)) {
                    chunkEnd = to;
                }

                String fromStr = API_FORMAT.format(current);
                String toStr = API_FORMAT.format(chunkEnd);
                if (fromStr.equals(toStr)) {
                    break;
                }

                URI uri = URI.create("https://api.carbonintensity.org.uk/generation/" + fromStr + "/" + toStr);
                CarbonIntensityResponseDTO response = restClient.get()
                        .uri(uri)
                        .retrieve()
                        .body(CarbonIntensityResponseDTO.class);

                if (response != null && response.getData() != null) {
                    for (EnergyDTO item : response.getData()) {
                        uniqueIntervals.put(item.getFrom(), item);
                    }
                }
                current = chunkEnd;
            }
            return new ArrayList<>(uniqueIntervals.values());
        } catch (RestClientException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "API is unavailable", ex);
        }
    }
}