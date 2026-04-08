package ca.bazlur.storeassistant.rag;

import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.embedding.onnx.allminilml6v2.AllMiniLmL6V2EmbeddingModel;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.content.retriever.EmbeddingStoreContentRetriever;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore;
import dev.langchain4j.data.embedding.Embedding;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.postgresql.ds.PGSimpleDataSource;

@Configuration
public class RagConfiguration {

    private static final Logger log = LoggerFactory.getLogger(RagConfiguration.class);

    @Bean
    EmbeddingModel storeAssistantEmbeddingModel() {
        return new AllMiniLmL6V2EmbeddingModel();
    }

    @Bean
    PolicyCorpusLoader policyCorpusLoader() {
        return new PolicyCorpusLoader();
    }

    @Bean
    PolicyCorpus storeAssistantPolicyCorpus(
            PolicyCorpusLoader corpusLoader,
            RagProperties properties) {
        PolicyCorpus corpus = corpusLoader.load(properties);
        log.info(
                "Loaded {} policy documents and {} segments from {}",
                corpus.documentCount(),
                corpus.segments().size(),
                corpus.root());
        return corpus;
    }

    ContentRetriever denseContentRetriever(
            EmbeddingModel embeddingModel,
            PolicyCorpus corpus,
            RagProperties properties) {
        ContentRetriever denseRetriever;
        if (properties.getPgvector().isEnabled()) {
            try {
                denseRetriever = new PgVectorDenseContentRetriever(pgVectorDataSource(properties), embeddingModel, corpus, properties);
                return new AnnotatingContentRetriever(denseRetriever, "dense");
            } catch (RuntimeException exception) {
                if (!properties.getPgvector().isFallbackToInMemoryOnError()) {
                    throw exception;
                }
                log.warn("Falling back to in-memory dense retrieval because pgvector initialization failed", exception);
            }
        }

        EmbeddingStore<TextSegment> embeddingStore = new InMemoryEmbeddingStore<>();
        ingest(embeddingStore, embeddingModel, corpus);
        denseRetriever = EmbeddingStoreContentRetriever.builder()
                .embeddingStore(embeddingStore)
                .embeddingModel(embeddingModel)
                .maxResults(properties.isHybridEnabled() ? properties.getDenseTopK() : properties.getTopK())
                .minScore(properties.getMinScore())
                .dynamicFilter(RagQueryFilters::regionFilter)
                .displayName("store-policy-retriever")
                .build();
        return new AnnotatingContentRetriever(denseRetriever, "dense");
    }

    @Bean
    ContentRetriever storeAssistantContentRetriever(
            EmbeddingModel embeddingModel,
            PolicyCorpus corpus,
            RagProperties properties) {
        ContentRetriever denseContentRetriever = denseContentRetriever(embeddingModel, corpus, properties);
        return new HybridContentRetriever(
                denseContentRetriever,
                new AnnotatingContentRetriever(new KeywordContentRetriever(corpus.segments(), properties), "lexical"),
                properties);
    }

    private void ingest(
            EmbeddingStore<TextSegment> embeddingStore,
            EmbeddingModel embeddingModel,
            PolicyCorpus corpus) {
        List<Embedding> embeddings = embeddingModel.embedAll(corpus.segments()).content();
        embeddingStore.removeAll();
        embeddingStore.addAll(corpus.segmentIds(), embeddings, corpus.segments());
    }

    private PGSimpleDataSource pgVectorDataSource(RagProperties properties) {
        RagProperties.Pgvector pgvector = properties.getPgvector();
        PGSimpleDataSource dataSource = new PGSimpleDataSource();
        dataSource.setServerNames(new String[] {pgvector.getHost()});
        dataSource.setPortNumbers(new int[] {pgvector.getPort()});
        dataSource.setDatabaseName(pgvector.getDatabase());
        dataSource.setUser(pgvector.getUser());
        dataSource.setPassword(pgvector.getPassword());
        return dataSource;
    }
}
