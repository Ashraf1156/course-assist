// CourseAssist AI chat: plain JavaScript that calls the REST API. No framework, no build step.
(function () {
    const api = (path) => `/api/courses${path}`;

    const el = (id) => document.getElementById(id);
    const thread = el("thread");
    const askForm = el("ask-form");
    const questionBox = el("question");
    const sendButton = askForm.querySelector(".send");

    // The course the chat talks to: the first course the server returns.
    let courseId = null;

    // ---------- helpers ----------
    function element(tag, className, text) {
        const node = document.createElement(tag);
        if (className) node.className = className;
        if (text !== undefined) node.textContent = text;
        return node;
    }

    async function readJson(response) {
        const body = await response.json().catch(() => ({}));
        if (!response.ok) {
            // ProblemDetail responses carry the message in "detail"
            throw new Error(body.detail || `Request failed (${response.status})`);
        }
        return body;
    }

    function showStatus(text, isError) {
        const node = el("ask-message");
        node.textContent = text;
        node.classList.toggle("error", Boolean(isError));
    }

    function scrollToEnd() {
        thread.scrollTop = thread.scrollHeight;
    }

    function removeEmptyState() {
        const empty = el("empty-state");
        if (empty && empty.parentNode === thread) {
            empty.remove();
        }
    }

    // ---------- course ----------
    async function loadCourse() {
        const courses = await readJson(await fetch(api("")));
        if (courses.length === 0) {
            showStatus("No course has been created yet.", true);
            return;
        }
        courseId = courses[0].id;
        el("course-name").textContent = courses[0].code
            ? `${courses[0].name} (${courses[0].code})`
            : courses[0].name;
    }

    // ---------- messages ----------
    function addUserMessage(question) {
        removeEmptyState();
        const row = element("div", "message-row user");
        row.appendChild(element("div", "bubble", question));
        thread.appendChild(row);
        scrollToEnd();
    }

    function addPendingMessage() {
        const row = element("div", "message-row assistant");
        const bubble = element("div", "bubble");
        const dots = element("div", "thinking");
        dots.setAttribute("aria-label", "Searching the course materials");
        dots.append(element("span"), element("span"), element("span"));
        bubble.appendChild(dots);
        row.appendChild(bubble);
        thread.appendChild(row);
        scrollToEnd();
        return row;
    }

    function sourceLine(source) {
        const parts = [];
        if (source.sourceType === "LECTURE_TRANSCRIPT") {
            if (source.lectureNumber) parts.push(`Lecture ${source.lectureNumber}`);
            if (source.lectureTitle) parts.push(`"${source.lectureTitle}"`);
            if (source.timestamp) parts.push(`at ${source.timestamp}`);
            if (parts.length === 0) parts.push(source.transcriptFile);
        } else {
            parts.push(source.documentName);
            if (source.sectionHeading) parts.push(`section "${source.sectionHeading}"`);
            if (source.pageNumber) parts.push(`page ${source.pageNumber}`);
        }
        return parts.join(" · ");
    }

    // The model marks sources in its text as [S1], [S2, S3]. The Sources list below shows them, so the
    // markers are removed from the answer shown to students.
    function cleanAnswer(text) {
        return text
            .replace(/\s*\[S\d+(?:\s*,\s*S\d+)*\]/g, "")
            .replace(/\s+([.,;:!?])/g, "$1")
            .trim();
    }

    function renderAnswer(bubble, result) {
        bubble.textContent = "";
        bubble.appendChild(element("div", "answer", cleanAnswer(result.answer)));
        if (result.notice) {
            bubble.appendChild(element("p", "notice", result.notice));
        }

        if (result.sources.length === 0) {
            bubble.appendChild(element("p", "muted", "No sources were found in the course materials."));
            return;
        }

        const details = element("details", "sources");
        details.appendChild(element("summary", null, `Sources (${result.sources.length})`));
        const list = element("ol");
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
    async function ask(question) {
        question = question.trim();
        if (!courseId) {
            showStatus("No course has been created yet.", true);
            return;
        }
        if (!question) {
            return;
        }

        addUserMessage(question);
        questionBox.value = "";
        resizeBox();
        showStatus("");
        sendButton.disabled = true;
        const pending = addPendingMessage();

        try {
            const result = await readJson(await fetch(api(`/${courseId}/ask`), {
                method: "POST",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({ question })
            }));
            renderAnswer(pending.querySelector(".bubble"), result);
        } catch (error) {
            pending.remove();
            showStatus(error.message, true);
        } finally {
            sendButton.disabled = false;
            scrollToEnd();
            questionBox.focus();
        }
    }

    askForm.addEventListener("submit", (event) => {
        event.preventDefault();
        ask(questionBox.value);
    });

    // Enter sends the question; Shift+Enter adds a new line.
    questionBox.addEventListener("keydown", (event) => {
        if (event.key === "Enter" && !event.shiftKey && !event.isComposing) {
            event.preventDefault();
            ask(questionBox.value);
        }
    });

    // Suggested questions fill the chat and are sent straight away.
    thread.addEventListener("click", (event) => {
        const chip = event.target.closest(".chip");
        if (chip) {
            ask(chip.textContent);
        }
    });

    function resizeBox() {
        questionBox.style.height = "auto";
        questionBox.style.height = `${Math.min(questionBox.scrollHeight, 180)}px`;
    }
    questionBox.addEventListener("input", resizeBox);

    loadCourse().catch((error) => showStatus(error.message, true));
})();
