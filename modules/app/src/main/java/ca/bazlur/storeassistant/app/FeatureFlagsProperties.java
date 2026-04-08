package ca.bazlur.storeassistant.app;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "features")
public class FeatureFlagsProperties {

    private String stage = "stage-1";
    private boolean rag;
    private boolean hybrid;
    private boolean observability;
    private boolean guardrails;
    private final Tools tools = new Tools();

    public String getStage() {
        return stage;
    }

    public void setStage(String stage) {
        this.stage = stage;
    }

    public boolean isRag() {
        return rag;
    }

    public void setRag(boolean rag) {
        this.rag = rag;
    }

    public boolean isHybrid() {
        return hybrid;
    }

    public void setHybrid(boolean hybrid) {
        this.hybrid = hybrid;
    }

    public boolean isObservability() {
        return observability;
    }

    public void setObservability(boolean observability) {
        this.observability = observability;
    }

    public boolean isGuardrails() {
        return guardrails;
    }

    public void setGuardrails(boolean guardrails) {
        this.guardrails = guardrails;
    }

    public Tools getTools() {
        return tools;
    }

    public static class Tools {

        private boolean read = true;
        private boolean write;

        public boolean isRead() {
            return read;
        }

        public void setRead(boolean read) {
            this.read = read;
        }

        public boolean isWrite() {
            return write;
        }

        public void setWrite(boolean write) {
            this.write = write;
        }
    }
}
