package com.enterprise.auth.config;

import com.warrenstrange.googleauth.GoogleAuthenticator;
import org.mockito.Mockito;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.mail.javamail.JavaMailSender;
import ua_parser.Parser;

/**
 * Test configuration providing mocked beans for integration tests.
 * This configuration helps run tests without requiring external services.
 */
@TestConfiguration
public class TestConfig {

    /**
     * Mock Redis connection factory for tests.
     */
    @Bean
    @Primary
    public RedisConnectionFactory redisConnectionFactory() {
        return Mockito.mock(RedisConnectionFactory.class);
    }

    /**
     * Mock JavaMailSender for tests.
     */
    @Bean
    @Primary
    public JavaMailSender javaMailSender() {
        return Mockito.mock(JavaMailSender.class);
    }

    /**
     * Real GoogleAuthenticator for MFA tests.
     */
    @Bean
    @Primary
    public GoogleAuthenticator googleAuthenticator() {
        return new GoogleAuthenticator();
    }

    /**
     * Real UA Parser for device detection tests.
     */
    @Bean
    @Primary
    public Parser uaParser() {
        return new Parser();
    }
}
