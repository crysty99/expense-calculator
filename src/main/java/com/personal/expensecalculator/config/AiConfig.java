package com.personal.expensecalculator.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({
        AiProviderProperties.class,
        OpenAiProperties.class,
        LocalAiProperties.class
})
public class AiConfig {
}