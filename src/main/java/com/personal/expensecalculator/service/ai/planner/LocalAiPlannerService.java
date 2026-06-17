package com.personal.expensecalculator.service.ai.planner;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.personal.expensecalculator.config.LocalAiProperties;
import com.personal.expensecalculator.dto.ai.AiEventContext;
import com.personal.expensecalculator.dto.ai.AiPlannerOutputDTO;
import com.personal.expensecalculator.dto.ai.AiPlannerResult;
import com.personal.expensecalculator.exceptions.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

@Service
@RequiredArgsConstructor
@ConditionalOnProperty(
        prefix = "app.ai",
        name = "provider",
        havingValue = "local"
)
public class LocalAiPlannerService implements AiPlannerService {

    private final LocalAiProperties localAiProperties;
    private final ObjectMapper objectMapper;
    private final AiPlannerPromptBuilder promptBuilder;
    private final AiPlannerOutputMapper outputMapper;

    @Override
    public AiPlannerResult plan(
            String userMessage,
            AiEventContext context
    ) {
        Instant startedAt = Instant.now();

        String systemPrompt = promptBuilder.buildSystemPrompt();
        String userPrompt = promptBuilder.buildUserPrompt(userMessage, context);

        String fullPrompt = buildPrompt(systemPrompt, userPrompt);

        logPromptStats(fullPrompt);

        String plannerResponseJson = callLocalModel(fullPrompt);

        long elapsedMillis = Duration.between(startedAt, Instant.now()).toMillis();

        System.out.println("AI local response time ms: " + elapsedMillis);
        System.out.println("AI local response chars: " + plannerResponseJson.length());
        System.out.println("AI local response estimated tokens: " + estimateTokens(plannerResponseJson));
        System.out.println("AI planner raw response: " + plannerResponseJson);

        try {
            AiPlannerOutputDTO output = objectMapper.readValue(plannerResponseJson, AiPlannerOutputDTO.class);
            return outputMapper.toPlannerResult(output);
        } catch (Exception exception) {
            throw new BusinessException("Could not parse local AI planner response.");
        }
    }

    private String callLocalModel(String fullPrompt) {
        Map<String, Object> requestBody = Map.of(
                "model", localAiProperties.getModel(),
                "prompt", fullPrompt,
                "stream", false,
                "format", "json",
                "options", Map.of(
                        "temperature", 0
                )
        );

        JsonNode response = RestClient.create()
                .post()
                .uri(localAiProperties.getUrl())
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestBody)
                .retrieve()
                .body(JsonNode.class);

        return extractResponseText(response);
    }

    private String buildPrompt(
            String systemPrompt,
            String userPrompt
    ) {
        return """
                %s

                %s

                Return only valid JSON.
                Do not include markdown.
                Do not include explanation outside JSON.
                """.formatted(systemPrompt, userPrompt);
    }

    private void logPromptStats(String fullPrompt) {
        System.out.println("AI local model: " + localAiProperties.getModel());
        System.out.println("AI local prompt chars: " + fullPrompt.length());
        System.out.println("AI local prompt estimated tokens: " + estimateTokens(fullPrompt));
    }

    private int estimateTokens(String text) {
        if (text == null || text.isBlank()) {
            return 0;
        }

        return Math.max(1, text.length() / 4);
    }

    private String extractResponseText(JsonNode response) {
        String text = response.path("response").asText();

        if (text == null || text.isBlank()) {
            throw new BusinessException("Local AI planner returned no response.");
        }

        return text;
    }
}