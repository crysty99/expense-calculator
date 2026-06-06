package com.personal.expensecalculator.service.ai.planner;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.personal.expensecalculator.config.OpenAiProperties;
import com.personal.expensecalculator.dto.ai.AiEventContext;
import com.personal.expensecalculator.dto.ai.AiPlannerOutputDTO;
import com.personal.expensecalculator.dto.ai.AiPlannerResult;
import com.personal.expensecalculator.exceptions.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@ConditionalOnProperty(
        prefix = "app.ai.openai",
        name = "enabled",
        havingValue = "true"
)
public class OpenAiPlannerService implements AiPlannerService {

    private final OpenAiProperties openAiProperties;
    private final ObjectMapper objectMapper;
    private final AiPlannerPromptBuilder promptBuilder;
    private final AiPlannerJsonSchemaProvider schemaProvider;
    private final AiPlannerOutputMapper outputMapper;

    @Override
    public AiPlannerResult plan(
            String userMessage,
            AiEventContext context
    ) {
        System.out.println("ENV OPENAI_API_KEY exists: " + (System.getenv("OPENAI_API_KEY") != null));
        System.out.println("PROP apiKey exists: " + (openAiProperties.getApiKey() != null && !openAiProperties.getApiKey().isBlank()));        if (openAiProperties.getApiKey() == null || openAiProperties.getApiKey().isBlank()) {
            throw new BusinessException("OpenAI API key is not configured.");
        }

        String systemPrompt = promptBuilder.buildSystemPrompt();
        String userPrompt = promptBuilder.buildUserPrompt(userMessage, context);

        String plannerResponseJson = callOpenAi(systemPrompt, userPrompt);

        try {
            AiPlannerOutputDTO output = objectMapper.readValue(plannerResponseJson, AiPlannerOutputDTO.class);
            return outputMapper.toPlannerResult(output);
        } catch (Exception exception) {
            throw new BusinessException("Could not parse AI planner response.");
        }
    }

    private String callOpenAi(
            String systemPrompt,
            String userPrompt
    ) {
        Map<String, Object> requestBody = Map.of(
                "model", openAiProperties.getModel(),
                "input", List.of(
                        Map.of(
                                "role", "system",
                                "content", systemPrompt
                        ),
                        Map.of(
                                "role", "user",
                                "content", userPrompt
                        )
                ),
                "text", Map.of(
                        "format", Map.of(
                                "type", "json_schema",
                                "name", "ai_planner_output",
                                "strict", true,
                                "schema", parseSchema()
                        )
                )
        );

        JsonNode response = RestClient.create()
                .post()
                .uri(openAiProperties.getUrl())
                .header("Authorization", "Bearer " + openAiProperties.getApiKey())
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestBody)
                .retrieve()
                .body(JsonNode.class);

        return extractOutputText(response);
    }

    private JsonNode parseSchema() {
        try {
            return objectMapper.readTree(schemaProvider.getPlannerOutputSchema());
        } catch (Exception exception) {
            throw new BusinessException("Could not parse AI planner JSON schema.");
        }
    }

    private String extractOutputText(JsonNode response) {
        JsonNode output = response.path("output");

        if (!output.isArray()) {
            throw new BusinessException("AI planner response does not contain output.");
        }

        for (JsonNode outputItem : output) {
            JsonNode content = outputItem.path("content");

            if (!content.isArray()) {
                continue;
            }

            for (JsonNode contentItem : content) {
                if ("output_text".equals(contentItem.path("type").asText())) {
                    return contentItem.path("text").asText();
                }
            }
        }

        throw new BusinessException("AI planner returned no output text.");
    }
}