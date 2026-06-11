package com.personal.expensecalculator.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "app.ai.local")
public class LocalAiProperties {

    private String url = "http://localhost:11434/api/generate";
    private String model = "llama3.1:8b";
}