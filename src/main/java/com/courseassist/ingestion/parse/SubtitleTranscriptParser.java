package com.courseassist.ingestion.parse;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses WebVTT (.vtt) and SubRip (.srt) subtitle files.
 *
 * <p>Both formats are blocks separated by blank lines. A block has an optional identifier or
 * sequence number, a timing line {@code start --> end}, and one or more lines of text.
 * Anything before the first timing line (the {@code WEBVTT} header, {@code NOTE} blocks, STYLE blocks)
 * is ignored. Inline markup such as {@code <c>}, {@code <v Speaker>} or word-level timestamps is removed.
 */
@Component
public class SubtitleTranscriptParser implements TranscriptParser {

    private static final Pattern TIMING_LINE =
            Pattern.compile("^\\s*(\\S+)\\s*-->\\s*(\\S+).*$");
    private static final Pattern MARKUP = Pattern.compile("<[^>]+>");

    @Override
    public List<TranscriptCue> parse(byte[] content) {
        String text = new String(content, StandardCharsets.UTF_8).replace("﻿", "");
        List<TranscriptCue> cues = new ArrayList<>();

        String[] lines = text.split("\\R", -1);
        int index = 0;
        while (index < lines.length) {
            Matcher timing = TIMING_LINE.matcher(lines[index]);
            if (!timing.matches()) {
                index++;
                continue;
            }
            Duration start = TimeCodes.parse(timing.group(1));
            Duration end = TimeCodes.parse(timing.group(2));

            StringBuilder cueText = new StringBuilder();
            index++;
            while (index < lines.length && !lines[index].isBlank()) {
                if (cueText.length() > 0) {
                    cueText.append(' ');
                }
                cueText.append(lines[index].strip());
                index++;
            }
            String cleaned = clean(cueText.toString());
            if (!cleaned.isEmpty()) {
                cues.add(new TranscriptCue(start, end, cleaned));
            }
        }
        return cues;
    }

    /** Removes markup and decodes the few HTML entities that appear in caption files. */
    static String clean(String raw) {
        return MARKUP.matcher(raw).replaceAll("")
                .replace("&nbsp;", " ")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&amp;", "&")
                .replaceAll("\\s+", " ")
                .strip();
    }
}
