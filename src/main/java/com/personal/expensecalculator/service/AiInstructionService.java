package com.personal.expensecalculator.service;

import com.personal.expensecalculator.dto.ai.AiEventContext;
import com.personal.expensecalculator.dto.ai.AiPlannedAction;
import com.personal.expensecalculator.model.AiAction;
import com.personal.expensecalculator.model.AiConversation;
import com.personal.expensecalculator.model.AiMessage;
import com.personal.expensecalculator.model.Event;
import com.personal.expensecalculator.service.ai.AiActionExecutionService;
import com.personal.expensecalculator.service.ai.AiEventGuardService;
import com.personal.expensecalculator.util.AiMapper;
import com.personal.generated.model.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

import static org.apache.commons.lang3.StringEscapeUtils.escapeJson;

@Service
@RequiredArgsConstructor
@Transactional
public class AiInstructionService {

    private final AiConversationService aiConversationService;
    private final AiEventContextBuilder aiEventContextBuilder;
    private final AiActionExecutionService aiActionExecutionService;
    private final SplitService splitService;
    private final EventService eventService;
    private final AiEventGuardService aiEventGuardService;

    public AiInstructionResponseDTO processAiInstruction(AiInstructionRequestDTO request) {
        Event event = eventService.getEventEntityById(request.getEventId());
        aiEventGuardService.validateEventCanUseAssistant(event);

        AiConversation conversation = aiConversationService.getOrCreateActiveConversation(request.getEventId());

        AiMessage userMessage = aiConversationService.addUserMessage(conversation, request.getMessage());

        AiEventContext context = aiEventContextBuilder.buildContext(request.getEventId());

        List<AiPlannedAction> plannedActions = planMockActions(request.getMessage());

        List<AiAction> executedActions = aiActionExecutionService.executeActions(
                conversation,
                userMessage,
                context,
                plannedActions
        );

        AiEventContext refreshedContext = aiEventContextBuilder.buildContext(request.getEventId());
        EventReadinessDTO readiness = refreshedContext.readiness();

        CalculationResult calculationResult = resolveDeterministicCalculation(
                request.getEventId(),
                request.getMessage(),
                readiness
        );

        String assistantMessage = buildAssistantMessage(
                request.getMessage(),
                executedActions,
                calculationResult,
                readiness
        );

        aiConversationService.addAssistantMessage(conversation, assistantMessage);

        AiInstructionResponseDTO response = new AiInstructionResponseDTO();
        response.setConversationId(conversation.getId());
        response.setAssistantMessage(assistantMessage);
        response.setClarificationNeeded(hasStatus(executedActions, AiActionStatus.NEEDS_CLARIFICATION));
        response.setRequiresConfirmation(hasStatus(executedActions, AiActionStatus.REQUIRES_CONFIRMATION));
        response.setExecutedActions(executedActions.stream().map(AiMapper::toActionViewDTO).toList());
        response.setReadiness(readiness);
        response.setPreview(calculationResult.preview());
        response.setSettlement(calculationResult.settlement());

        return response;
    }

    private List<AiPlannedAction> planMockActions(String message) {
        String normalizedMessage = normalize(message);

        String displayName = extractAddParticipantName(message, normalizedMessage);

        if (displayName != null) {
            return List.of(new AiPlannedAction(
                    AiActionType.ADD_PARTICIPANT,
                    "{\"displayName\":\"" + escapeJson(displayName) + "\"}"
            ));
        }

        AiPlannedAction paymentAction = extractSetExpensePaymentAction(message, normalizedMessage);
        if (paymentAction != null) {
            return List.of(paymentAction);
        }

        return List.of();
    }

    private AiPlannedAction extractSetExpensePaymentAction(
            String originalMessage,
            String normalizedMessage
    ) {
        if (originalMessage == null || originalMessage.isBlank()) {
            return null;
        }

        String[] separators = {
                " a fost platit de ",
                " a fost plătit de ",
                " l-a platit ",
                " l-a plătit ",
                " a platit ",
                " a plătit "
        };

        for (String separator : separators) {
            int index = normalizedMessage.indexOf(separator);

            if (index < 0) {
                continue;
            }

            String expenseName = originalMessage.substring(0, index).trim();
            String participantName = originalMessage.substring(index + separator.length()).trim();

            expenseName = cleanupSimpleText(expenseName);
            participantName = cleanupSimpleText(participantName);

            if (expenseName.isBlank() || participantName.isBlank()) {
                return null;
            }

            String payload = """
                {
                  "expenseName": "%s",
                  "payments": [
                    {
                      "participantName": "%s"
                    }
                  ]
                }
                """.formatted(
                    escapeJson(expenseName),
                    escapeJson(participantName)
            );

            return new AiPlannedAction(
                    AiActionType.SET_EXPENSE_PAYMENTS,
                    payload
            );
        }

        return null;
    }

    private String extractAddParticipantName(String originalMessage, String normalizedMessage) {
        if (originalMessage == null || originalMessage.isBlank()) {
            return null;
        }

        String[] prefixes = {
                "adauga participant ",
                "adaugă participant ",
                "adauga-l pe ",
                "adaugă-l pe ",
                "adauga pe ",
                "adaugă pe ",
                "adauga ",
                "adaugă "
        };

        for (String prefix : prefixes) {
            if (normalizedMessage.startsWith(prefix)) {
                String displayName = originalMessage.substring(prefix.length()).trim();

                if (displayName.isBlank()) {
                    return null;
                }

                return cleanupParticipantName(displayName);
            }
        }

        return null;
    }

