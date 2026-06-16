package com.personal.expensecalculator.service.ai.planner;

import org.springframework.stereotype.Component;

@Component
public class OpenAiPlannerJsonSchemaProvider {

    public String getPlannerOutputSchema() {
        return """
                {
                  "type": "object",
                  "additionalProperties": false,
                  "required": ["assistantMessage", "actions"],
                  "properties": {
                    "assistantMessage": {
                      "type": "string"
                    },
                    "actions": {
                      "type": "array",
                      "items": {
                        "type": "object",
                        "additionalProperties": false,
                        "required": ["actionType", "payloadJson"],
                        "properties": {
                          "actionType": {
                            "type": "string",
                            "enum": [
                              "ADD_PARTICIPANT",
                              "UPDATE_PARTICIPANT",
                              "DEACTIVATE_PARTICIPANT",
                              "CREATE_EXPENSE",
                              "UPDATE_EXPENSE",
                              "DELETE_EXPENSE",
                              "ADD_EXPENSE_ITEM",
                              "UPDATE_EXPENSE_ITEM",
                              "DELETE_EXPENSE_ITEM",
                              "SET_EXPENSE_PAYMENTS",
                              "CREATE_OR_UPDATE_SPLIT_RULE",
                              "DELETE_SPLIT_RULE",
                              "RECORD_SETTLEMENT_ADJUSTMENT",
                              "DELETE_SETTLEMENT_ADJUSTMENT"
                            ]
                          },
                          "payloadJson": {
                            "type": "object"
                          }
                        }
                      }
                    }
                  }
                }
                """;
    }
}