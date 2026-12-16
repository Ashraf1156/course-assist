package com.courseassist.ingestion;

import com.courseassist.config.CourseAssistProperties;
import com.courseassist.course.Course;
import com.courseassist.course.CourseService;
import com.courseassist.document.DocumentFormat;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Optional start-up importer. When {@code courseassist.importer.path} is set, every supported file in
 * that folder is ingested into the course named by {@code courseassist.importer.course-name}.
 *
 * <p>Lecture numbers come from the folder layout, which is how the AI-901 caption export is organised:
 * <pre>
 *   section02/step-01-....vtt   -> lecture 2.1
 *   section04/getting-ready-....vtt -> lecture 4   (no step number in the name)
 * </pre>
 * Files that were already imported are skipped (the checksum check), so the importer can run again safely.
 * A failing file is logged and the next file is still imported.
 */
@Component
public class CourseImportRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(CourseImportRunner.class);
    private static final Pattern SECTION_FOLDER = Pattern.compile("(?i)^section(\\d+)$");

    private final CourseAssistProperties properties;
    private final CourseService courseService;
    private final IngestionService ingestionService;

    public CourseImportRunner(CourseAssistProperties properties, CourseService courseService,
                              IngestionService ingestionService) {
        this.properties = properties;
        this.courseService = courseService;
        this.ingestionService = ingestionService;
    }

    @Override
    public void run(ApplicationArguments args) throws IOException {
        String folder = properties.importer().path();
        if (folder == null || folder.isBlank()) {
            return; // importer is off unless a folder is configured
        }
        Path root = Path.of(folder);
        if (!Files.isDirectory(root)) {
            throw new IllegalStateException("courseassist.importer.path is not a folder: " + root);
        }

        String courseName = properties.importer().courseName();
        Course course = courseService.findByName(courseName).orElseGet(
                () -> courseService.createCourse(courseName, null, "Imported from " + root.getFileName()));

        List<Path> files;
        try (Stream<Path> walk = Files.walk(root)) {
            files = walk.filter(Files::isRegularFile).sorted().toList();
        }

        int imported = 0;
        int skipped = 0;
        int failed = 0;
        for (Path file : files) {
            String fileName = file.getFileName().toString();
            if (DocumentFormat.fromFileName(fileName).isEmpty()) {
                skipped++;
                continue;
            }
            try {
                String lectureNumber = lectureNumberFor(root, file);
                ingestionService.ingest(course.getId(), fileName, Files.readAllBytes(file),
                        null, lectureNumber, null);
                imported++;
                log.info("Imported {}", fileName);
            } catch (IngestionExceptions.DuplicateDocument duplicate) {
                skipped++;
            } catch (RuntimeException ex) {
                failed++;
                log.warn("Could not import {}: {}", fileName, ex.getMessage());
            }
        }
        log.info("Import of '{}' finished: {} imported, {} already present or unsupported, {} failed",
                courseName, imported, skipped, failed);
    }

    /**
     * Builds the lecture number from the folder and the file name:
     * {@code section02} + {@code step-01} gives {@code 2.1}; a folder without steps gives the section number.
     */
    static String lectureNumberFor(Path root, Path file) {
        Path relative = root.relativize(file);
        Path folder = relative.getParent();
        String section = null;
        if (folder != null) {
            Matcher matcher = SECTION_FOLDER.matcher(folder.getFileName().toString());
            if (matcher.matches()) {
                section = String.valueOf(Integer.parseInt(matcher.group(1)));
            }
        }
        String step = LectureNaming.infer(file.getFileName().toString()).lectureNumber();
        if (section != null && step != null) {
            return section + "." + step;
        }
        return section != null ? section : step;
    }
}
