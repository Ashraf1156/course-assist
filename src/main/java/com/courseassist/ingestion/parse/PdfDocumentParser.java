package com.courseassist.ingestion.parse;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Extracts text from PDF files with Apache PDFBox, one section per page.
 *
 * <p>A PDF has no real heading information in its text layer, so the first short line of each page
 * is used as the heading (slide decks and course notes usually put the title there). If no such line
 * exists, the heading is {@code "Page N"}. The page number is always stored.
 */
@Component
public class PdfDocumentParser implements CourseDocumentParser {

    private static final int MAX_HEADING_LENGTH = 90;

    @Override
    public List<ParsedSection> parse(byte[] content, String fileName) {
        List<ParsedSection> sections = new ArrayList<>();
        try (PDDocument document = Loader.loadPDF(content)) {
            PDFTextStripper stripper = new PDFTextStripper();
            for (int page = 1; page <= document.getNumberOfPages(); page++) {
                stripper.setStartPage(page);
                stripper.setEndPage(page);
                String pageText = stripper.getText(document);
                addPage(sections, page, pageText);
            }
        } catch (IOException ex) {
            throw new DocumentReadException("Could not read PDF '" + fileName + "': " + ex.getMessage(), ex);
        }
        return sections;
    }

    private static void addPage(List<ParsedSection> sections, int page, String pageText) {
        List<String> lines = pageText.lines().map(String::strip).filter(line -> !line.isEmpty()).toList();
        if (lines.isEmpty()) {
            return;
        }
        String first = lines.get(0);
        boolean firstIsHeading = looksLikeHeading(first);
        String heading = firstIsHeading ? first : "Page " + page;
        List<String> bodyLines = firstIsHeading ? lines.subList(1, lines.size()) : lines;
        String body = String.join("\n", bodyLines);
        if (!body.isBlank()) {
            sections.add(new ParsedSection(heading, page, body));
        }
    }

    /** A heading is short, does not end like a sentence, and is not just a number. */
    static boolean looksLikeHeading(String line) {
        if (line.length() > MAX_HEADING_LENGTH || line.length() < 3) {
            return false;
        }
        if (line.endsWith(".") || line.endsWith(",") || line.endsWith(";")) {
            return false;
        }
        return line.chars().anyMatch(Character::isLetter);
    }
}
