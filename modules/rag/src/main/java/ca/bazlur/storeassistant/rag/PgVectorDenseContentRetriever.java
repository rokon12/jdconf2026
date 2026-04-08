package ca.bazlur.storeassistant.rag;

import com.pgvector.PGvector;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.rag.content.Content;
import dev.langchain4j.rag.content.ContentMetadata;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.query.Query;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;

final class PgVectorDenseContentRetriever implements ContentRetriever {

    private final DataSource dataSource;
    private final EmbeddingModel embeddingModel;
    private final RagProperties properties;
    private final String qualifiedTableName;

    PgVectorDenseContentRetriever(
            DataSource dataSource,
            EmbeddingModel embeddingModel,
            PolicyCorpus corpus,
            RagProperties properties) {
        this.dataSource = dataSource;
        this.embeddingModel = embeddingModel;
        this.properties = properties;
        this.qualifiedTableName = properties.getPgvector().getSchema() + "." + properties.getPgvector().getTable();
        initializeStore(corpus);
    }

    @Override
    public List<Content> retrieve(Query query) {
        Embedding embedding = embeddingModel.embed(query.text()).content();
        String region = RagQueryFilters.region(query);

        try (Connection connection = dataSource.getConnection()) {
            PGvector.registerTypes(connection);

            String sql = """
                    select segment_id, document_id, source, region, source_type, segment_index, content,
                           1 - (embedding <=> ?) as score
                    from %s
                    where (? is null or region in (?, 'GLOBAL'))
                    order by embedding <=> ?
                    limit ?
                    """.formatted(qualifiedTableName);

            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                PGvector vector = new PGvector(embedding.vector());
                statement.setObject(1, vector);
                if (region == null) {
                    statement.setNull(2, Types.VARCHAR);
                    statement.setNull(3, Types.VARCHAR);
                } else {
                    statement.setString(2, region);
                    statement.setString(3, region);
                }
                statement.setObject(4, vector);
                statement.setInt(5, properties.getDenseTopK());

                try (ResultSet resultSet = statement.executeQuery()) {
                    List<Content> results = new java.util.ArrayList<>();
                    while (resultSet.next()) {
                        double score = resultSet.getDouble("score");
                        if (score < properties.getMinScore()) {
                            continue;
                        }

                        Map<String, Object> segmentMetadata = new LinkedHashMap<>();
                        segmentMetadata.put("documentId", resultSet.getString("document_id"));
                        segmentMetadata.put("source", resultSet.getString("source"));
                        segmentMetadata.put("region", resultSet.getString("region"));
                        segmentMetadata.put("sourceType", resultSet.getString("source_type"));
                        segmentMetadata.put("segmentId", resultSet.getString("segment_id"));
                        segmentMetadata.put("segmentIndex", resultSet.getInt("segment_index"));

                        TextSegment segment = TextSegment.from(
                                resultSet.getString("content"),
                                Metadata.from(segmentMetadata));

                        Map<ContentMetadata, Object> metadata = new EnumMap<>(ContentMetadata.class);
                        metadata.put(ContentMetadata.EMBEDDING_ID, resultSet.getString("segment_id"));
                        metadata.put(ContentMetadata.SCORE, score);
                        results.add(Content.from(segment, metadata));
                    }
                    return results;
                }
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Failed to query pgvector retrieval store", exception);
        }
    }

    private void initializeStore(PolicyCorpus corpus) {
        List<TextSegment> segments = corpus.segments();
        List<Embedding> embeddings = embeddingModel.embedAll(segments).content();

        try (Connection connection = dataSource.getConnection()) {
            PGvector.registerTypes(connection);
            connection.setAutoCommit(false);

            try {
                for (String sql : createTableStatements()) {
                    try (PreparedStatement statement = connection.prepareStatement(sql)) {
                        statement.execute();
                    }
                }

                String resetSql = properties.getPgvector().isDropTableFirst()
                        ? "truncate table " + qualifiedTableName
                        : "delete from " + qualifiedTableName;
                try (PreparedStatement statement = connection.prepareStatement(resetSql)) {
                    statement.executeUpdate();
                }

                String insertSql = """
                        insert into %s (
                            segment_id, document_id, source, region, source_type, segment_index, content, embedding
                        ) values (?, ?, ?, ?, ?, ?, ?, ?)
                        """.formatted(qualifiedTableName);

                try (PreparedStatement statement = connection.prepareStatement(insertSql)) {
                    for (int index = 0; index < segments.size(); index++) {
                        TextSegment segment = segments.get(index);
                        Map<String, Object> metadata = segment.metadata().toMap();

                        statement.setString(1, corpus.segmentIds().get(index));
                        statement.setString(2, String.valueOf(metadata.get("documentId")));
                        statement.setString(3, String.valueOf(metadata.get("source")));
                        statement.setString(4, String.valueOf(metadata.get("region")));
                        statement.setString(5, String.valueOf(metadata.get("sourceType")));
                        statement.setInt(6, ((Number) metadata.get("segmentIndex")).intValue());
                        statement.setString(7, segment.text());
                        statement.setObject(8, new PGvector(embeddings.get(index).vector()));
                        statement.addBatch();
                    }
                    statement.executeBatch();
                }

                connection.commit();
            } catch (SQLException exception) {
                connection.rollback();
                throw exception;
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Failed to initialize pgvector retrieval store", exception);
        }
    }

    private List<String> createTableStatements() {
        int dimension = embeddingModel.dimension();
        String table = properties.getPgvector().getTable();
        return List.of(
                "create schema if not exists " + properties.getPgvector().getSchema(),
                """
                create table if not exists %s (
                    segment_id text primary key,
                    document_id text not null,
                    source text not null,
                    region text not null,
                    source_type text not null,
                    segment_index integer not null,
                    content text not null,
                    embedding vector(%d) not null
                )
                """.formatted(qualifiedTableName, dimension),
                "create index if not exists " + table + "_region_idx on " + qualifiedTableName + " (region)",
                "create index if not exists " + table + "_document_id_idx on " + qualifiedTableName + " (document_id)");
    }
}
