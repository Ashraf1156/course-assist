package com.courseassist.ingestion.parse;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads plain text (.txt) and Markdown (.md) course documents.
 *
 * <p>Markdown headings ({@code #}, {@code ##} ...) start a new section. Plain text has no headings,
 * so it becomes one section without a heading.
 */
@Component
public class PlainTextDocumentParser implements CourseDocumentParser {

    private static final Pattern MARKDOWN_HEADING = Pattern.compile("^#{1,6}\\s+(.+?)\\s*#*\\s*$");

    @Override
    public List<ParsedSection> parse(byte[] content, String fileName) {
        String text = new String(content, StandardCharsets.UTF_8).replace("﻿", "");
        boolean markdown = fileName != null && fileName.toLowerCase(Locale.ROOT).endsWith(".md");
        List<ParsedSection> sections = new ArrayList<>();

        String heading = null;
        StringBuilder body = new StringBuilder();
        for (String line : text.split("\\R")) {
            Matcher headingMatch = MARKDOWN_HEADING.matcher(line.strip());
            if (markdown && headingMatch.matches()) {
                addSection(sections, heading, body);
                heading = headingMatch.group(1).strip();
            } else {
                body.append(line).append('\n');
            }
        }
        addSection(sections, heading, body);
        return sections;
    }

    private static void addSection(List<ParsedSection> sections, String heading, StringBuilder body) {
        String text = body.toString().strip();
        if (!text.isEmpty()) {
            sections.add(new ParsedSection(heading, null, text));
        }
        body.setLength(0);
    }
}
