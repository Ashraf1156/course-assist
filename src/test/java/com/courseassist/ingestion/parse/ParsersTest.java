package com.courseassist.ingestion.parse;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests for every parser. Sample files are built in memory, so the repository stays free of binaries.
 */
class ParsersTest {

    // ---------- time codes ----------

    @Test
    void parsesWebVttShortTimeCode() {
        assertThat(TimeCodes.parse("00:02.730")).isEqualTo(Duration.ofMillis(2730));
    }

    @Test
    void parsesSrtTimeCodeWithHoursAndComma() {
        assertThat(TimeCodes.parse("01:02:03,500")).isEqualTo(Duration.ofSeconds(3723).plusMillis(500));
    }

    @Test
    void padsShortMillisecondsCorrectly() {
        assertThat(TimeCodes.parse("00:00.7")).isEqualTo(Duration.ofMillis(700));
    }

    @Test
    void formatsMinutesAndHours() {
        assertThat(TimeCodes.format(Duration.ofSeconds(135))).isEqualTo("02:15");
        assertThat(TimeCodes.format(Duration.ofSeconds(3725))).isEqualTo("1:02:05");
    }

    @Test
    void rejectsTextThatIsNotATimeCode() {
        assertThatThrownBy(() -> TimeCodes.parse("yesterday"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // ---------- VTT / SRT ----------

    @Test
    void readsVttCuesAndSkipsHeaderAndNotes() {
        String vtt = """
                WEBVTT

                NOTE this block is a comment and must be ignored

                1
                00:00.810 --> 00:02.730
                Artificial intelligence, machine learning

                2
                00:02.730 --> 00:03.660
                <c>generative AI.</c>
                """;

        List<TranscriptCue> cues = new SubtitleTranscriptParser().parse(vtt.getBytes(StandardCharsets.UTF_8));

        assertThat(cues).hasSize(2);
        assertThat(cues.get(0).start()).isEqualTo(Duration.ofMillis(810));
        assertThat(cues.get(0).end()).isEqualTo(Duration.ofMillis(2730));
        assertThat(cues.get(0).text()).isEqualTo("Artificial intelligence, machine learning");
        assertThat(cues.get(1).text()).isEqualTo("generative AI.");
    }

    @Test
    void readsSrtCuesWithMultilineText() {
        String srt = """
                1
                00:00:01,000 --> 00:00:03,500
                Machine learning uses data
                to find patterns.

                2
                00:01:10,000 --> 00:01:12,000
                Deep &amp; wide models.
                """;

        List<TranscriptCue> cues = new SubtitleTranscriptParser().parse(srt.getBytes(StandardCharsets.UTF_8));

        assertThat(cues).hasSize(2);
        assertThat(cues.get(0).text()).isEqualTo("Machine learning uses data to find patterns.");
        assertThat(cues.get(1).start()).isEqualTo(Duration.ofSeconds(70));
        assertThat(cues.get(1).text()).isEqualTo("Deep & wide models.");
    }

    // ---------- TXT / MD transcripts ----------

    @Test
    void plainTranscriptBecomesUntimedParagraphs() {
        String text = "First paragraph line one\nline two.\n\n# Heading\nSecond paragraph.";

        List<TranscriptCue> cues = new PlainTextTranscriptParser().parse(text.getBytes(StandardCharsets.UTF_8));

        assertThat(cues).hasSize(3);
        assertThat(cues.get(0).isTimed()).isFalse();
        assertThat(cues.get(0).text()).isEqualTo("First paragraph line one line two.");
        assertThat(cues.get(1).text()).isEqualTo("Heading");
    }

    // ---------- Markdown / TXT documents ----------

    @Test
    void markdownHeadingsStartNewSections() {
        String md = "# Neural networks\nA model with layers.\n\n## Training\nWeights are updated.\n";

        List<ParsedSection> sections = new PlainTextDocumentParser()
                .parse(md.getBytes(StandardCharsets.UTF_8), "notes.md");

        assertThat(sections).hasSize(2);
        assertThat(sections.get(0).heading()).isEqualTo("Neural networks");
        assertThat(sections.get(0).text()).isEqualTo("A model with layers.");
        assertThat(sections.get(1).heading()).isEqualTo("Training");
    }

    @Test
    void plainTextDocumentHasNoHeading() {
        List<ParsedSection> sections = new PlainTextDocumentParser()
                .parse("Just some notes.".getBytes(StandardCharsets.UTF_8), "notes.txt");

        assertThat(sections).hasSize(1);
        assertThat(sections.get(0).heading()).isNull();
    }

    // ---------- PDF ----------

    @Test
    void pdfPagesBecomeSectionsWithPageNumbersAndTitles() throws IOException {
        byte[] pdf = buildPdf("Introduction to AI", "Artificial intelligence is broad.",
                "Machine learning learns from data.");

        List<ParsedSection> sections = new PdfDocumentParser().parse(pdf, "deck.pdf");

        assertThat(sections).hasSize(1);
        assertThat(sections.get(0).pageNumber()).isEqualTo(1);
        assertThat(sections.get(0).heading()).isEqualTo("Introduction to AI");
        assertThat(sections.get(0).text()).contains("Machine learning learns from data.");
    }

    @Test
    void pdfPageWithoutShortTitleGetsPageLabel() throws IOException {
        byte[] pdf = buildPdf("This first line is a full sentence that ends with a full stop.");

        List<ParsedSection> sections = new PdfDocumentParser().parse(pdf, "notes.pdf");

        assertThat(sections.get(0).heading()).isEqualTo("Page 1");
    }

    @Test
    void corruptPdfIsReportedAsReadError() {
        assertThatThrownBy(() -> new PdfDocumentParser().parse("not a pdf".getBytes(StandardCharsets.UTF_8), "bad.pdf"))
                .isInstanceOf(DocumentReadException.class);
    }

    // ---------- DOCX ----------

    @Test
    void docxHeadingStylesBecomeSectionHeadings() throws IOException {
        byte[] docx = buildDocx();

        List<ParsedSection> sections = new DocxDocumentParser().parse(docx, "course.docx");

        assertThat(sections).hasSize(2);
        assertThat(sections.get(0).heading()).isEqualTo("Neural networks");
        assertThat(sections.get(0).text()).isEqualTo("A neural network is made of layers.");
        assertThat(sections.get(1).heading()).isEqualTo("Computer vision");
    }

    // ---------- helpers ----------

    private static byte[] buildPdf(String... lines) throws IOException {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            document.addPage(page);
            try (PDPageContentStream stream = new PDPageContentStream(document, page)) {
                stream.beginText();
                stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                stream.newLineAtOffset(50, 700);
                for (String line : lines) {
                    stream.showText(line);
                    stream.newLineAtOffset(0, -18);
                }
                stream.endText();
            }
            document.save(out);
            return out.toByteArray();
        }
    }

    private static byte[] buildDocx() throws IOException {
        try (XWPFDocument document = new XWPFDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            XWPFParagraph heading = document.createParagraph();
            heading.setStyle("Heading1");
            heading.createRun().setText("Neural networks");
            document.createParagraph().createRun().setText("A neural network is made of layers.");

            XWPFParagraph second = document.createParagraph();
            second.setStyle("Heading2");
            second.createRun().setText("Computer vision");
            document.createParagraph().createRun().setText("Convolution finds edges in images.");
            document.write(out);
            return out.toByteArray();
        }
    }
}
