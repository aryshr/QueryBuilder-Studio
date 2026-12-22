(() => {
    const HISTORY_KEY = "querybuilder_history_v1";
    const THEME_KEY = "querybuilder_theme_v1";

    const el = {
        statusBadge: document.getElementById("statusBadge"),
        statusText: document.getElementById("statusText"),
        themeToggle: document.getElementById("themeToggle"),
        themeLabel: document.getElementById("themeLabel"),
        schemaList: document.getElementById("schemaList"),
        refreshSchemaBtn: document.getElementById("refreshSchemaBtn"),
        historyList: document.getElementById("historyList"),
        clearHistoryBtn: document.getElementById("clearHistoryBtn"),
        queryInput: document.getElementById("queryInput"),
        executeToggle: document.getElementById("executeToggle"),
        generateBtn: document.getElementById("generateBtn"),
        generateBtnSpinner: document.getElementById("generateBtnSpinner"),
        generateBtnText: document.getElementById("generateBtnText"),
        clearPromptBtn: document.getElementById("clearPromptBtn"),
        sampleChips: document.getElementById("sampleChips"),
        pipeSteps: Array.from(document.querySelectorAll(".pipe-step")),
        latencyBadge: document.getElementById("latencyBadge"),
        alertBanner: document.getElementById("alertBanner"),
        resultsArea: document.getElementById("resultsArea"),
        modeBadge: document.getElementById("modeBadge"),
        copySqlBtn: document.getElementById("copySqlBtn"),
        sqlOutput: document.getElementById("sqlOutput"),
        identifiedTables: document.getElementById("identifiedTables"),
        explanationText: document.getElementById("explanationText"),
        rowCountBadge: document.getElementById("rowCountBadge"),
        exportCsvBtn: document.getElementById("exportCsvBtn"),
        executionErrorBox: document.getElementById("executionErrorBox"),
        tableWrapper: document.getElementById("tableWrapper"),
        toast: document.getElementById("toast")
    };

    let lastResult = null;
    let cachedSchemas = [];
    let activeHighlightedTables = new Set();

    function init() {
        initTheme();
        bindEvents();
        loadStatus();
        loadSchemas();
        renderHistory();
    }

    function initTheme() {
        const saved = localStorage.getItem(THEME_KEY) || "dark";
        applyTheme(saved);
    }

    function applyTheme(theme) {
        document.documentElement.setAttribute("data-theme", theme);
        el.themeLabel.textContent = theme === "dark" ? "Light Mode" : "Dark Mode";
        localStorage.setItem(THEME_KEY, theme);
    }

    function bindEvents() {
        el.themeToggle.addEventListener("click", () => {
            const current = document.documentElement.getAttribute("data-theme");
            applyTheme(current === "dark" ? "light" : "dark");
        });

        el.refreshSchemaBtn.addEventListener("click", loadSchemas);

        el.generateBtn.addEventListener("click", () => runQuery());

        el.queryInput.addEventListener("keydown", (event) => {
            if ((event.ctrlKey || event.metaKey) && event.key === "Enter") {
                event.preventDefault();
                runQuery();
            }
        });

        el.clearPromptBtn.addEventListener("click", () => {
            el.queryInput.value = "";
            el.queryInput.focus();
        });

        el.sampleChips.addEventListener("click", (event) => {
            const chip = event.target.closest(".chip");
            if (!chip) return;
            el.queryInput.value = chip.dataset.query || "";
            runQuery();
        });

        el.copySqlBtn.addEventListener("click", copySql);
        el.exportCsvBtn.addEventListener("click", exportCsv);

        el.clearHistoryBtn.addEventListener("click", () => {
            localStorage.removeItem(HISTORY_KEY);
            renderHistory();
            showToast("Query history cleared");
        });
    }

    async function loadStatus() {
        try {
            const res = await fetch("/v1/query/status");
            if (!res.ok) throw new Error("Status unavailable");
            const data = await res.json();
            const liveAi = Boolean(data.liveOpenAiConfigured);
            el.statusBadge.className = liveAi ? "status-pill" : "status-pill offline-mode";
            el.statusText.textContent = liveAi
                ? `Live AI Ready (${data.tablesAvailable} tables)`
                : `Offline Fallback (${data.tablesAvailable} tables)`;
        } catch {
            el.statusBadge.className = "status-pill error";
            el.statusText.textContent = "Backend Disconnected";
        }
    }

    async function loadSchemas() {
        try {
            const res = await fetch("/v1/schema/tables");
            if (!res.ok) throw new Error("Failed to load schemas");
            cachedSchemas = await res.json();
            renderSchemas();
        } catch (err) {
            el.schemaList.innerHTML = `<div class="empty-state">${escapeHtml(err.message)}</div>`;
        }
    }

    function renderSchemas() {
        if (!cachedSchemas.length) {
            el.schemaList.innerHTML = '<div class="empty-state">No tables discovered.</div>';
            return;
        }

        el.schemaList.innerHTML = "";
        cachedSchemas.forEach((table, index) => {
            const isHighlighted = activeHighlightedTables.has(table.name.toLowerCase());
            const fkColumns = new Set((table.foreignKeys || []).map((fk) => fk.column.toLowerCase()));

            const card = document.createElement("div");
            card.className = `schema-card${isHighlighted ? " highlighted" : ""}`;

            const head = document.createElement("button");
            head.type = "button";
            head.className = "schema-card-head";
            head.innerHTML = `
                <span class="schema-name">${escapeHtml(table.name)}</span>
                <span class="schema-col-count">${table.columns.length} cols</span>
            `;

            const body = document.createElement("div");
            body.className = index === 0 || isHighlighted ? "schema-body" : "schema-body hidden";

            const colsHtml = table.columns.map((col) => {
                const isPk = table.primaryKey && table.primaryKey.toLowerCase() === col.name.toLowerCase();
                const isFk = fkColumns.has(col.name.toLowerCase());
                return `
                    <div class="col-row" title="${escapeHtml(col.description || "")}">
                        <span class="col-left">
                            <span>${escapeHtml(col.name)}</span>
                            ${isPk ? '<span class="badge-pk">PK</span>' : ""}
                            ${isFk ? '<span class="badge-fk">FK</span>' : ""}
                        </span>
                        <span class="col-type">${escapeHtml(col.type)}</span>
                    </div>
                `;
            }).join("");

            body.innerHTML = `
                <p class="schema-desc">${escapeHtml(table.description || "")}</p>
                ${colsHtml}
                <button type="button" class="preview-btn">Preview ${escapeHtml(table.name)} rows</button>
            `;

            head.addEventListener("click", () => body.classList.toggle("hidden"));
            body.querySelector(".preview-btn").addEventListener("click", () => {
                el.queryInput.value = `Show all ${table.name}`;
                runQuery();
            });

            card.append(head, body);
            el.schemaList.appendChild(card);
        });
    }

    async function runQuery() {
        const query = el.queryInput.value.trim();
        if (!query) {
            showAlert("Please enter a natural-language question first.");
            el.queryInput.focus();
            return;
        }

        hideAlert();
        setLoading(true);
        animatePipelineStart();
        const startedAt = performance.now();

        try {
            const res = await fetch("/v1/query/generate", {
                method: "POST",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({
                    query,
                    execute: el.executeToggle.checked
                })
            });

            const elapsed = Math.round(performance.now() - startedAt);
            const payload = await res.json();

            if (!res.ok) {
                markPipelineFailed();
                showAlert(`${payload.error || "Request Error"}: ${payload.message || "Unable to process query."}`);
                el.resultsArea.classList.add("hidden");
                return;
            }

            markPipelineComplete(elapsed, payload.executed || !el.executeToggle.checked);
            renderResult(query, payload);
            saveHistory(query, payload);
        } catch (err) {
            markPipelineFailed();
            showAlert(`Network error: ${err.message}`);
        } finally {
            setLoading(false);
        }
    }

    function renderResult(queryText, data) {
        lastResult = data;
        el.resultsArea.classList.remove("hidden");

        const isOpenAi = data.generationMode === "OPENAI";
        el.modeBadge.textContent = isOpenAi ? "OpenAI / LLM" : "Offline Fallback";
        el.modeBadge.className = `mode-badge ${isOpenAi ? "openai" : "offline"}`;

        el.sqlOutput.innerHTML = highlightSql(data.sqlQuery || "");
        el.explanationText.textContent = data.explanation || "";

        const tables = data.identifiedTables || [];
        activeHighlightedTables = new Set(tables.map((t) => t.toLowerCase()));
        renderSchemas();

        el.identifiedTables.innerHTML = tables.length
            ? tables.map((t) => `<span class="table-tag">${escapeHtml(t)}</span>`).join("")
            : '<span class="panel-hint">None</span>';

        el.rowCountBadge.textContent = `${data.rowCount} ${data.rowCount === 1 ? "row" : "rows"}`;

        if (data.executionError) {
            el.executionErrorBox.textContent = `Execution Error: ${data.executionError}`;
            el.executionErrorBox.classList.remove("hidden");
        } else {
            el.executionErrorBox.classList.add("hidden");
        }

        if (!el.executeToggle.checked) {
            el.exportCsvBtn.classList.add("hidden");
            el.tableWrapper.innerHTML = '<div class="empty-state">Execution skipped ("Execute Live" is turned off).</div>';
            return;
        }

        const columns = data.columns || [];
        const rows = data.rows || [];

        if (!columns.length || !rows.length) {
            el.exportCsvBtn.classList.add("hidden");
            el.tableWrapper.innerHTML = data.executed
                ? '<div class="empty-state">Query executed successfully, but matched 0 rows.</div>'
                : '<div class="empty-state">No result rows available.</div>';
            return;
        }

        el.exportCsvBtn.classList.remove("hidden");
        const headerHtml = columns.map((c) => `<th>${escapeHtml(c)}</th>`).join("");
        const bodyHtml = rows.map((row) => {
            const cells = columns.map((col) => {
                const val = row[col];
                if (val === null || val === undefined) {
                    return '<td class="null-cell">NULL</td>';
                }
                return `<td>${escapeHtml(String(val))}</td>`;
            }).join("");
            return `<tr>${cells}</tr>`;
        }).join("");

        el.tableWrapper.innerHTML = `
            <table>
                <thead><tr>${headerHtml}</tr></thead>
                <tbody>${bodyHtml}</tbody>
            </table>
        `;
    }

    function escapeHtmlText(str) {
        return str
            .replace(/&/g, "&amp;")
            .replace(/</g, "&lt;")
            .replace(/>/g, "&gt;");
    }

    function indexToAlphaToken(index) {
        let n = index;
        let out = "";
        do {
            out = String.fromCharCode(65 + (n % 26)) + out;
            n = Math.floor(n / 26) - 1;
        } while (n >= 0);
        return `@@SQLSTR_${out}@@`;
    }

    function highlightSql(sql) {
        const tokenMap = new Map();
        const tokenized = sql.replace(/'([^']*)'/g, (match) => {
            const token = indexToAlphaToken(tokenMap.size);
            tokenMap.set(token, `<span class="sql-str">${escapeHtmlText(match)}</span>`);
            return token;
        });

        let escaped = escapeHtmlText(tokenized);
        escaped = escaped.replace(
            /\b(SELECT|DISTINCT|FROM|WHERE|JOIN|INNER|LEFT|RIGHT|ON|GROUP BY|ORDER BY|HAVING|AS|AND|OR|NOT|IN|IS|NULL|LIMIT|DESC|ASC|WITH|CASE|WHEN|THEN|ELSE|END|INTERVAL|DAY)\b/gi,
            '<span class="sql-kw">$1</span>'
        );
        escaped = escaped.replace(
            /\b(COUNT|SUM|AVG|MIN|MAX|COALESCE|ROUND|LOWER|UPPER|DATEADD|NOW|CURRENT_TIMESTAMP|CURRENT_DATE)\b/gi,
            '<span class="sql-fn">$1</span>'
        );
        escaped = escaped.replace(/\b(\d+(\.\d+)?)\b/g, '<span class="sql-num">$1</span>');
        return escaped.replace(/@@SQLSTR_[A-Z]+@@/g, (token) => tokenMap.get(token) || "");
    }

    async function copySql() {
        if (!lastResult || !lastResult.sqlQuery) return;
        try {
            await navigator.clipboard.writeText(lastResult.sqlQuery);
            showToast("SQL copied to clipboard");
        } catch {
            showToast("Copy failed — select SQL manually");
        }
    }

    function exportCsv() {
        if (!lastResult || !lastResult.columns || !lastResult.rows) return;
        const { columns, rows } = lastResult;
        const csvEscape = (val) => {
            const str = val === null || val === undefined ? "" : String(val);
            return /[",\n]/.test(str) ? `"${str.replace(/"/g, '""')}"` : str;
        };
        const lines = [
            columns.map(csvEscape).join(","),
            ...rows.map((r) => columns.map((c) => csvEscape(r[c])).join(","))
        ];
        const blob = new Blob([lines.join("\n")], { type: "text/csv;charset=utf-8;" });
        const url = URL.createObjectURL(blob);
        const link = document.createElement("a");
        link.href = url;
        link.download = "query-results.csv";
        link.click();
        URL.revokeObjectURL(url);
        showToast("Exported query-results.csv");
    }

    function saveHistory(query, data) {
        const items = getHistory().filter((item) => item.query !== query);
        items.unshift({
            query,
            mode: data.generationMode,
            rowCount: data.rowCount,
            time: new Date().toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" })
        });
        localStorage.setItem(HISTORY_KEY, JSON.stringify(items.slice(0, 10)));
        renderHistory();
    }

    function getHistory() {
        try {
            return JSON.parse(localStorage.getItem(HISTORY_KEY) || "[]");
        } catch {
            return [];
        }
    }

    function renderHistory() {
        const items = getHistory();
        if (!items.length) {
            el.historyList.innerHTML = '<div class="empty-state">No queries run yet.</div>';
            return;
        }
        el.historyList.innerHTML = "";
        items.forEach((item) => {
            const btn = document.createElement("button");
            btn.type = "button";
            btn.className = "history-item";
            btn.innerHTML = `
                <div class="history-query">${escapeHtml(item.query)}</div>
                <div class="history-meta">
                    <span>${escapeHtml(item.mode || "")}</span>
                    <span>${item.rowCount} rows • ${escapeHtml(item.time || "")}</span>
                </div>
            `;
            btn.addEventListener("click", () => {
                el.queryInput.value = item.query;
                runQuery();
            });
            el.historyList.appendChild(btn);
        });
    }

    function setLoading(loading) {
        el.generateBtn.disabled = loading;
        el.generateBtnSpinner.classList.toggle("hidden", !loading);
        el.generateBtnText.textContent = loading ? "Running..." : "Generate & Run";
    }

    function animatePipelineStart() {
        el.latencyBadge.classList.add("hidden");
        el.pipeSteps.forEach((step, idx) => {
            step.classList.remove("done", "failed", "active");
            if (idx === 0) step.classList.add("active");
        });
    }

    function markPipelineComplete(ms, executedOk) {
        el.pipeSteps.forEach((step, idx) => {
            step.classList.remove("active", "failed");
            if (idx < 3 || executedOk) {
                step.classList.add("done");
            } else {
                step.classList.add("failed");
            }
        });
        el.latencyBadge.textContent = `${ms} ms`;
        el.latencyBadge.classList.remove("hidden");
    }

    function markPipelineFailed() {
        el.pipeSteps.forEach((step) => {
            step.classList.remove("active", "done");
            step.classList.add("failed");
        });
    }

    function showAlert(msg) {
        el.alertBanner.textContent = msg;
        el.alertBanner.classList.remove("hidden");
    }

    function hideAlert() {
        el.alertBanner.classList.add("hidden");
    }

    function showToast(msg) {
        el.toast.textContent = msg;
        el.toast.classList.remove("hidden");
        clearTimeout(showToast.timer);
        showToast.timer = setTimeout(() => el.toast.classList.add("hidden"), 2400);
    }

    function escapeHtml(str) {
        return str
            .replace(/&/g, "&amp;")
            .replace(/</g, "&lt;")
            .replace(/>/g, "&gt;")
            .replace(/"/g, "&quot;")
            .replace(/'/g, "&#39;");
    }

    init();
})();
