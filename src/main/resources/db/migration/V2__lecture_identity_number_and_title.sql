-- V2: two transcript files can share a lecture number (the AI-901 export has two "7.1" files with
-- different titles). A lecture is therefore identified by its number AND its title.
ALTER TABLE lectures DROP CONSTRAINT uk_lectures_course_number;
ALTER TABLE lectures ADD CONSTRAINT uk_lectures_course_number_title UNIQUE (course_id, lecture_number, title);
