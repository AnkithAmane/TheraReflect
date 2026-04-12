package com.example.mentalhealth.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

/**
 * Provides a shared, timeout-configured RestTemplate bean.
 *
 * Without timeouts, a hung AI service would hold a thread open
 * indefinitely, exhausting the servlet thread pool (memory + thread leak).
 */
@Configuration
public class RestTemplateConfig {

    /**
     * Shared ObjectMapper — avoids creating a new instance per-class,
     * which wastes memory and loses custom module registrations.
     */
    @Bean
    @Primary
    public ObjectMapper objectMapper() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        return mapper;
    }

    @Bean
    public RestTemplate restTemplate() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5_000);   // 5 s to establish connection
        factory.setReadTimeout(30_000);     // 30 s to wait for AI response
        return new RestTemplate(factory);
    }
}
