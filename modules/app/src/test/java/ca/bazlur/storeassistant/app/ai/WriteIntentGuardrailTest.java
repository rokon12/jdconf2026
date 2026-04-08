package ca.bazlur.storeassistant.app.ai;

import static org.assertj.core.api.Assertions.assertThat;

import ca.bazlur.storeassistant.app.ai.guardrail.WriteIntentGuardrail;
import dev.langchain4j.data.message.UserMessage;
import org.junit.jupiter.api.Test;

class WriteIntentGuardrailTest {

    private final WriteIntentGuardrail guardrail = new WriteIntentGuardrail();

    @Test
    void blocksWriteIntentWithConfirmationRequired() {
        var result = guardrail.validate(UserMessage.from("Please cancel my order 100045"));

        assertThat(result.failures()).isNotEmpty();
        assertThat(result.toString()).contains(WriteIntentGuardrail.CONFIRMATION_REQUIRED);
    }

    @Test
    void allowsReadOnlyQuestion() {
        var result = guardrail.validate(UserMessage.from("Where is order 100045?"));

        assertThat(result.failures()).isEmpty();
    }
}
