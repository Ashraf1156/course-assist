// CourseAssist AI front end: plain JavaScript that calls the REST API. No framework, no build step.
(function () {
    const api = (path) => `/api/courses${path}`;

    const el = (id) => document.getElementById(id);
    const thread = el("thread");
    const askForm = el("ask-form");
    const questionBox = el("question");
    const sendButton = askForm.querySelector("button");

    // The course the chat talks to: the first course the server returns.
    let courseId = null;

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
    async function readJson(response) {
        const body = await response.json().catch(() => ({}));
        if (!response.ok) {
            // ProblemDetail responses carry the message in "detail"
            throw new Error(body.detail || `Request failed (${response.status})`);
        }
        return body;
    }

    function element(tag, className, text) {
        const node = document.createElement(tag);
        if (className) node.className = className;
        if (text !== undefined) node.textContent = text;
        return node;
    }

    function showError(text) {
        const node = el("ask-message");
        node.textContent = text;
        node.classList.toggle("error", Boolean(text));
    }

    async function loadCourse() {
        const courses = await readJson(await fetch(api("")));
        courseId = courses.length > 0 ? courses[0].id : null;
        if (!courseId) {
            showError("No course has been created yet.");
        }
    }

    // ---------- chat thread ----------
    const INTENT_LABELS = {
        CONCEPT_EXPLANATION: "Concept explanation",
        FIND_LECTURE: "Finding a lecture",
        LOCATE_TIMESTAMP: "Locating a timestamp",
        SUMMARIZE_TOPIC: "Summary",
        COMPARE_CONCEPTS: "Comparison",
        FIND_DOCUMENTS: "Finding documents"
    };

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
    async function ask() {
        const question = questionBox.value.trim();
        if (!courseId) {
            showError("No course has been created yet.");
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
        showError("");
        sendButton.disabled = true;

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
            showError(error.message);
        } finally {
            sendButton.disabled = false;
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

    loadCourse().catch((error) => showError(error.message));
})();