    private String cleanupSimpleText(String value) {
        if (value == null) {
            return "";
        }

        String cleaned = value.trim();

        cleaned = cleaned.replace(".", "");
        cleaned = cleaned.replace("!", "");
        cleaned = cleaned.replace("?", "");

        return cleaned.trim();
    }

    private String cleanupParticipantName(String displayName) {
        return cleanupSimpleText(displayName);
    }

    private String escapeJson(String value) {
        return value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"");
    }

    private CalculationResult resolveDeterministicCalculation(
            Long eventId,
            String message,
            EventReadinessDTO readiness
    ) {
        String normalizedMessage = normalize(message);

        if (asksForSettlement(normalizedMessage)) {
            if (!Boolean.TRUE.equals(readiness.getReady())) {
                return CalculationResult.empty();
            }

            SettlementViewDTO settlement = splitService.getSettlementTransactions(eventId);
            return new CalculationResult(null, settlement);
        }

        if (asksForPreview(normalizedMessage)) {
            if (!Boolean.TRUE.equals(readiness.getReady())) {
                return CalculationResult.empty();
            }

            SplitPreviewDTO preview = splitService.previewSplit(eventId, null);
            return new CalculationResult(preview, null);
        }

        return CalculationResult.empty();
    }

    private String buildAssistantMessage(
            String userMessage,
            List<AiAction> executedActions,
            CalculationResult calculationResult,
            EventReadinessDTO readiness
    ) {
        if (calculationResult.settlement() != null) {
            return buildSettlementMessage(calculationResult.settlement());
        }

        if (calculationResult.preview() != null) {
            return buildPreviewMessage(calculationResult.preview());
        }

        if (!Boolean.TRUE.equals(readiness.getReady()) && asksForCalculation(userMessage)) {
            return buildNotReadyMessage(readiness);
        }

        if (!executedActions.isEmpty()) {
            return executedActions.stream()
                    .map(this::actionMessage)
                    .filter(message -> message != null && !message.isBlank())
                    .reduce((first, second) -> first + " " + second)
                    .orElse("Am executat acțiunea cerută.");
        }

        return "Am primit mesajul: \""
                + userMessage
                + "\". Momentan partea de interpretare AI pentru modificări nu este implementată încă.";
    }

    private String buildPreviewMessage(SplitPreviewDTO preview) {
        if (preview.getBalances() == null || preview.getBalances().isEmpty()) {
            return "Preview-ul nu are balanțe de afișat.";
        }

        return "Am calculat preview-ul. Vezi câmpul preview din răspuns pentru balanțele detaliate.";
    }

    private String buildSettlementMessage(SettlementViewDTO settlement) {
        if (settlement.getTransactions() == null || settlement.getTransactions().isEmpty()) {
            return "Am calculat settlement-ul. Nu mai există tranzacții de făcut.";
        }

        return "Am calculat settlement-ul. Vezi câmpul settlement din răspuns pentru tranzacțiile recomandate.";
    }

    private String buildNotReadyMessage(EventReadinessDTO readiness) {
        if (readiness.getIssues() == null || readiness.getIssues().isEmpty()) {
            return "Eventul nu este încă pregătit pentru calcul.";
        }

        String issues = readiness.getIssues().stream()
                .map(issue -> "- " + issue.getMessage())
                .reduce((first, second) -> first + "\n" + second)
                .orElse("");

        return "Nu pot calcula încă. Mai trebuie rezolvate următoarele:\n" + issues;
    }

    private String actionMessage(AiAction action) {
        if (action.getStatus() == AiActionStatus.FAILED) {
            return "Nu am putut executa "
                    + action.getActionType()
                    + ": "
                    + action.getErrorMessage();
        }

        if (action.getAssistantMessage() != null && !action.getAssistantMessage().isBlank()) {
            return action.getAssistantMessage();
        }

        return "Am executat: " + action.getActionType() + ".";
    }

    private boolean hasStatus(
            List<AiAction> actions,
            AiActionStatus status
    ) {
        return actions.stream().anyMatch(action -> action.getStatus() == status);
    }

    private boolean asksForCalculation(String message) {
        String normalizedMessage = normalize(message);

        return asksForPreview(normalizedMessage) || asksForSettlement(normalizedMessage);
    }

    private boolean asksForPreview(String normalizedMessage) {
        return containsAny(
                normalizedMessage,
                "preview",
                "balanta",
                "balanță",
                "calcul",
                "calculeaza",
                "calculează",
                "cat am de plata",
                "cât am de plată",
                "cat avem de plata",
                "cât avem de plată"
        );
    }

    private boolean asksForSettlement(String normalizedMessage) {
        return containsAny(
                normalizedMessage,
                "settlement",
                "datorii",
                "de dat",
                "cine cui",
                "tranzactii",
                "tranzacții",
                "cat trebuie sa dau",
                "cât trebuie să dau",
                "cat trebuie sa platesc",
                "cât trebuie să plătesc"
        );
    }

    private boolean containsAny(String text, String... candidates) {
        for (String candidate : candidates) {
            if (text.contains(candidate)) {
                return true;
            }
        }

        return false;
    }

    private String normalize(String message) {
        return message == null
                ? ""
                : message.toLowerCase(Locale.ROOT);
    }

    private record CalculationResult(
            SplitPreviewDTO preview,
            SettlementViewDTO settlement
    ) {
        private static CalculationResult empty() {
            return new CalculationResult(null, null);
        }
    }
}