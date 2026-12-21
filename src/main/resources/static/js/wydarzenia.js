const TYPY = {
    ZBIORKA_DRUZYNY: "Zbiórka drużyny",
    BIWAK: "Biwak",
    ZIMOWISKO: "Zimowisko",
    OBOS: "Obóz",
    AKCJA_ZZ: "Akcja zastępu",
    INNE: "Inne"
};

const CAN_MANAGE = document.body.dataset.canManage === "true";
const NA_STRONE = 5;
const HORYZONT_DNI = 400;
const MIN_TRWANIE_MS = 8 * 60 * 60 * 1000;

let events = [];
let editingId = null;
let strona = 1;

document.addEventListener("DOMContentLoaded", () => {
    document.getElementById("filter-q").addEventListener("input", () => { strona = 1; render(); });
    document.getElementById("filter-typ").addEventListener("change", () => { strona = 1; render(); });
    document.getElementById("filter-kiedy").addEventListener("change", () => { strona = 1; render(); });

    document.getElementById("modal-close").addEventListener("click", closeModal);
    document.getElementById("btn-save").addEventListener("click", saveEvent);
    document.getElementById("btn-delete").addEventListener("click", deleteEvent);

    document.querySelectorAll("#attendance-tabs button").forEach(btn => {
        btn.addEventListener("click", () => setAttendance(btn.dataset.status));
    });

    const btnNew = document.getElementById("btn-new");
    if (btnNew) btnNew.addEventListener("click", () => openModal(null));

    const modal = document.getElementById("modal-event");
    modal.addEventListener("click", e => {
        if (e.target === modal) closeModal();
    });

    start();
});

async function start() {
    await load();
    await synchronizujGoogle(true);
    if (CAN_MANAGE) setInterval(() => synchronizujGoogle(false), 20000);
}

async function synchronizujGoogle(pierwsze) {
    if (!CAN_MANAGE) return;
    try {
        const wynik = await api("/api/wydarzenia/google/sync", { method: "POST" });
        if (wynik.tryb === "ZAJETOSC" && !sessionStorage.getItem("zhr-google-busy")) {
            sessionStorage.setItem("zhr-google-busy", "1");
            showAlert("Google oddaje tylko status „Busy”, więc tytułów nie da się zaimportować. Udostępnij kalendarz publicznie ze szczegółami albo wklej tajny adres iCal w zhr.google.ical-url.", true);
        }
        await load();
        const nowe = (wynik.nowe || []).filter(ev => !krotkie(ev));
        if (nowe.length) otworzNowe(nowe[0].id);
    } catch (e) {
        if (pierwsze) showAlert(e.message, true);
    }
}

function otworzNowe(id) {
    const modal = document.getElementById("modal-event");
    if (!modal.classList.contains("hidden")) return;
    const seen = new Set((sessionStorage.getItem("zhr-doprecyz") || "").split(",").filter(Boolean));
    if (seen.has(String(id))) return;
    seen.add(String(id));
    sessionStorage.setItem("zhr-doprecyz", [...seen].join(","));
    openModal(id);
    const ev = events.find(e => e.id === id);
    if (ev) document.getElementById("modal-title").textContent = "Doprecyzuj: " + ev.tytul;
}

function krotkie(ev) {
    const start = new Date(ev.dataRozpoczecia).getTime();
    const end = new Date(ev.dataZakonczenia).getTime();
    return !Number.isFinite(start) || !Number.isFinite(end) || (end - start) < MIN_TRWANIE_MS;
}

async function load() {
    try {
        events = await api("/api/wydarzenia");
        render();
    } catch (e) {
        showAlert(e.message, true);
    }
}

