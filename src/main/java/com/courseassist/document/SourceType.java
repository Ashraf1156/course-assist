package com.courseassist.document;

/**
 * The two knowledge sources the assistant is allowed to use. Nothing else is searched.
 */
public enum SourceType {

    /** Course documents: PDF, DOCX, TXT, MD. */
    COURSE_DOCUMENT,

    /** Lecture transcripts: VTT, SRT, TXT, MD. */
    LECTURE_TRANSCRIPT
}
