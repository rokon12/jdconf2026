package ca.bazlur.storeassistant.app.ai;

import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;

public interface StoreAssistantFallbackAiService {

    String chat(@MemoryId String conversationId, @UserMessage @V("message") String message);
}