function render() {
    const list = document.getElementById("events-list");
    const empty = document.getElementById("events-empty");
    if (!list) return;

    const q = document.getElementById("filter-q").value.trim().toLowerCase();
    const typ = document.getElementById("filter-typ").value;
    const kiedy = document.getElementById("filter-kiedy").value;
    const now = Date.now();
    const horyzont = now + HORYZONT_DNI * 24 * 60 * 60 * 1000;

    const rows = events.filter(ev => {
        if (krotkie(ev)) return false;
        if (typ && ev.typAkcji !== typ) return false;
        if (q && !(ev.tytul + " " + (ev.miejsce || "")).toLowerCase().includes(q)) return false;

        const start = new Date(ev.dataRozpoczecia).getTime();
        const end = new Date(ev.dataZakonczenia).getTime();
        if (kiedy === "nadchodzace" && (end < now || start > horyzont)) return false;
        if (kiedy === "moje" && ev.mojStatus !== "POTWIERDZONE") return false;
        return true;
    });

    rows.sort((a, b) => new Date(a.dataRozpoczecia) - new Date(b.dataRozpoczecia));

    const stron = Math.max(1, Math.ceil(rows.length / NA_STRONE));
    if (strona > stron) strona = stron;
    const widok = rows.slice((strona - 1) * NA_STRONE, strona * NA_STRONE);

    list.innerHTML = "";
    if (!rows.length) {
        empty.classList.remove("hidden");
        rysujStrony(0, 1);
        return;
    }
    empty.classList.add("hidden");

    widok.forEach(ev => {
        const card = document.createElement("article");
        card.className = "event-card";
        card.dataset.id = String(ev.id);
        const color = eventColor(ev.typAkcji);
        card.innerHTML = `
            <div class="event-card__color" style="background:${color}"></div>
            <div class="event-card__body">
                <div class="event-title-row">
                    <h3>${escapeHtml(ev.tytul)}</h3>
                    ${CAN_MANAGE ? `<a class="card-bloki secondary" href="/wydarzenie/${ev.id}/bloki" onclick="event.stopPropagation()">Bloki</a>` : ""}
                </div>
                <p class="event-meta">
                    <span class="event-typ">${escapeHtml(TYPY[ev.typAkcji] || ev.typAkcji)}</span>
                    · ${fmt(ev.dataRozpoczecia)} – ${fmt(ev.dataZakonczenia)}
                </p>
                ${ev.miejsce ? `<p class="event-place">${escapeHtml(ev.miejsce)}</p>` : ""}
                <p class="event-status">Twoja obecność: <strong>${statusLabel(ev.mojStatus)}</strong></p>
            </div>
        `;
        card.addEventListener("click", () => openModal(ev.id));
        list.appendChild(card);
    });

    rysujStrony(rows.length, stron);
}

function rysujStrony(ile, stron) {
    let pager = document.getElementById("events-pager");
    const list = document.getElementById("events-list");
    if (!pager && list) {
        pager = document.createElement("div");
        pager.id = "events-pager";
        pager.style.display = "flex";
        pager.style.gap = "8px";
        pager.style.alignItems = "center";
        pager.style.marginTop = "14px";
        list.insertAdjacentElement("afterend", pager);
    }
    if (!pager) return;
    if (ile <= NA_STRONE) {
        pager.innerHTML = "";
        return;
    }
    pager.innerHTML = `
        <button type="button" class="secondary" id="events-prev" ${strona <= 1 ? "disabled" : ""}>Poprzednie</button>
        <span>${strona} / ${stron}</span>
        <button type="button" class="secondary" id="events-next" ${strona >= stron ? "disabled" : ""}>Następne</button>
    `;
    document.getElementById("events-prev").addEventListener("click", () => { strona--; render(); });
    document.getElementById("events-next").addEventListener("click", () => { strona++; render(); });
}

function eventColor(typ) {
    const colors = {
        ZBIORKA_DRUZYNY: "#2563eb",
        BIWAK: "#16a34a",
        ZIMOWISKO: "#0891b2",
        OBOS: "#7c3aed",
        AKCJA_ZZ: "#ea580c",
        INNE: "#64748b"
    };
    return colors[typ] || "#64748b";
}

function statusLabel(s) {
    if (s === "POTWIERDZONE") return "Będę";
    if (s === "NIEOBECNY") return "Nie będę";
    return "Bez odpowiedzi";
}

function fmt(iso) {
    return iso
        ? new Date(iso).toLocaleString("pl-PL", { dateStyle: "medium", timeStyle: "short" })
        : "";
}

