package ca.bazlur.storeassistant.rag;

import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.document.splitter.DocumentSplitters;
import dev.langchain4j.data.segment.TextSegment;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

class PolicyCorpusLoader {

    PolicyCorpus load(RagProperties properties) {
        Path root = resolveCorpusRoot(properties.getCorpusPath());
        List<Document> documents = loadDocuments(root);
        List<TextSegment> rawSegments = DocumentSplitters.recursive(
                        properties.getChunkSize(),
                        properties.getChunkOverlap())
                .splitAll(documents);

        List<TextSegment> segments = new ArrayList<>(rawSegments.size());
        List<String> segmentIds = new ArrayList<>(rawSegments.size());
        for (int index = 0; index < rawSegments.size(); index++) {
            TextSegment rawSegment = rawSegments.get(index);
            Map<String, Object> metadata = new LinkedHashMap<>(rawSegment.metadata().toMap());
            String documentId = String.valueOf(metadata.get("documentId"));
            String segmentId = documentId + "#segment-" + index;
            metadata.put("segmentId", segmentId);
            metadata.put("segmentIndex", index);

            segments.add(TextSegment.from(rawSegment.text(), Metadata.from(metadata)));
            segmentIds.add(segmentId);
        }

        return new PolicyCorpus(root, documents.size(), List.copyOf(segments), List.copyOf(segmentIds));
    }

    private List<Document> loadDocuments(Path root) {
        if (!Files.exists(root)) {
            throw new IllegalStateException("RAG corpus path does not exist: " + root.toAbsolutePath());
        }

        try (var paths = Files.walk(root)) {
            return paths.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().endsWith(".md"))
                    .sorted()
                    .map(path -> toDocument(root, path))
                    .toList();
        } catch (IOException exception) {
            throw new IllegalStateException("Failed to load policy corpus from " + root.toAbsolutePath(), exception);
        }
    }

    private Document toDocument(Path root, Path file) {
        try {
            String source = root.relativize(file).toString().replace(file.getFileSystem().getSeparator(), "/");
            Metadata metadata = Metadata.from(Map.of(
                    "documentId", inferDocumentId(source),
                    "source", source,
                    "region", inferRegion(source),
                    "sourceType", inferSourceType(source)));
            return Document.from(Files.readString(file), metadata);
        } catch (IOException exception) {
            throw new IllegalStateException("Failed to read policy document " + file.toAbsolutePath(), exception);
        }
    }

    private Path resolveCorpusRoot(String configuredPath) {
        Path path = Path.of(configuredPath);
        if (path.isAbsolute() && Files.exists(path)) {
            return path;
        }

        if (Files.exists(path)) {
            return path;
        }

        Path cursor = Path.of("").toAbsolutePath();
        while (cursor != null) {
            Path candidate = cursor.resolve(configuredPath);
            if (Files.exists(candidate)) {
                return candidate;
            }
            cursor = cursor.getParent();
        }

        return path;
    }

    private String inferRegion(String source) {
        String root = source.contains("/") ? source.substring(0, source.indexOf('/')) : source;
        return switch (root.toLowerCase(Locale.ROOT)) {
            case "ca" -> "CA";
            case "uk" -> "UK";
            case "us" -> "US";
            default -> "GLOBAL";
        };
    }

    private String inferDocumentId(String source) {
        return switch (source) {
            case "uk/returns.md" -> "returns_policy_uk_v3";
            case "uk/shipping.md" -> "shipping_policy_uk_v2";
            case "us/returns.md" -> "returns_policy_us_v2";
            case "us/shipping.md" -> "shipping_policy_us_v1";
            case "ca/returns.md" -> "returns_policy_ca_v2";
            case "ca/shipping.md" -> "shipping_policy_ca_v2";
            case "catalog/headphones.md" -> "catalog_headphones_v1";
            case "catalog/speakers.md" -> "catalog_speakers_v1";
            default -> source.replace('/', '_').replace('.', '_');
        };
    }

    private String inferSourceType(String source) {
        String root = source.contains("/") ? source.substring(0, source.indexOf('/')) : source;
        return root.toLowerCase(Locale.ROOT);
    }
}
