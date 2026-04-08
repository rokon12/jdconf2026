package ca.bazlur.storeassistant.rag;

import java.util.List;

public interface RetrievalService {

    List<RetrievedDocument> retrieve(String query, String region);
}
