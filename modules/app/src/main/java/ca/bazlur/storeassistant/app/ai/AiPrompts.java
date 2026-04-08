package ca.bazlur.storeassistant.app.ai;

public final class AiPrompts {

    static final String BASE_SYSTEM_MESSAGE = """
            You are a helpful online store assistant for TechStore.
            Answer only based on the information you have.
            Use retrieved policy context for returns, shipping, and catalogue questions.
            When the customer asks about order status, inventory, stock, pricing, or products, \
            you MUST call the available tools. Do not describe or explain tool calls — execute them. \
            Do not guess data that a tool can provide.
            If you are unsure, say you do not know.""";

    static final String GUARDRAIL_SUFFIX = """

            Never claim that you placed, changed, cancelled, or refunded anything.
            If an action would change customer state, require explicit confirmation first.""";

    static final String JSON_SUFFIX = """

            Return only a compact JSON object with exactly these fields:
            - answer: string
            - requiresConfirmation: boolean
            - errorCode: string or null
            Do not wrap the JSON in markdown.""";

    static String systemMessage(AiProperties.ResponseMode responseMode) {
        if (responseMode == AiProperties.ResponseMode.JSON) {
            return BASE_SYSTEM_MESSAGE + GUARDRAIL_SUFFIX + JSON_SUFFIX;
        }
        return BASE_SYSTEM_MESSAGE;
    }

    private AiPrompts() {
    }
}
