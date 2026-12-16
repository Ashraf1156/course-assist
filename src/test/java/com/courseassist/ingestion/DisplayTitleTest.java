package com.courseassist.ingestion;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class DisplayTitleTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "exploring microsoft foundry demo 3000023010 | Exploring Microsoft Foundry Demo",
            "what is attention | What Is Attention",
            "what are ai agents | What Are AI Agents",
            "tokens and the rlhf process | Tokens and the RLHF Process",
            "What is responsible ai | What Is Responsible AI"
    })
    void titlesReadAsTitlesForStudents(String stored, String expected) {
        assertThat(LectureNaming.displayTitle(stored)).isEqualTo(expected);
    }

    @Test
    void missingTitleStaysMissing() {
        assertThat(LectureNaming.displayTitle(null)).isNull();
        assertThat(LectureNaming.displayTitle("  ")).isEqualTo("  ");
    }

    @Test
    void storedTitleIsNotChangedByDisplayFormatting() {
        LectureNaming.Inferred inferred = LectureNaming.infer("step-01-what-is-attention.vtt");

        assertThat(inferred.title()).isEqualTo("What is attention");
    }
}
