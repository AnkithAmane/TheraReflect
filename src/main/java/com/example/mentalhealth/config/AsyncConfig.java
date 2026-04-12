package com.example.mentalhealth.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Enables Spring's @Async support so OTP emails are dispatched
 * on a background thread, keeping login redirects instant.
 */
@Configuration
@EnableAsync
public class AsyncConfig {
}
