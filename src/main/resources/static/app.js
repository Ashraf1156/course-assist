// CourseAssist AI front end: plain JavaScript that calls the REST API. No framework, no build step.
(function () {
    const api = (path) => `/api/courses${path}`;

    const el = (id) => document.getElementById(id);
    const courseSelect = el("course-select");
    const thread = el("thread");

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

    function element(tag, className, text) {
        const node = document.createElement(tag);
        if (className) node.className = className;
        if (text !== undefined) node.textContent = text;
        return node;
    }

    // ---------- courses ----------
    async function loadCourses(keepSelection) {
        const previous = keepSelection ? courseSelect.value : null;
        const courses = await readJson(await fetch(api("")));
        courseSelect.innerHTML = "";
        if (courses.length === 0) {
            courseSelect.appendChild(element("option", null, "No courses yet: create one below"));
            courseSelect.lastChild.value = "";
        }
        courses.forEach((course) => {
            const option = element("option", null, course.code ? `${course.name} (${course.code})` : course.name);
            option.value = course.id;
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

    courseSelect.addEventListener("change", () => {
        clearThread();
        loadCourseContent();
    });

    // ---------- materials of the selected course ----------
    async function loadCourseContent() {
        const courseId = selectedCourse();
        el("document-list").innerHTML = "";
        if (!courseId) {
            return;
        }
        const documents = await readJson(await fetch(api(`/${courseId}/documents`)));
        documents.forEach((doc) => {
            const lecture = doc.lectureNumber ? ` · lecture ${doc.lectureNumber}` : "";
            const label = `${doc.fileName}${lecture}`;
            el("document-list").appendChild(element("li", null, label));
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

    // ---------- chat thread ----------
    const INTENT_LABELS = {
        CONCEPT_EXPLANATION: "Concept explanation",
        FIND_LECTURE: "Finding a lecture",
        LOCATE_TIMESTAMP: "Locating a timestamp",
        SUMMARIZE_TOPIC: "Summary",
        COMPARE_CONCEPTS: "Comparison",
        FIND_DOCUMENTS: "Finding documents"
    };

    function clearThread() {
        thread.innerHTML = "";
        thread.appendChild(el("empty-state"));
    }

    function scrollToEnd() {
        thread.scrollTop = thread.scrollHeight;
    }

    function addMessage(role, build) {
        const empty = el("empty-state");
        if (empty && empty.parentNode === thread) {
            thread.removeChild(empty);
        }
        const row = element("div", `message-row ${role}`);
        const bubble = element("div", "bubble");
        build(bubble);
        row.appendChild(bubble);
        thread.appendChild(row);
        scrollToEnd();
        return row;
    }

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

    function renderAnswer(bubble, result) {
        bubble.appendChild(element("p", "intent", `Query type: ${INTENT_LABELS[result.intent] || result.intent}`));
        bubble.appendChild(element("div", null, result.answer));
        if (result.notice) {
            bubble.appendChild(element("p", "notice", result.notice));
        }

        const details = element("details", "sources");
        details.open = result.sources.length > 0;
        details.appendChild(element("summary", null, `Sources (${result.sources.length})`));
        const list = element("ol");
        if (result.sources.length === 0) {
            list.appendChild(element("li", "muted", "No sources."));
        }
        result.sources.forEach((source) => {
            const item = element("li");
            item.appendChild(element("div", "source-line", sourceLine(source)));
            item.appendChild(element("p", "excerpt", source.excerpt));
            list.appendChild(item);
        });
        details.appendChild(list);
        bubble.appendChild(details);
    }

    // ---------- ask ----------
    const askForm = el("ask-form");
    const questionBox = el("question");

    async function ask() {
        const courseId = selectedCourse();
        const question = questionBox.value.trim();
        if (!courseId) {
            show("ask-message", "Select a course first.", true);
            return;
        }
        if (!question) {
            return;
        }

        addMessage("user", (bubble) => bubble.textContent = question);
        questionBox.value = "";
        questionBox.style.height = "";
        const pending = addMessage("assistant", (bubble) => {
            bubble.appendChild(element("p", "thinking", "Searching the course materials…"));
        });
        show("ask-message", "");
        askForm.querySelector("button").disabled = true;

        try {
            const result = await readJson(await fetch(api(`/${courseId}/ask`), {
                method: "POST",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({ question })
            }));
            const bubble = pending.querySelector(".bubble");
            bubble.innerHTML = "";
            renderAnswer(bubble, result);
        } catch (error) {
            pending.remove();
            show("ask-message", error.message, true);
        } finally {
            askForm.querySelector("button").disabled = false;
            scrollToEnd();
        }
    }

    askForm.addEventListener("submit", (event) => {
        event.preventDefault();
        ask();
    });

    // Enter sends the question; Shift+Enter adds a new line.
    questionBox.addEventListener("keydown", (event) => {
        if (event.key === "Enter" && !event.shiftKey && !event.isComposing) {
            event.preventDefault();
            ask();
        }
    });

    questionBox.addEventListener("input", () => {
        questionBox.style.height = "auto";
        questionBox.style.height = `${Math.min(questionBox.scrollHeight, 160)}px`;
    });

    loadCourses(false).catch((error) => show("course-message", error.message, true));
})();
