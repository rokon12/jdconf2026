package ca.bazlur.storeassistant.app.ai;

import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.memory.ChatMemory;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.springframework.stereotype.Component;

@Component
public class ConversationScopedChatMemory {

    private final ConcurrentMap<String, ChatMemory> memories = new ConcurrentHashMap<>();

    public ChatMemory get(String conversationId, int maxMessages) {
        return memories.computeIfAbsent(
                conversationId,
                ignored -> MessageWindowChatMemory.withMaxMessages(maxMessages));
    }

    public Optional<List<ChatMessage>> findMessages(String conversationId) {
        ChatMemory memory = memories.get(conversationId);
        if (memory == null) {
            return Optional.empty();
        }
        return Optional.of(List.copyOf(memory.messages()));
    }
}
