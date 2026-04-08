package ca.bazlur.storeassistant.rag;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "store-assistant.rag")
public class RagProperties {

    private String corpusPath = "policy-corpus";
    private int topK = 5;
    private double minScore = 0.6;
    private boolean hybridEnabled = true;
    private int denseTopK = 8;
    private int lexicalTopK = 8;
    private double lexicalMinScore = 0.3;
    private int rrfK = 60;
    private int chunkSize = 300;
    private int chunkOverlap = 40;
    private final Pgvector pgvector = new Pgvector();

    public String getCorpusPath() {
        return corpusPath;
    }

    public void setCorpusPath(String corpusPath) {
        this.corpusPath = corpusPath;
    }

    public int getTopK() {
        return topK;
    }

    public void setTopK(int topK) {
        this.topK = topK;
    }

    public double getMinScore() {
        return minScore;
    }

    public void setMinScore(double minScore) {
        this.minScore = minScore;
    }

    public boolean isHybridEnabled() {
        return hybridEnabled;
    }

    public void setHybridEnabled(boolean hybridEnabled) {
        this.hybridEnabled = hybridEnabled;
    }

    public int getDenseTopK() {
        return denseTopK;
    }

    public void setDenseTopK(int denseTopK) {
        this.denseTopK = denseTopK;
    }

    public int getLexicalTopK() {
        return lexicalTopK;
    }

    public void setLexicalTopK(int lexicalTopK) {
        this.lexicalTopK = lexicalTopK;
    }

    public double getLexicalMinScore() {
        return lexicalMinScore;
    }

    public void setLexicalMinScore(double lexicalMinScore) {
        this.lexicalMinScore = lexicalMinScore;
    }

    public int getRrfK() {
        return rrfK;
    }

    public void setRrfK(int rrfK) {
        this.rrfK = rrfK;
    }

    public int getChunkSize() {
        return chunkSize;
    }

    public void setChunkSize(int chunkSize) {
        this.chunkSize = chunkSize;
    }

    public int getChunkOverlap() {
        return chunkOverlap;
    }

    public void setChunkOverlap(int chunkOverlap) {
        this.chunkOverlap = chunkOverlap;
    }

    public Pgvector getPgvector() {
        return pgvector;
    }

    public static class Pgvector {

        private boolean enabled;
        private boolean fallbackToInMemoryOnError = true;
        private boolean dropTableFirst = true;
        private String host = "localhost";
        private int port = 5432;
        private String database = "storeassistant";
        private String user = "storeassistant";
        private String password = "storeassistant";
        private String schema = "store_assistant";
        private String table = "rag_segments";

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public boolean isFallbackToInMemoryOnError() {
            return fallbackToInMemoryOnError;
        }

        public void setFallbackToInMemoryOnError(boolean fallbackToInMemoryOnError) {
            this.fallbackToInMemoryOnError = fallbackToInMemoryOnError;
        }

        public boolean isDropTableFirst() {
            return dropTableFirst;
        }

        public void setDropTableFirst(boolean dropTableFirst) {
            this.dropTableFirst = dropTableFirst;
        }

        public String getHost() {
            return host;
        }

        public void setHost(String host) {
            this.host = host;
        }

        public int getPort() {
            return port;
        }

        public void setPort(int port) {
            this.port = port;
        }

        public String getDatabase() {
            return database;
        }

        public void setDatabase(String database) {
            this.database = database;
        }

        public String getUser() {
            return user;
        }

        public void setUser(String user) {
            this.user = user;
        }

        public String getPassword() {
            return password;
        }

        public void setPassword(String password) {
            this.password = password;
        }

        public String getSchema() {
            return schema;
        }

        public void setSchema(String schema) {
            this.schema = schema;
        }

        public String getTable() {
            return table;
        }

        public void setTable(String table) {
            this.table = table;
        }
    }
}
