package com.pilot.sim.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestTemplate;

@Configuration
public class RestClientConfig {

    @Value("${fastapi.url:http://localhost:8001}")
    private String fastapiUrl;

    @Bean
    public ObjectMapper objectMapper() {
        return new ObjectMapper();
    }

    @Bean
    public RestClient fastapiRestClient() {
        return RestClient.builder()
                .baseUrl(fastapiUrl)
                .build();
    }

    @Bean
    public RestTemplate fastapiRestTemplate() {
        return new RestTemplate();
    }
}
