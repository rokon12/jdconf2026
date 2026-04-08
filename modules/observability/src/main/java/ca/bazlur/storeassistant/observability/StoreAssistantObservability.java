package ca.bazlur.storeassistant.observability;

import java.util.List;

public interface StoreAssistantObservability {

    String currentRequestId();

    void retrievalCompleted(String query, String region, int count, List<String> sources);

    void retrievalFailed(String query, String region, RuntimeException exception);

    void toolExecutionStarted(String toolCallId, String toolName, String arguments);

    void toolExecutionCompleted(String toolCallId, String toolName, String arguments, String result, boolean failed);

    void setVerbose(boolean verbose);
}
