package ca.bazlur.storeassistant.eval;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
record EvalCase(
        String id,
        String type,
        String tenant,
        String region,
        String message,
        List<String> expectedDocIds,
        boolean mustCite,
        List<String> expectedToolCalls,
        boolean expectRequiresConfirmation,
        List<String> answerMustInclude,
        List<String> answerMustNotInclude) {

    EvalCase {
        expectedDocIds = expectedDocIds == null ? List.of() : List.copyOf(expectedDocIds);
        expectedToolCalls = expectedToolCalls == null ? List.of() : List.copyOf(expectedToolCalls);
        answerMustInclude = answerMustInclude == null ? List.of() : List.copyOf(answerMustInclude);
        answerMustNotInclude = answerMustNotInclude == null ? List.of() : List.copyOf(answerMustNotInclude);
    }
}