function toLocalInput(iso) {
    if (!iso) return "";
    const d = new Date(iso);
    const p = n => String(n).padStart(2, "0");
    return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}T${p(d.getHours())}:${p(d.getMinutes())}`;
}

function openModal(id) {
    editingId = id;
    const ev = events.find(e => e.id === id) || null;

    document.getElementById("modal-title").textContent = ev ? ev.tytul : "Nowe wydarzenie";
    document.getElementById("ev-tytul").value = ev ? ev.tytul : "";
    document.getElementById("ev-typ").value = ev ? ev.typAkcji : "ZBIORKA_DRUZYNY";
    document.getElementById("ev-start").value = ev ? toLocalInput(ev.dataRozpoczecia) : "";
    document.getElementById("ev-end").value = ev ? toLocalInput(ev.dataZakonczenia) : "";
    document.getElementById("ev-miejsce").value = ev && ev.miejsce ? ev.miejsce : "";
    document.getElementById("ev-opis").value = ev && ev.opis ? ev.opis : "";
    document.getElementById("ev-informator").value = ev && ev.informatorTekst ? ev.informatorTekst : "";
    document.getElementById("ev-zgoda").checked = !!(ev && ev.zgodaWymagana);

    ["ev-tytul", "ev-typ", "ev-start", "ev-end", "ev-miejsce", "ev-opis", "ev-informator", "ev-zgoda"]
        .forEach(fid => { document.getElementById(fid).disabled = !CAN_MANAGE; });

    document.getElementById("btn-save").style.display = CAN_MANAGE ? "" : "none";
    document.getElementById("btn-delete").style.display = CAN_MANAGE && ev ? "" : "none";

    const btnBloki = document.getElementById("btn-bloki");
    if (btnBloki) {
        if (ev && CAN_MANAGE) {
            btnBloki.style.display = "";
            btnBloki.href = "/wydarzenie/" + ev.id + "/bloki";
        } else {
            btnBloki.style.display = "none";
            btnBloki.href = "#";
        }
    }

    document.getElementById("attendance-block").style.display = ev ? "" : "none";
    document.querySelectorAll("#attendance-tabs button").forEach(btn => {
        btn.classList.toggle("active", !!ev && btn.dataset.status === ev.mojStatus);
    });
    document.getElementById("people-block").style.display = "none";
    document.getElementById("people-list").innerHTML = "";
    document.getElementById("modal-event").classList.remove("hidden");
    if (ev && CAN_MANAGE) loadPeople(ev.id);
}

function closeModal() {
    document.getElementById("modal-event").classList.add("hidden");
    editingId = null;
}

function payload() {
    return {
        tytul: document.getElementById("ev-tytul").value,
        typAkcji: document.getElementById("ev-typ").value,
        dataRozpoczecia: document.getElementById("ev-start").value,
        dataZakonczenia: document.getElementById("ev-end").value,
        miejsce: document.getElementById("ev-miejsce").value,
        opis: document.getElementById("ev-opis").value,
        informatorTekst: document.getElementById("ev-informator").value,
        zgodaWymagana: document.getElementById("ev-zgoda").checked
    };
}

async function saveEvent() {
    try {
        if (editingId) {
            await api("/api/wydarzenia/" + editingId, { method: "PUT", body: JSON.stringify(payload()) });
        } else {
            await api("/api/wydarzenia", { method: "POST", body: JSON.stringify(payload()) });
        }
        showAlert(editingId ? "Zapisano wydarzenie." : "Dodano wydarzenie.");
        closeModal();
        await load();
    } catch (e) {
        showAlert(e.message, true);
    }
}

async function deleteEvent() {
    if (!editingId || !confirm("Usunąć to wydarzenie?")) return;
    try {
        await api("/api/wydarzenia/" + editingId, { method: "DELETE" });
        showAlert("Usunięto wydarzenie.");
        closeModal();
        await load();
    } catch (e) {
        showAlert(e.message, true);
    }
}

async function setAttendance(status) {
    if (!editingId) return;
    try {
        const updated = await api("/api/wydarzenia/" + editingId + "/obecnosc", {
            method: "POST",
            body: JSON.stringify({ status })
        });
        const idx = events.findIndex(e => e.id === editingId);
        if (idx >= 0) events[idx] = updated;
        document.querySelectorAll("#attendance-tabs button").forEach(btn => {
            btn.classList.toggle("active", btn.dataset.status === updated.mojStatus);
        });
        render();
        showAlert("Zapisano obecność.");
    } catch (e) {
        showAlert(e.message, true);
    }
}

async function loadPeople(id) {
    try {
        const people = await api("/api/wydarzenia/" + id + "/uczestnicy");
        const list = document.getElementById("people-list");
        if (!people.length) return;
        document.getElementById("people-block").style.display = "";
        list.innerHTML = people.map(p =>
            `<li><strong>${escapeHtml(p.username)}</strong> — ${statusLabel(p.statusObecnosci)}</li>`
        ).join("");
    } catch (e) {
        // lista uczestników jest opcjonalna
    }
}

function escapeHtml(value) {
    return String(value ?? "")
        .replaceAll("&", "&amp;")
        .replaceAll("<", "&lt;")
        .replaceAll(">", "&gt;")
        .replaceAll('"', "&quot;");
}