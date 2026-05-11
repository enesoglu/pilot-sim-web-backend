package com.pilot.sim.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.converter.FormHttpMessageConverter;
import org.springframework.http.converter.ResourceHttpMessageConverter;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestTemplate;

import java.util.List;

@Configuration
public class RestClientConfig {

    @Value("${fastapi.url:http://localhost:8001}")
    private String fastapiUrl;

    @Bean
    public RestClient fastapiRestClient() {
        return RestClient.builder()
                .baseUrl(fastapiUrl)
                .build();
    }

    /**
     * RestTemplate with multipart/form-data support for FastAPI calls.
     * RestClient (Spring 7) has edge-cases with multipart; RestTemplate is reliable.
     */
    @Bean
    public RestTemplate fastapiRestTemplate() {
        var template = new RestTemplate(List.of(
                new FormHttpMessageConverter(),
                new ResourceHttpMessageConverter(),
                new StringHttpMessageConverter(),
                new MappingJackson2HttpMessageConverter()
        ));
        return template;
    }
}
