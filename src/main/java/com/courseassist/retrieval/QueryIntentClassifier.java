package com.courseassist.retrieval;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Decides which of the six {@link QueryIntent}s a question is, using ordered keyword rules.
 *
 * <p>Rules are deliberately simple and readable, so the behaviour can be explained and tested.
 * The order matters: the more specific rules (compare, timestamp) are checked before the general ones.
 * Anything that matches no rule is a {@link QueryIntent#CONCEPT_EXPLANATION}.
 */
@Component
public class QueryIntentClassifier {

    private static final List<String> COMPARE_WORDS =
            List.of("compare", "comparison", "difference", "differ from", " versus ", " vs ", " vs.");
    private static final List<String> TIMESTAMP_WORDS =
            List.of("timestamp", "what time", "which minute", "what minute", "at what point", "exact time", "where in the video");
    private static final List<String> LECTURE_WORDS =
            List.of("which lecture", "what lecture", "in which lecture", "lecture where", "which video", "what video");
    private static final List<String> DOCUMENT_WORDS =
            List.of("which document", "which file", "which material", "find the document", "find a document",
                    "documents about", "document on", "document about", "which pdf", "which slides");
    private static final List<String> SUMMARY_WORDS =
            List.of("summarize", "summarise", "summary", "overview of", "brief overview", "in short");
    private static final List<String> EXPLAINED_WORDS =
            List.of("explained", "explain", "discussed", "discuss", "taught", "covered", "cover", "mentioned", "talk about", "talks about");

    /** "compare A and B", "difference between A and B", "A vs B". */
    private static final Pattern COMPARE_PATTERN = Pattern.compile(
            "(?i)^(?:compare|what is the difference between|differences? between)\\s+(.+?)\\s+(?:and|vs\\.?|versus|with|to)\\s+(.+?)[?.!]*$");
    private static final Pattern VS_PATTERN = Pattern.compile(
            "(?i)^(.+?)\\s+(?:vs\\.?|versus)\\s+(.+?)[?.!]*$");

    public QueryIntent classify(String question) {
        String q = " " + question.toLowerCase(Locale.ROOT).strip() + " ";

        if (containsAny(q, COMPARE_WORDS)) {
            return QueryIntent.COMPARE_CONCEPTS;
        }
        if (containsAny(q, TIMESTAMP_WORDS)) {
            return QueryIntent.LOCATE_TIMESTAMP;
        }
        if (containsAny(q, LECTURE_WORDS) || (q.contains("where ") && containsAny(q, EXPLAINED_WORDS))) {
            return QueryIntent.FIND_LECTURE;
        }
        if (containsAny(q, DOCUMENT_WORDS)) {
            return QueryIntent.FIND_DOCUMENTS;
        }
        if (containsAny(q, SUMMARY_WORDS)) {
            return QueryIntent.SUMMARIZE_TOPIC;
        }
        return QueryIntent.CONCEPT_EXPLANATION;
    }

    /**
     * For comparison questions, returns the two terms to search for separately.
     * Example: "Compare supervised and unsupervised learning" gives {@code [supervised, unsupervised learning]}.
     */
    public Optional<List<String>> comparedTerms(String question) {
        String text = question.strip();
        Matcher matcher = COMPARE_PATTERN.matcher(text);
        if (!matcher.matches()) {
            matcher = VS_PATTERN.matcher(text);
        }
        if (!matcher.matches()) {
            return Optional.empty();
        }
        String first = matcher.group(1).strip();
        String second = matcher.group(2).strip();
        if (first.isEmpty() || second.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(List.of(first, second));
    }

    private static boolean containsAny(String text, List<String> words) {
        return words.stream().anyMatch(text::contains);
    }
}
