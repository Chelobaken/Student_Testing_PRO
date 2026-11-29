package org.santayn.skillcheck.service.ai;

import java.util.List;

/** Запрос к языковой модели в формате чата. */
public interface AiChatClient {

    AiChatResult complete(AiChatRequest request);

    record Message(String role, String content) {
        public static Message system(String content) {
            return new Message("system", content);
        }

        public static Message user(String content) {
            return new Message("user", content);
        }
    }

    /** @param json ответ обязан быть JSON-объектом (провайдер может включить режим JSON) */
    record AiChatRequest(String model, List<Message> messages, double temperature, int maxTokens, boolean json) {
        public AiChatRequest(String model, List<Message> messages, double temperature, int maxTokens) {
            this(model, messages, temperature, maxTokens, false);
        }
    }

    record AiChatResult(String text, long inputTokens, long outputTokens) {
    }
}
