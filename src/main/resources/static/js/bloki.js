
(() => {
    "use strict";

    const EVENT_ID = Number(document.body.dataset.wydarzenieId);

    const STATUSES = [
        { id: "DO_ZROBIENIA", label: "Do zrobienia" },
        { id: "W_TRAKCIE", label: "W trakcie" },
        { id: "DO_SPRAWDZENIA", label: "Do sprawdzenia" },
        { id: "SKONCZONE", label: "Skończone" }
    ];

    const PRIORYTETY = {
        NISKI: "Niski",
        NORMALNY: "Normalny",
        WYSOKI: "Wysoki",
        KRYTYCZNY: "Krytyczny"
    };

    const SLOT_MINUTES = 30;
    const SLOT_HEIGHT = 32;
    const SLOTS_PER_DAY = 48;

    let bloki = [];
    let editingId = null;
    let selectedUser = null;
    let searchTimer = null;

    let view = "board";
    let dragId = null;
    let calendarWeekStart = getMonday(new Date());

    /* =====================================================
       INICJALIZACJA
    ===================================================== */

    document.addEventListener("DOMContentLoaded", () => {
        if (!EVENT_ID) {
            showAlert("Brak ID wydarzenia na stronie.", true);
            return;
        }

        document.getElementById("btn-new-blok")
            ?.addEventListener("click", () => openModal(null));

        document.getElementById("btn-view-board")
            ?.addEventListener("click", () => setView("board"));

        document.getElementById("btn-view-list")
            ?.addEventListener("click", () => setView("list"));

        document.getElementById("btn-view-calendar")
            ?.addEventListener("click", () => setView("calendar"));

        document.getElementById("calendar-prev")
            ?.addEventListener("click", () => changeWeek(-7));

        document.getElementById("calendar-next")
            ?.addEventListener("click", () => changeWeek(7));

        document.getElementById("calendar-today")
            ?.addEventListener("click", () => {
                calendarWeekStart = getMonday(new Date());
                renderCalendar();
            });

        document.getElementById("modal-blok-close")
            ?.addEventListener("click", closeModal);

        document.getElementById("btn-blok-cancel")
            ?.addEventListener("click", closeModal);

        document.getElementById("btn-blok-save")
            ?.addEventListener("click", saveBlock);

        document.getElementById("btn-blok-delete")
            ?.addEventListener("click", deleteBlock);

        document.getElementById("user-search")
            ?.addEventListener("input", searchUsers);

        document.getElementById("user-clear")
            ?.addEventListener("click", () => {
                selectedUser = null;
                renderSelectedUser();
            });

        document.getElementById("modal-blok")
            ?.addEventListener("click", e => {
                if (e.target.id === "modal-blok") closeModal();
            });

        fillStatusSelect();
        load();
    });

    /* =====================================================
       POBIERANIE DANYCH
    ===================================================== */

    function fillStatusSelect() {
        const sel = document.getElementById("blok-status");
        if (!sel) return;

        sel.innerHTML = STATUSES.map(s =>
            `<option value="${s.id}">${s.label}</option>`
        ).join("");
    }

    async function load() {
        try {
            bloki = await api(`/api/wydarzenia/${EVENT_ID}/bloki`);
            render();
        } catch (e) {
            showAlert(e.message || "Nie udało się pobrać bloków.", true);
        }
    }

    /* =====================================================
       PRZEŁĄCZANIE WIDOKÓW
    ===================================================== */

    function setView(v) {
        view = v;

        const kanban = document.getElementById("kanban");
        const lista = document.getElementById("lista-wrap");
        const calendar = document.getElementById("calendar-wrap");
        const table = document.querySelector(".lista-table");

        kanban?.classList.toggle("hidden", v !== "board");
        lista?.classList.toggle("hidden", v === "board");

        calendar?.classList.toggle("hidden", v !== "calendar");
        table?.classList.toggle("hidden", v === "calendar");

        document.getElementById("btn-view-board")
            ?.classList.toggle("active", v === "board");

        document.getElementById("btn-view-list")
            ?.classList.toggle("active", v === "list");

        document.getElementById("btn-view-calendar")
            ?.classList.toggle("active", v === "calendar");

        render();
    }

    function render() {
        if (view === "board") {
            renderBoard();
        } else if (view === "list") {
            renderList();
        } else if (view === "calendar") {
            renderCalendar();
        }
    }

    /* =====================================================
       POMOCNICZE
    ===================================================== */

    function byOrder(a, b) {
        const ka = a.kolejnosc ?? 0;
        const kb = b.kolejnosc ?? 0;

        if (ka !== kb) return ka - kb;

        return Number(a.id) - Number(b.id);
    }

    function columnOf(status, withoutId) {
        return bloki
            .filter(b =>
                (b.status || "DO_ZROBIENIA") === status &&
                Number(b.id) !== Number(withoutId)
            )
            .sort(byOrder);
    }

    function labelStatus(s) {
        return STATUSES.find(x => x.id === s)?.label
            || s
            || "Do zrobienia";
    }

    function statusClass(status) {
        const classes = {
            DO_ZROBIENIA: "status-do-zrobienia",
            W_TRAKCIE: "status-w-trakcie",
            DO_SPRAWDZENIA: "status-do-sprawdzenia",
            SKONCZONE: "status-skonczone"
        };

        return classes[status || "DO_ZROBIENIA"]
            || "status-do-zrobienia";
    }

    function pad(n) {
        return String(n).padStart(2, "0");
    }

    function formatDate(date) {
        return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
    }

    function formatDateTime(date) {
        return `${formatDate(date)}T${pad(date.getHours())}:${pad(date.getMinutes())}`;
    }

    function parseDate(value) {
        if (!value) return null;

        const d = new Date(value);

        return Number.isNaN(d.getTime()) ? null : d;
    }

    function local(iso) {
        const d = parseDate(iso);
        return d ? formatDateTime(d) : "";
    }

    function fmt(iso) {
        const d = parseDate(iso);

        return d
            ? d.toLocaleString("pl-PL", {
                dateStyle: "short",
                timeStyle: "short"
            })
            : "";
    }

    function esc(s) {
        return String(s ?? "").replace(/[&<>"']/g, c =>
            ({
                "&": "&amp;",
                "<": "&lt;",
                ">": "&gt;",
                '"': "&quot;",
                "'": "&#39;"
            }[c])
        );
    }

    function getMonday(date) {
        const d = new Date(date);
        d.setHours(0, 0, 0, 0);

        const day = d.getDay();
        d.setDate(d.getDate() - (day === 0 ? 6 : day - 1));

        return d;
    }

    function addDays(date, days) {
        const d = new Date(date);
        d.setDate(d.getDate() + days);
        return d;
    }

    function roundToHalfHour(date) {
        const d = new Date(date);
        d.setSeconds(0, 0);

        const minutes = d.getMinutes();
        d.setMinutes(
            minutes < 15 ? 0 :
                minutes < 45 ? 30 : 0
        );

        if (minutes >= 45) {
            d.setHours(d.getHours() + 1);
        }

        return d;
    }

    /* =====================================================
       TABLICA KANBAN
    ===================================================== */

    function renderBoard() {
        const root = document.getElementById("kanban");
        if (!root) return;

        root.innerHTML = STATUSES.map(s => {
            const items = columnOf(s.id);

            return `
                <section class="kanban-col" data-status="${s.id}">
                    <header class="kanban-col-header">
                        <span>${s.label}</span>
                        <span class="kanban-col-count">${items.length}</span>
                    </header>

                    <div class="kanban-col-body" data-status="${s.id}">
                        ${items.map(cardHtml).join("")}
                    </div>
                </section>
            `;
        }).join("");

        root.querySelectorAll(".kanban-card").forEach(el => {
            el.draggable = true;

            el.addEventListener("click", () => {
                if (el.dataset.dragged === "1") {
                    el.dataset.dragged = "0";
                    return;
                }

                openModal(Number(el.dataset.id));
            });

            el.addEventListener("dragstart", e => {
                dragId = Number(el.dataset.id);

                el.classList.add("is-dragging");

                e.dataTransfer.effectAllowed = "move";
                e.dataTransfer.setData("text/plain", String(dragId));
            });

            el.addEventListener("dragend", () => {
                el.classList.remove("is-dragging");

                if (dragId != null) {
                    el.dataset.dragged = "1";
                }

                dragId = null;
                clearDropMarks(root);
            });
        });

        root.querySelectorAll(".kanban-col-body").forEach(body => {
            body.addEventListener("dragover", e => {
                e.preventDefault();
                e.dataTransfer.dropEffect = "move";

                if (!dragId) return;

                body.closest(".kanban-col")?.classList.add("is-over");

                showPlaceholder(body, insertIndex(body, e.clientY));
            });

            body.addEventListener("dragleave", e => {
                if (!body.contains(e.relatedTarget)) {
                    body.closest(".kanban-col")
                        ?.classList.remove("is-over");

                    body.querySelector(".kanban-placeholder")?.remove();
                }
            });

            body.addEventListener("drop", e => {
                e.preventDefault();

                const status = body.dataset.status;
                const id = Number(
                    e.dataTransfer.getData("text/plain") || dragId
                );

                const index = Number(
                    body.dataset.dropIndex ?? insertIndex(body, e.clientY)
                );

                clearDropMarks(root);

                if (id && status) {
                    dropInto(id, status, index);
                }
            });
        });
    }

    function insertIndex(body, clientY) {
        const cards = [
            ...body.querySelectorAll(".kanban-card:not(.is-dragging)")
        ];

        for (let i = 0; i < cards.length; i++) {
            const r = cards[i].getBoundingClientRect();

            if (clientY < r.top + r.height / 2) return i;
        }

        return cards.length;
    }

    function showPlaceholder(body, index) {
        let mark = body.querySelector(".kanban-placeholder");

        if (!mark) {
            mark = document.createElement("div");
            mark.className = "kanban-placeholder";
        }

        const cards = [
            ...body.querySelectorAll(".kanban-card:not(.is-dragging)")
        ];

        const before = cards[index] || null;

        if (mark.nextElementSibling === before && mark.parentElement === body) {
            body.dataset.dropIndex = String(index);
            return;
        }

        body.insertBefore(mark, before);
        body.dataset.dropIndex = String(index);
    }

    function clearDropMarks(root) {
        root.querySelectorAll(".kanban-col").forEach(c =>
            c.classList.remove("is-over")
        );

        root.querySelectorAll(".kanban-placeholder").forEach(n =>
            n.remove()
        );
    }

    async function dropInto(id, status, index) {
        const moving = bloki.find(b => Number(b.id) === Number(id));
        if (!moving) return;

        const column = columnOf(status, id);
        const at = Math.max(0, Math.min(index, column.length));

        const samePlace =
            (moving.status || "DO_ZROBIENIA") === status &&
            columnOf(status).findIndex(b => Number(b.id) === Number(id)) === at;

        if (samePlace) return;

        column.splice(at, 0, moving);

        const snapshot = bloki.map(b => ({ ...b }));

        column.forEach((b, i) => {
            b.status = status;
            b.kolejnosc = i;
        });

        render();

        try {
            const fresh = await api(
                `/api/wydarzenia/${EVENT_ID}/bloki/uklad`,
                {
                    method: "PATCH",
                    body: JSON.stringify({
                        status,
                        ids: column.map(b => Number(b.id))
                    })
                }
            );

            if (Array.isArray(fresh)) bloki = fresh;

            render();
        } catch (e) {
            bloki = snapshot;
            render();

            showAlert(e.message || "Nie udało się przestawić bloku.", true);
        }
    }

    function cardHtml(b) {
        const p = (b.priorytet || "NORMALNY").toLowerCase();

        return `
            <article class="kanban-card priority-${p}"
                     data-id="${b.id}"
                     draggable="true">

                <div class="kanban-card-title">
                    ${esc(b.nazwaBlobku)}
                </div>

                <div class="kanban-card-meta">
                    <span>${esc(b.odpowiedzialnyUsername || "—")}</span>
                    <span>${b.terminOddania ? fmt(b.terminOddania) : ""}</span>
                </div>
            </article>
        `;
    }

    /* =====================================================
       LISTA
    ===================================================== */

    function renderList() {
        const tbody = document.getElementById("lista");
        if (!tbody) return;

        const rows = [...bloki].sort((a, b) => {
            const sa = STATUSES.findIndex(s =>
                s.id === (a.status || "DO_ZROBIENIA")
            );

            const sb = STATUSES.findIndex(s =>
                s.id === (b.status || "DO_ZROBIENIA")
            );

            if (sa !== sb) return sa - sb;

            return byOrder(a, b);
        });

        if (!rows.length) {
            tbody.innerHTML = `
                <tr><td colspan="5">Brak bloków.</td></tr>
            `;
            return;
        }

        tbody.innerHTML = rows.map(b => `
            <tr data-id="${b.id}" style="cursor:pointer">
                <td>${esc(b.nazwaBlobku)}</td>
                <td>${esc(b.odpowiedzialnyUsername || "—")}</td>
                <td>${b.terminOddania ? fmt(b.terminOddania) : "—"}</td>
                <td>${PRIORYTETY[b.priorytet] || b.priorytet || "Normalny"}</td>
                <td>
                    <span class="badge ${b.status || "DO_ZROBIENIA"}">
                        ${labelStatus(b.status)}
                    </span>
                </td>
            </tr>
        `).join("");

        tbody.querySelectorAll("tr[data-id]").forEach(tr => {
            tr.addEventListener("click", () =>
                openModal(Number(tr.dataset.id))
            );
        });
    }

    /* =====================================================
       KALENDARZ - NAWIGACJA
    ===================================================== */

    function changeWeek(days) {
        calendarWeekStart = addDays(calendarWeekStart, days);
        renderCalendar();
    }

    function renderCalendarPeriod() {
        const period = document.getElementById("calendar-period");
        if (!period) return;

        const end = addDays(calendarWeekStart, 6);

        const startText = calendarWeekStart.toLocaleDateString("pl-PL", {
            day: "numeric",
            month: "long",
            year: "numeric"
        });

        const endText = end.toLocaleDateString("pl-PL", {
            day: "numeric",
            month: "long",
            year: "numeric"
        });

        period.textContent = `${startText} – ${endText}`;
    }

    /* =====================================================
       KALENDARZ - GENEROWANIE SIATKI
    ===================================================== */

    function renderCalendar() {
        const root = document.getElementById("calendar-grid");
        if (!root) return;

        renderCalendarPeriod();

        const days = Array.from({ length: 7 }, (_, i) =>
            addDays(calendarWeekStart, i)
        );

        let html = `
            <div class="calendar-corner"></div>
        `;

        days.forEach(day => {
            const today = isSameDay(day, new Date());

            html += `
                <div class="calendar-day-header ${today ? "today" : ""}">
                    <span>
                        ${day.toLocaleDateString("pl-PL", {
                weekday: "short"
            })}
                    </span>

                    <strong>${day.getDate()}</strong>
                </div>
            `;
        });

        html += `<div class="calendar-time-axis">`;

        for (let i = 0; i < SLOTS_PER_DAY; i++) {
            const hour = Math.floor(i / 2);
            const minute = i % 2 === 0 ? "00" : "30";

            html += `
                <div class="calendar-time-label">
                    ${minute === "00" ? `${pad(hour)}:00` : ""}
                </div>
            `;
        }

        html += `</div><div class="calendar-days">`;

        days.forEach(day => {
            const dateString = formatDate(day);

            html += `
                <div class="calendar-day-column"
                     data-date="${dateString}">

                    <div class="calendar-day-slots">
            `;

            for (let i = 0; i < SLOTS_PER_DAY; i++) {
                const hour = Math.floor(i / 2);
                const minute = i % 2 === 0 ? "00" : "30";

                const slotTime =
                    `${dateString}T${pad(hour)}:${minute}`;

                html += `
                    <div class="calendar-slot"
                         data-time="${slotTime}"
                         title="${pad(hour)}:${minute}">
                    </div>
                `;
            }

            html += `
                    </div>

                    <div class="calendar-day-blocks">
                        ${renderDayBlocks(day)}
                    </div>
                </div>
            `;
        });

        html += `</div>`;

        root.innerHTML = html;

        bindCalendarSlots(root);
        bindCalendarBlocks(root);
        renderUnscheduled();
    }

    function isSameDay(a, b) {
        return a.getFullYear() === b.getFullYear() &&
            a.getMonth() === b.getMonth() &&
            a.getDate() === b.getDate();
    }

    /* =====================================================
       KALENDARZ - BLOKI ZAPLANOWANE
    ===================================================== */

    function renderDayBlocks(day) {
        const dateString = formatDate(day);

        const items = bloki.filter(b => {
            const start = parseDate(b.czasStart);
            return start && formatDate(start) === dateString;
        });

        return items.map(b => {
            const start = parseDate(b.czasStart);
            const end = parseDate(b.czasKoniec);

            if (!start) return "";

            const startMinutes =
                start.getHours() * 60 + start.getMinutes();

            const duration = end
                ? Math.max(
                    SLOT_MINUTES,
                    (end.getTime() - start.getTime()) / 60000
                )
                : 60;

            const top = (startMinutes / SLOT_MINUTES) * SLOT_HEIGHT;
            const height = (duration / SLOT_MINUTES) * SLOT_HEIGHT;

            return `
                <div class="calendar-block ${statusClass(b.status)}"
                     data-id="${b.id}"
                     draggable="true"
                     style="top:${top}px;height:${Math.max(height - 2, 20)}px"
                     title="${esc(b.nazwaBlobku)}">

                    <strong>${esc(b.nazwaBlobku)}</strong>

                    <span>
                        ${pad(start.getHours())}:${pad(start.getMinutes())}
                        ${end
                ? `– ${pad(end.getHours())}:${pad(end.getMinutes())}`
                : ""}
                    </span>
                </div>
            `;
        }).join("");
    }

    /* =====================================================
       KALENDARZ - OBSŁUGA SLOTÓW
    ===================================================== */

    function bindCalendarSlots(root) {
        root.querySelectorAll(".calendar-slot").forEach(slot => {
            slot.addEventListener("click", () => {
                const time = slot.dataset.time;
                if (!time) return;

                openModal(null, time);
            });

            slot.addEventListener("dragover", e => {
                if (dragId == null) return;

                e.preventDefault();
                e.dataTransfer.dropEffect = "move";

                slot.classList.add("calendar-slot-over");
            });

            slot.addEventListener("dragleave", () => {
                slot.classList.remove("calendar-slot-over");
            });

            slot.addEventListener("drop", async e => {
                e.preventDefault();

                slot.classList.remove("calendar-slot-over");

                const id = Number(
                    e.dataTransfer.getData("text/plain") || dragId
                );

                const time = slot.dataset.time;

                if (!id || !time) return;

                dragId = null;

                await moveCalendarBlock(id, time);
            });
        });
    }

    /* =====================================================
       KALENDARZ - DRAG AND DROP BLOKÓW
    ===================================================== */

    function bindCalendarBlocks(root) {
        root.querySelectorAll(".calendar-block").forEach(el => {
            el.addEventListener("click", e => {
                if (el.dataset.dragged === "1") {
                    el.dataset.dragged = "0";
                    return;
                }

                e.stopPropagation();
                openModal(Number(el.dataset.id));
            });

            el.addEventListener("dragstart", e => {
                dragId = Number(el.dataset.id);

                el.classList.add("is-dragging");

                e.dataTransfer.effectAllowed = "move";
                e.dataTransfer.setData("text/plain", String(dragId));
            });

            el.addEventListener("dragend", () => {
                el.classList.remove("is-dragging");
                el.dataset.dragged = "1";

                dragId = null;

                root.querySelectorAll(".calendar-slot-over").forEach(slot =>
                    slot.classList.remove("calendar-slot-over")
                );
            });
        });
    }

    /* =====================================================
       KALENDARZ - BLOKI BEZ TERMINU
    ===================================================== */

    function renderUnscheduled() {
        const root = document.getElementById("calendar-unscheduled-list");
        if (!root) return;

        const items = bloki
            .filter(b => !b.czasStart)
            .sort(byOrder);

        if (!items.length) {
            root.innerHTML = `
                <div class="calendar-unscheduled-empty">
                    Wszystkie bloki mają zaplanowany termin.
                </div>
            `;
        } else {
            root.innerHTML = items.map(b => `
                <div class="calendar-unscheduled-block ${statusClass(b.status)}"
                     data-id="${b.id}"
                     draggable="true">

                    <strong>${esc(b.nazwaBlobku)}</strong>

                    <span>${labelStatus(b.status)}</span>
                </div>
            `).join("");
        }

        root.querySelectorAll(".calendar-unscheduled-block").forEach(el => {
            el.addEventListener("click", () => {
                if (el.dataset.dragged === "1") {
                    el.dataset.dragged = "0";
                    return;
                }

                openModal(Number(el.dataset.id));
            });

            el.addEventListener("dragstart", e => {
                dragId = Number(el.dataset.id);

                e.dataTransfer.effectAllowed = "move";
                e.dataTransfer.setData("text/plain", String(dragId));
            });

            el.addEventListener("dragend", () => {
                el.dataset.dragged = "1";
                dragId = null;
            });
        });

        root.ondragover = e => {
            if (dragId != null) {
                e.preventDefault();
                e.dataTransfer.dropEffect = "move";
            }
        };

        root.ondrop = async e => {
            if (dragId == null) return;

            e.preventDefault();

            const id = Number(
                e.dataTransfer.getData("text/plain") || dragId
            );

            dragId = null;

            await removeCalendarBlockTime(id);
        };
    }

    /* =====================================================
       KALENDARZ - ZAPIS ZMIANY TERMINU
    ===================================================== */

    function blockPayload(b, start, end) {
        return {
            nazwaBlobku: b.nazwaBlobku,
            status: b.status || "DO_ZROBIENIA",
            priorytet: b.priorytet || "NORMALNY",
            odpowiedzialnyId: b.odpowiedzialnyId || null,
            terminOddania: b.terminOddania || null,
            czasStart: start,
            czasKoniec: end,
            szczegoly: b.szczegoly || null,
            opis: b.opis || null,
            kolejnosc: b.kolejnosc ?? 0
        };
    }

    async function moveCalendarBlock(id, newStart) {
        const b = bloki.find(x => Number(x.id) === Number(id));
        if (!b) return;

        const start = new Date(newStart);

        if (Number.isNaN(start.getTime())) return;

        const oldStart = parseDate(b.czasStart);
        const oldEnd = parseDate(b.czasKoniec);

        let duration = oldStart && oldEnd
            ? oldEnd.getTime() - oldStart.getTime()
            : 60 * 60 * 1000;

        duration = Math.max(duration, SLOT_MINUTES * 60000);

        const end = new Date(start.getTime() + duration);

        if (end.getMinutes() % SLOT_MINUTES !== 0 ||
            start.getMinutes() % SLOT_MINUTES !== 0) {
            showAlert("Godziny muszą być ustawione co 30 minut.", true);
            return;
        }

        await updateCalendarTime(
            b,
            formatDateTime(start),
            formatDateTime(end)
        );
    }

    async function removeCalendarBlockTime(id) {
        const b = bloki.find(x => Number(x.id) === Number(id));
        if (!b) return;

        await updateCalendarTime(b, null, null);
    }

    async function updateCalendarTime(b, start, end) {
        const snapshot = bloki.map(x => ({ ...x }));

        b.czasStart = start;
        b.czasKoniec = end;

        render();

        try {
            await api(
                `/api/wydarzenia/${EVENT_ID}/bloki/${b.id}`,
                {
                    method: "PUT",
                    body: JSON.stringify(blockPayload(b, start, end))
                }
            );

            await load();

            showAlert(
                start
                    ? "Zmieniono termin bloku."
                    : "Usunięto termin bloku."
            );
        } catch (e) {
            bloki = snapshot;
            render();

            showAlert(
                e.message || "Nie udało się zmienić terminu bloku.",
                true
            );
        }
    }

    /* =====================================================
       MODAL - DODAWANIE I EDYCJA
    ===================================================== */

    function openModal(id, presetTime = null) {
        const b = bloki.find(x => Number(x.id) === Number(id)) || null;

        editingId = id;

        document.getElementById("modal-blok-title").textContent =
            b ? "Edytuj blok" : "Nowy blok";

        document.getElementById("blok-nazwa").value =
            b?.nazwaBlobku || "";

        document.getElementById("blok-status").value =
            b?.status || "DO_ZROBIENIA";

        document.getElementById("blok-priorytet").value =
            b?.priorytet || "NORMALNY";

        document.getElementById("blok-termin").value =
            b?.terminOddania ? local(b.terminOddania) : "";

        document.getElementById("blok-start").value =
            b?.czasStart ? local(b.czasStart) : (presetTime || "");

        document.getElementById("blok-koniec").value =
            b?.czasKoniec ? local(b.czasKoniec) :
                (presetTime ? formatDateTime(
                    new Date(new Date(presetTime).getTime() + 60 * 60000)
                ) : "");

        document.getElementById("blok-szczegoly").value =
            b?.szczegoly || "";

        selectedUser = b?.odpowiedzialnyId
            ? {
                id: b.odpowiedzialnyId,
                username: b.odpowiedzialnyUsername || "Użytkownik"
            }
            : null;

        renderSelectedUser();

        document.getElementById("btn-blok-delete")
            .classList.toggle("hidden", !b);

        document.getElementById("modal-blok")
            .classList.remove("hidden");

        document.getElementById("blok-nazwa").focus();
    }

    function closeModal() {
        document.getElementById("modal-blok")
            .classList.add("hidden");

        editingId = null;
    }

    /* =====================================================
       WALIDACJA CZASU
    ===================================================== */

    function validHalfHour(value) {
        if (!value) return true;

        const d = new Date(value);

        return !Number.isNaN(d.getTime()) &&
            d.getMinutes() % SLOT_MINUTES === 0 &&
            d.getSeconds() === 0;
    }

    /* =====================================================
       ZAPIS BLOKU
    ===================================================== */

    async function saveBlock() {
        const wasEditing = editingId != null;

        const startValue =
            document.getElementById("blok-start").value || null;

        const endValue =
            document.getElementById("blok-koniec").value || null;

        const data = {
            nazwaBlobku:
                document.getElementById("blok-nazwa").value.trim(),

            status:
            document.getElementById("blok-status").value,

            priorytet:
            document.getElementById("blok-priorytet").value,

            odpowiedzialnyId:
                selectedUser?.id || null,

            terminOddania:
                document.getElementById("blok-termin").value || null,

            czasStart: startValue,
            czasKoniec: endValue,

            szczegoly:
                document.getElementById("blok-szczegoly").value.trim() || null,

            opis: null,

            kolejnosc: wasEditing
                ? (
                    bloki.find(b => Number(b.id) === Number(editingId))
                        ?.kolejnosc ?? 0
                )
                : columnOf(
                    document.getElementById("blok-status").value
                ).length
        };

        if (!data.nazwaBlobku) {
            showAlert("Podaj nazwę bloku.", true);
            return;
        }

        if ((startValue && !endValue) || (!startValue && endValue)) {
            showAlert(
                "Podaj zarówno początek, jak i koniec bloku.",
                true
            );
            return;
        }

        if (!validHalfHour(startValue) || !validHalfHour(endValue)) {
            showAlert(
                "Godziny muszą być ustawione co 30 minut (np. 11:00, 11:30).",
                true
            );
            return;
        }

        if (startValue && endValue &&
            new Date(endValue) <= new Date(startValue)) {
            showAlert(
                "Koniec bloku musi być późniejszy niż początek.",
                true
            );
            return;
        }

        try {
            if (wasEditing) {
                await api(
                    `/api/wydarzenia/${EVENT_ID}/bloki/${editingId}`,
                    {
                        method: "PUT",
                        body: JSON.stringify(data)
                    }
                );
            } else {
                await api(
                    `/api/wydarzenia/${EVENT_ID}/bloki`,
                    {
                        method: "POST",
                        body: JSON.stringify(data)
                    }
                );
            }

            closeModal();
            await load();

            showAlert(
                wasEditing ? "Zapisano blok." : "Dodano blok."
            );
        } catch (e) {
            showAlert(e.message || "Nie udało się zapisać.", true);
        }
    }

    /* =====================================================
       USUWANIE BLOKU
    ===================================================== */

    async function deleteBlock() {
        if (!editingId || !confirm("Usunąć ten blok?")) return;

        try {
            await api(
                `/api/wydarzenia/${EVENT_ID}/bloki/${editingId}`,
                { method: "DELETE" }
            );

            closeModal();
            await load();

            showAlert("Usunięto blok.");
        } catch (e) {
            showAlert(e.message || "Nie udało się usunąć.", true);
        }
    }

    /* =====================================================
       WYSZUKIWANIE UŻYTKOWNIKÓW
    ===================================================== */

    function searchUsers(e) {
        const q = e.target.value.trim();

        clearTimeout(searchTimer);

        if (q.length < 2) {
            document.getElementById("user-results")
                ?.classList.add("hidden");

            return;
        }

        searchTimer = setTimeout(async () => {
            try {
                const users = await api(
                    `/api/uzytkownicy/wyszukaj?q=${encodeURIComponent(q)}`
                );

                const box = document.getElementById("user-results");

                box.innerHTML = users.length
                    ? users.map(u => `
                        <button type="button"
                                class="user-option"
                                data-id="${u.id}"
                                data-name="${esc(u.username)}">

                            <span class="user-avatar">
                                ${esc(u.username.slice(0, 1).toUpperCase())}
                            </span>

                            <span>
                                <strong>${esc(u.username)}</strong>
                            </span>
                        </button>
                    `).join("")
                    : '<div class="user-picker__empty">Brak wyników</div>';

                box.querySelectorAll(".user-option").forEach(btn => {
                    btn.addEventListener("click", () => {
                        selectedUser = {
                            id: Number(btn.dataset.id),
                            username: btn.dataset.name
                        };

                        renderSelectedUser();

                        document.getElementById("user-search").value = "";
                        box.classList.add("hidden");
                    });
                });

                box.classList.remove("hidden");
            } catch (err) {
                showAlert(err.message, true);
            }
        }, 220);
    }

    function renderSelectedUser() {
        const sel = document.getElementById("user-selected");
        const search = document.getElementById("user-search");

        if (!sel || !search) return;

        sel.classList.toggle("hidden", !selectedUser);
        search.classList.toggle("hidden", !!selectedUser);

        if (selectedUser) {
            document.getElementById("user-avatar").textContent =
                selectedUser.username.slice(0, 1).toUpperCase();

            document.getElementById("user-selected-name").textContent =
                selectedUser.username;
        }
    }

})();
