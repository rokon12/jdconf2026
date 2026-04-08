package ca.bazlur.storeassistant.rag;

import java.util.List;

public class NoopRetrievalService implements RetrievalService {

    @Override
    public List<RetrievedDocument> retrieve(String query, String region) {
        return List.of();
    }
}
