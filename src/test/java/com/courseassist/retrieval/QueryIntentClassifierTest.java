package com.courseassist.retrieval;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

/** Each of the six student queries must be routed to the right intent. */
class QueryIntentClassifierTest {

    private final QueryIntentClassifier classifier = new QueryIntentClassifier();

    @ParameterizedTest(name = "\"{0}\" -> {1}")
    @CsvSource(delimiter = '|', value = {
            "What is a token?|CONCEPT_EXPLANATION",
            "Explain from the course materials what a token is|CONCEPT_EXPLANATION",
            "In which lecture is attention explained?|FIND_LECTURE",
            "Where is multi-head attention explained?|FIND_LECTURE",
            "At what timestamp does the speaker define embeddings?|LOCATE_TIMESTAMP",
            "What time does the transformer diagram appear?|LOCATE_TIMESTAMP",
            "Summarize transformers from the course|SUMMARIZE_TOPIC",
            "Compare supervised and unsupervised learning|COMPARE_CONCEPTS",
            "What is the difference between a token and a word?|COMPARE_CONCEPTS",
            "Which document covers the Azure AI Language service?|FIND_DOCUMENTS",
            "Find the document about responsible AI|FIND_DOCUMENTS"
    })
    void routesQuestionToIntent(String question, QueryIntent expected) {
        assertThat(classifier.classify(question)).isEqualTo(expected);
    }

    @Test
    void comparisonExtractsBothSidesOfTheQuestion() {
        assertThat(classifier.comparedTerms("Compare supervised and unsupervised learning"))
                .hasValueSatisfying(terms -> assertThat(terms).containsExactly("supervised", "unsupervised learning"));
    }

    @Test
    void differenceQuestionExtractsBothTerms() {
        assertThat(classifier.comparedTerms("What is the difference between a token and a word?"))
                .hasValueSatisfying(terms -> assertThat(terms).containsExactly("a token", "a word"));
    }

    @Test
    void questionWithoutTwoTermsGivesNoComparison() {
        assertThat(classifier.comparedTerms("What is a token?")).isEmpty();
    }
}
