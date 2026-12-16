// Manage page: create a course, upload materials and list what is indexed. Plain JavaScript, no build step.
(function () {
    const api = (path) => `/api/courses${path}`;
    const el = (id) => document.getElementById(id);

    // ---------- theme (light / dark), shared with the chat page through localStorage ----------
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

    // The chat page uses the first course, so this page works on the same one.
    let courseId = null;

    async function loadCourses() {
        const courses = await readJson(await fetch(api("")));
        if (courses.length === 0) {
            el("course-summary").textContent = "No course yet. Create one below.";
            courseId = null;
        } else {
            courseId = courses[0].id;
            const course = courses[0];
            el("course-summary").textContent = course.code ? `${course.name} (${course.code})` : course.name;
        }
        await loadMaterials();
    }

    async function loadMaterials() {
        const list = el("document-list");
        list.innerHTML = "";
        if (!courseId) {
            return;
        }
        const documents = await readJson(await fetch(api(`/${courseId}/documents`)));
        if (documents.length === 0) {
            const empty = document.createElement("li");
            empty.textContent = "Nothing indexed yet.";
            list.appendChild(empty);
        }
        documents.forEach((doc) => {
            const item = document.createElement("li");
            const kind = doc.sourceType === "LECTURE_TRANSCRIPT" ? "transcript" : "document";
            const lecture = doc.lectureNumber ? ` · lecture ${doc.lectureNumber}` : "";
            item.textContent = `${doc.fileName} · ${kind}${lecture} · ${doc.chunkCount} chunks`;
            list.appendChild(item);
        });
    }

    // ---------- create course ----------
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
            await loadCourses();
        } catch (error) {
            show("course-message", error.message, true);
        }
    });

    // ---------- upload ----------
    el("upload-form").addEventListener("submit", async (event) => {
        event.preventDefault();
        if (!courseId) {
            show("upload-message", "Create a course first.", true);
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
            await loadMaterials();
        } catch (error) {
            show("upload-message", error.message, true);
        }
    });

    loadCourses().catch((error) => show("course-message", error.message, true));
})();
