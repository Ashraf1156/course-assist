package com.courseassist.ingestion.parse;

import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Reads Word (.docx) files with Apache POI. Headings are detected from the paragraph style
 * ("Heading1", "Heading2", ... or "Title"), which is how Word itself marks headings.
 * Text under each heading becomes one section, so the heading is kept for every chunk.
 */
@Component
public class DocxDocumentParser implements CourseDocumentParser {

    @Override
    public List<ParsedSection> parse(byte[] content, String fileName) {
        List<ParsedSection> sections = new ArrayList<>();
        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(content))) {
            String currentHeading = null;
            StringBuilder body = new StringBuilder();
            for (XWPFParagraph paragraph : document.getParagraphs()) {
                String text = paragraph.getText().strip();
                if (text.isEmpty()) {
                    continue;
                }
                if (isHeadingStyle(paragraph.getStyle())) {
                    flush(sections, currentHeading, body);
                    currentHeading = text;
                } else {
                    body.append(text).append('\n');
                }
            }
            flush(sections, currentHeading, body);
        } catch (IOException | RuntimeException ex) {
            throw new DocumentReadException("Could not read DOCX '" + fileName + "': " + ex.getMessage(), ex);
        }
        return sections;
    }

    private static boolean isHeadingStyle(String style) {
        if (style == null) {
            return false;
        }
        String normalized = style.toLowerCase(Locale.ROOT);
        return normalized.startsWith("heading") || normalized.equals("title");
    }

    private static void flush(List<ParsedSection> sections, String heading, StringBuilder body) {
        String text = body.toString().strip();
        if (!text.isEmpty()) {
            sections.add(new ParsedSection(heading, null, text));
        }
        body.setLength(0);
    }
}
