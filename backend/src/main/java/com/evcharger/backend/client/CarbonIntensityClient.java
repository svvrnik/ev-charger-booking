package com.evcharger.backend.client;

import com.evcharger.backend.dto.CarbonIntensityResponseDTO;
import com.evcharger.backend.dto.EnergyDTO;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Component
public class CarbonIntensityClient {
    private final RestClient restClient;

    public CarbonIntensityClient(){
        this(RestClient.builder());
    }

    public CarbonIntensityClient(RestClient.Builder builder) {
        this.restClient = builder.baseUrl("https://api.carbonintensity.org.uk").build();
    }

    public List<EnergyDTO> getCarbonIntensity(Instant from, Instant to) {
        Instant fromMinutes = from.truncatedTo(ChronoUnit.MINUTES);
        Instant toMinutes = to.truncatedTo(ChronoUnit.MINUTES);

        try{
            CarbonIntensityResponseDTO response = restClient.get().uri("/generation/{from}/{to}",fromMinutes, toMinutes)
                    .retrieve()
                    .body(CarbonIntensityResponseDTO.class);
            if (response == null || response.getData()== null){
                return List.of();
            }else{
                return response.getData();
            }
        }catch(RestClientException ex){
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "API is unavailable", ex);
        }
    }
}
