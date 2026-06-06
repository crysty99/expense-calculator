package com.personal.expensecalculator.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "app.ai.openai")
public class OpenAiProperties {

    private boolean enabled;
    private String apiKey;
    private String model = "gpt-4.1-mini";
    private String url = "https://api.openai.com/v1/responses";
}