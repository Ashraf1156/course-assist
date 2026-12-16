package com.courseassist.ingestion.parse;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses plain-text (.txt) and Markdown (.md) transcripts. These files have no timestamps, so each
 * paragraph (text separated by a blank line) becomes an untimed cue. Markdown heading markers are removed.
 */
@Component
public class PlainTextTranscriptParser implements TranscriptParser {

    private static final Pattern MARKDOWN_HEADING = Pattern.compile("^#{1,6}\\s+(.+?)\\s*#*\\s*$");

    @Override
    public List<TranscriptCue> parse(byte[] content) {
        String text = new String(content, StandardCharsets.UTF_8).replace("﻿", "");
        List<TranscriptCue> cues = new ArrayList<>();
        StringBuilder paragraph = new StringBuilder();
        for (String line : text.split("\\R", -1)) {
            String stripped = line.strip();
            Matcher heading = MARKDOWN_HEADING.matcher(stripped);
            if (stripped.isEmpty()) {
                addParagraph(cues, paragraph);
            } else if (heading.matches()) {
                // a heading ends the paragraph above it and is a cue of its own
                addParagraph(cues, paragraph);
                cues.add(new TranscriptCue(null, null, heading.group(1).strip()));
            } else {
                if (paragraph.length() > 0) {
                    paragraph.append(' ');
                }
                paragraph.append(stripped);
            }
        }
        addParagraph(cues, paragraph);
        return cues;
    }

    private static void addParagraph(List<TranscriptCue> cues, StringBuilder paragraph) {
        String value = paragraph.toString().strip();
        if (!value.isEmpty()) {
            cues.add(new TranscriptCue(null, null, value));
        }
        paragraph.setLength(0);
    }
}
