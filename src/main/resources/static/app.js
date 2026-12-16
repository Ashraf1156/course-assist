// CourseAssist AI front end: plain JavaScript that calls the REST API. No framework, no build step.
(function () {
    const api = (path) => `/api/courses${path}`;

    const el = (id) => document.getElementById(id);
    const courseSelect = el("course-select");

    // ---------- theme (light / dark) ----------
    const themeButton = el("theme-toggle");

    function applyTheme(theme) {
        document.documentElement.setAttribute("data-theme", theme);
        themeButton.textContent = theme === "dark" ? "Light mode" : "Dark mode";
    }

    function initialTheme() {
        const saved = localStorage.getItem("courseassist-theme");
        if (saved === "light" || saved === "dark") {
            return saved;
        }
        return window.matchMedia("(prefers-color-scheme: dark)").matches ? "dark" : "light";
    }

    themeButton.addEventListener("click", () => {
        const next = document.documentElement.getAttribute("data-theme") === "dark" ? "light" : "dark";
        localStorage.setItem("courseassist-theme", next);
        applyTheme(next);
    });
    applyTheme(initialTheme());

    // ---------- helpers ----------
    function show(id, text, isError) {
        const node = el(id);
        node.textContent = text;
        node.classList.toggle("error", Boolean(isError));
    }

    async function readJson(response) {
        const body = await response.json().catch(() => ({}));
        if (!response.ok) {
            // ProblemDetail responses carry the message in "detail"
            throw new Error(body.detail || `Request failed (${response.status})`);
        }
        return body;
    }

    function selectedCourse() {
        return courseSelect.value;
    }

    function text(node, value) {
        node.textContent = value;
        return node;
    }

    // ---------- courses ----------
    async function loadCourses(keepSelection) {
        const previous = keepSelection ? courseSelect.value : null;
        const courses = await readJson(await fetch(api("")));
        courseSelect.innerHTML = "";
        if (courses.length === 0) {
            const option = document.createElement("option");
            option.value = "";
            option.textContent = "No courses yet: create one below";
            courseSelect.appendChild(option);
        }
        courses.forEach((course) => {
            const option = document.createElement("option");
            option.value = course.id;
            option.textContent = course.code ? `${course.name} (${course.code})` : course.name;
            courseSelect.appendChild(option);
        });
        if (previous && courses.some((c) => c.id === previous)) {
            courseSelect.value = previous;
        }
        await loadCourseContent();
    }

    el("course-form").addEventListener("submit", async (event) => {
        event.preventDefault();
        try {
            const created = await readJson(await fetch(api(""), {
                method: "POST",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({
                    name: el("course-name").value,
                    code: el("course-code").value || null
                })
            }));
            show("course-message", `Course "${created.name}" created.`);
            event.target.reset();
            await loadCourses(false);
            courseSelect.value = created.id;
            await loadCourseContent();
        } catch (error) {
            show("course-message", error.message, true);
        }
    });

    courseSelect.addEventListener("change", loadCourseContent);

    // ---------- documents and lectures of the selected course ----------
    async function loadCourseContent() {
        const courseId = selectedCourse();
        el("document-list").innerHTML = "";
        el("lecture-list").innerHTML = "";
        if (!courseId) {
            return;
        }
        const documents = await readJson(await fetch(api(`/${courseId}/documents`)));
        documents.forEach((doc) => {
            const item = document.createElement("li");
            const lecture = doc.lectureNumber ? ` · lecture ${doc.lectureNumber}` : "";
            item.textContent = `${doc.fileName} · ${doc.sourceType.replace("_", " ").toLowerCase()}${lecture} · ${doc.chunkCount} chunks`;
            el("document-list").appendChild(item);
        });
        const lectures = await readJson(await fetch(api(`/${courseId}/lectures`)));
        lectures.forEach((lecture) => {
            const item = document.createElement("li");
            item.textContent = `${lecture.lectureNumber} · ${lecture.title}`;
            el("lecture-list").appendChild(item);
        });
    }

    // ---------- upload ----------
    el("upload-form").addEventListener("submit", async (event) => {
        event.preventDefault();
        const courseId = selectedCourse();
        if (!courseId) {
            show("upload-message", "Create or select a course first.", true);
            return;
        }
        const form = new FormData();
        form.append("file", el("file").files[0]);
        if (el("source-type").value) form.append("sourceType", el("source-type").value);
        if (el("lecture-number").value) form.append("lectureNumber", el("lecture-number").value);
        if (el("lecture-title").value) form.append("lectureTitle", el("lecture-title").value);

        show("upload-message", "Indexing… this can take a while for large files.");
        try {
            const result = await readJson(await fetch(api(`/${courseId}/documents`), { method: "POST", body: form }));
            show("upload-message", `Indexed "${result.fileName}": ${result.chunkCount} chunks.`);
            event.target.reset();
            await loadCourseContent();
        } catch (error) {
            show("upload-message", error.message, true);
        }
    });

    // ---------- ask ----------
    const INTENT_LABELS = {
        CONCEPT_EXPLANATION: "Concept explanation",
        FIND_LECTURE: "Finding a lecture",
        LOCATE_TIMESTAMP: "Locating a timestamp",
        SUMMARIZE_TOPIC: "Summary",
        COMPARE_CONCEPTS: "Comparison",
        FIND_DOCUMENTS: "Finding documents"
    };

    function sourceLine(source) {
        const parts = [];
        if (source.sourceType === "LECTURE_TRANSCRIPT") {
            parts.push("Transcript");
            if (source.lectureNumber) parts.push(`lecture ${source.lectureNumber}`);
            if (source.lectureTitle) parts.push(`"${source.lectureTitle}"`);
            if (source.timestamp) parts.push(`at ${source.timestamp}`);
            parts.push(`file ${source.transcriptFile}`);
        } else {
            parts.push(`Document ${source.documentName}`);
            if (source.sectionHeading) parts.push(`section "${source.sectionHeading}"`);
            if (source.pageNumber) parts.push(`page ${source.pageNumber}`);
        }
        return parts.join(" · ");
    }

    el("ask-form").addEventListener("submit", async (event) => {
        event.preventDefault();
        const courseId = selectedCourse();
        if (!courseId) {
            show("ask-message", "Select a course first.", true);
            return;
        }
        show("ask-message", "Thinking…");
        el("answer").hidden = true;
        try {
            const result = await readJson(await fetch(api(`/${courseId}/ask`), {
                method: "POST",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({ question: el("question").value })
            }));
            show("ask-message", "");
            text(el("answer-intent"), `Query type: ${INTENT_LABELS[result.intent] || result.intent}`);
            text(el("answer-text"), result.answer);
            const notice = el("answer-notice");
            notice.hidden = !result.notice;
            notice.textContent = result.notice || "";

            const list = el("answer-sources");
            list.innerHTML = "";
            if (result.sources.length === 0) {
                const empty = text(document.createElement("li"), "No sources.");
                empty.classList.add("muted");
                list.appendChild(empty);
            }
            result.sources.forEach((source) => {
                const item = document.createElement("li");
                item.appendChild(text(document.createElement("div"), sourceLine(source)));
                item.appendChild(text(Object.assign(document.createElement("p"), { className: "excerpt" }), source.excerpt));
                list.appendChild(item);
            });
            el("answer").hidden = false;
        } catch (error) {
            show("ask-message", error.message, true);
        }
    });

    loadCourses(false).catch((error) => show("course-message", error.message, true));
})();
