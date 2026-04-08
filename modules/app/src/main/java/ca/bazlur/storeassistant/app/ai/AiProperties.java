package ca.bazlur.storeassistant.app.ai;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "store-assistant.ai")
public class AiProperties {

    private boolean enabled;
    private Provider provider = Provider.OPENAI;
    private String apiKey = "";
    private String modelName = "gpt-5.4-mini";
    private String fallbackModelName = "gpt-4.1-mini";
    private String ollamaBaseUrl = "http://localhost:11434";
    private double temperature = 0.2;
    private boolean logRequests;
    private boolean logResponses;
    private ResponseMode responseMode = ResponseMode.JSON;
    private int outputGuardrailMaxRetries = 2;
    private int chatMemoryMaxMessages = 20;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getApiKey() {
        return apiKey;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    public String getModelName() {
        return modelName;
    }

    public void setModelName(String modelName) {
        this.modelName = modelName;
    }

    public String getFallbackModelName() {
        return fallbackModelName;
    }

    public void setFallbackModelName(String fallbackModelName) {
        this.fallbackModelName = fallbackModelName;
    }

    public double getTemperature() {
        return temperature;
    }

    public void setTemperature(double temperature) {
        this.temperature = temperature;
    }

    public boolean isLogRequests() {
        return logRequests;
    }

    public void setLogRequests(boolean logRequests) {
        this.logRequests = logRequests;
    }

    public boolean isLogResponses() {
        return logResponses;
    }

    public void setLogResponses(boolean logResponses) {
        this.logResponses = logResponses;
    }

    public ResponseMode getResponseMode() {
        return responseMode;
    }

    public void setResponseMode(ResponseMode responseMode) {
        this.responseMode = responseMode;
    }

    public int getOutputGuardrailMaxRetries() {
        return outputGuardrailMaxRetries;
    }

    public void setOutputGuardrailMaxRetries(int outputGuardrailMaxRetries) {
        this.outputGuardrailMaxRetries = outputGuardrailMaxRetries;
    }

    public int getChatMemoryMaxMessages() {
        return chatMemoryMaxMessages;
    }

    public void setChatMemoryMaxMessages(int chatMemoryMaxMessages) {
        this.chatMemoryMaxMessages = chatMemoryMaxMessages;
    }

    public Provider getProvider() {
        return provider;
    }

    public void setProvider(Provider provider) {
        this.provider = provider;
    }

    public String getOllamaBaseUrl() {
        return ollamaBaseUrl;
    }

    public void setOllamaBaseUrl(String ollamaBaseUrl) {
        this.ollamaBaseUrl = ollamaBaseUrl;
    }

    public enum ResponseMode {
        JSON,
        TEXT
    }

    public enum Provider {
        OPENAI,
        OLLAMA
    }
}
