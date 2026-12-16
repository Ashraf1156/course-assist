package com.courseassist.retrieval;

/**
 * The six things a student can ask. The intent decides which sources are searched and how the
 * answer is written.
 */
public enum QueryIntent {

    /** "What is a token?" - explain a concept from the course materials. */
    CONCEPT_EXPLANATION,

    /** "In which lecture is attention explained?" - find the lecture where a topic is discussed. */
    FIND_LECTURE,

    /** "At what timestamp does the speaker define embeddings?" - locate an explanation by time. */
    LOCATE_TIMESTAMP,

    /** "Summarize transformers from the course." - summary built only from the uploaded material. */
    SUMMARIZE_TOPIC,

    /** "Compare supervised and unsupervised learning." - contrast concepts from different lectures. */
    COMPARE_CONCEPTS,

    /** "Which document covers the Azure AI Language service?" - find course documents. */
    FIND_DOCUMENTS
}
