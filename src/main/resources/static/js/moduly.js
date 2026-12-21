(() => {
    "use strict";

    const root = document.querySelector(".module-container");
    if (!root) return;

    const MODULE = root.dataset.module;

    const $ = id => document.getElementById(id);

    const state = {
        items: [],
        selected: null,
        editingId: null,
        contextId: null,
        contextType: null,
        search: "",
        secondary: "",
        harcerze: [],
        zastepy: [],
        loading: false,
        addingCategory: false,
        rozkazKategorieDraft: []
    };

    const ROLE_FIELDS = {
        ADMIN: "Administrator",
        DRUZYNOWY: "Drużynowy",
        KADROWICZ: "Kadrowicz",
        ZASTEPOWY: "Zastępowy",
        HARCERZ: "Harcerz"
    };

    const COMMON_TYPES = [
        "INNY",
        "PLAN_PRACY",
        "CHARAKTERYSTYKA",
        "INFORMATOR",
        "SPRAWOZDANIE"
    ];

    const CONFIG = {

        zastepy: {
            endpoint: "/api/zastepy",
            title: "Zastępy",
            itemTitle: x => x.nazwa || "Zastęp",
            itemSubtitle: x => x.terminZbiorek || "Termin zbiórek nieustalony",
            create: true,
            flatList: true,
            fields: [
                { name: "nazwa", label: "Nazwa zastępu", required: true },
                { name: "listaObrzedow", label: "Lista obrzędów", textarea: true },
                { name: "terminZbiorek", label: "Termin zbiórek" }
            ]
        },

        harcerze: {
            endpoint: "/api/harcerze",
            title: "Harcerze",
            itemTitle: x => [x.imie, x.miano, x.nazwisko].filter(Boolean).join(" ") || x.username,
            itemSubtitle: x => [x.stopien, x.zastepNazwa].filter(Boolean).join(" · "),
            create: false,
            fields: [
                { name: "imie", label: "Imię", required: true },
                { name: "miano", label: "Miano" },
                { name: "nazwisko", label: "Nazwisko" },
                { name: "stopien", label: "Stopień" },
                { name: "funkcjaWDruzynie", label: "Funkcja w drużynie" },
                { name: "zastepId", label: "ID zastępu", type: "number" },
                { name: "rodzicId", label: "ID rodzica", type: "number" },
                { name: "przelozonyId", label: "ID przełożonego", type: "number" },
                { name: "oplaconeSkladki", label: "Składki opłacone", type: "checkbox" }
            ]
        },

        sprawnosci: {
            endpoint: "/api/sprawnosci",
            title: "Sprawności",
            itemTitle: x => x.nazwa || "Sprawność",
            itemSubtitle: x => `${x.dzial || "Bez działu"} · ${x.liczbaGwiazdek ?? 0} gwiazdek`,
            create: true,
            flatList: true,
            listIcon: "wzorDoWyszycia",
            fields: [
                { name: "nazwa", label: "Nazwa", required: true },
                { name: "dzial", label: "Dział" },
                { name: "liczbaGwiazdek", label: "Liczba gwiazdek", type: "number" },
                { name: "wzorDoWyszycia", label: "Wzór do wyszycia", type: "image" },
                { name: "zadaniaDoZrealizowania", label: "Zadania do zrealizowania", textarea: true }
            ]
        },

        proby: {
            endpoint: "/api/proby",
            title: "Próby",
            itemTitle: x => x.stopien || "Próba na stopień",
            itemSubtitle: x => x.status || x.przewidywanyKoniec || "",
            create: true,
            fields: [
                { name: "harcerzId", label: "ID harcerza", type: "number", required: true },
                { name: "opiekunId", label: "ID opiekuna", type: "number" },
                { name: "stopien", label: "Stopień", required: true },
                { name: "przewidywanyKoniec", label: "Przewidywany koniec", type: "date" }
            ]
        },

        rozkazy: {
            endpoint: "/api/rozkazy",
            title: "Rozkazy",
            itemTitle: x => (x.numerRozkazu || x.numer) ? `Rozkaz nr ${x.numerRozkazu || x.numer}` : "Rozkaz",
            itemSubtitle: x => `${x.dataUtworzenia || x.data || ""} · ${x.jednostka || ""}`,
            create: true,
            flatList: true,
            fields: [
                { name: "numerRozkazu", label: "Numer rozkazu", required: true },
                { name: "dataUtworzenia", label: "Data", type: "date", required: true },
                { name: "jednostka", label: "Jednostka" },
                { name: "miejsce", label: "Miejsce" },
                { name: "preambula", label: "Preambuła", textarea: true },
                { name: "podpisInstruktora", label: "Podpis" }
            ]
        },

        magazyn: {
            endpoint: "/api/magazyn",
            title: "Magazyny",
            itemTitle: x => x.nazwa || x.nazwaPomieszczenia || "Magazyn",
            itemSubtitle: x => x.kwatermistrzUsername || "Brak przypisanego kwatermistrza",
            create: true,
            flatList: true,
            fields: [
                { name: "nazwa", label: "Nazwa magazynu", required: true },
                { name: "kwatermistrzId", label: "ID kwatermistrza", type: "number" }
            ]
        },

        pomysly: {
            endpoint: "/api/pomysly",
            title: "Pomysły",
            itemTitle: x => x.temat || "Pomysł",
            itemSubtitle: x => [x.zalecanyOkres || "Okres dowolny", x.przewidywanyCzas ? x.przewidywanyCzas + " min" : ""]
                .filter(Boolean).join(" · "),
            create: true,
            flatList: true,
            fields: [
                { name: "temat", label: "Temat", required: true },
                { name: "dziedzina", label: "Dziedzina" },
                { name: "dzial", label: "Dział" },
                { name: "tresc", label: "Treść pomysłu (opis, gra, konspekt)", textarea: true },
                {
                    name: "priorytet",
                    label: "Rodzaj",
                    type: "select",
                    options: [
                        { value: "2", label: "Obowiązkowy" },
                        { value: "1", label: "Drugorzędny" },
                        { value: "0", label: "Dodatkowy" }
                    ]
                },
                { name: "przewidywanyCzas", label: "Przewidywany czas (minuty)", type: "number" },
                { name: "zalecanyOkres", label: "Zalecany okres" }
            ]
        },

        dokumenty: {
            endpoint: "/api/dokumenty",
            title: "Dokumenty",
            itemTitle: x => x.tytul || "Dokument",
            itemSubtitle: x => x.typ || "INNY",
            itemPreview: x => x.podglad || "",
            create: true,
            flatList: true,
            cardView: true,
            fields: [
                { name: "tytul", label: "Tytuł dokumentu", required: true },
                {
                    name: "typ",
                    label: "Typ dokumentu",
                    type: "select",
                    options: COMMON_TYPES.map(x => ({ value: x, label: x }))
                },
                {
                    name: "trescHtml",
                    label: "Treść dokumentu",
                    richtext: true
                }
            ]
        },

        konspekty: {
            endpoint: "/api/konspekty",
            title: "Konspekty",
            itemTitle: x => x.tytul || "Konspekt",
            itemSubtitle: x => x.status || x.celZajec || "",
            create: true,
            fields: [
                { name: "wydarzenieId", label: "ID wydarzenia", type: "number" },
                { name: "blokId", label: "ID bloku", type: "number" },
                { name: "tytul", label: "Tytuł", required: true },
                { name: "celZajec", label: "Cel zajęć", textarea: true },
                { name: "przebieg", label: "Przebieg zajęć", textarea: true },
                { name: "materialyTekst", label: "Materiały", textarea: true }
            ]
        }
    };

    const config = CONFIG[MODULE];

    if (!config) {
        showAlert("Nieznany moduł.", true);
        return;
    }

    //inicjalizacja

    document.addEventListener("DOMContentLoaded", init);

    async function init() {
        $("btn-refresh")?.addEventListener("click", load);

        $("btn-new")?.addEventListener("click", () => {
            if (MODULE === "dokumenty") {
                openDocumentEditor(null);
                return;
            }
            openForm();
        });

        $("modal-close")?.addEventListener("click", closeForm);
        $("modal-cancel")?.addEventListener("click", closeForm);

        $("module-form")?.addEventListener("submit", saveForm);

        $("filter-q")?.addEventListener("input", debounce(() => {
            state.search = $("filter-q").value.trim();
            load();
        }, 300));

        $("filter-secondary")?.addEventListener("change", () => {
            state.secondary = $("filter-secondary").value;
            load();
        });

        $("module-list")?.addEventListener("click", listClick);
        $("module-list")?.addEventListener("change", zastepKartaZmiana);
        $("module-detail")?.addEventListener("click", detailClick);

        if (!config.create) {
            $("btn-new")?.classList.add("hidden");
        }

        if (MODULE === "proby") {
            await initProby();
        }

        if (MODULE === "konspekty") {
            initKonspekty();
        }

        if (MODULE === "harcerze" || MODULE === "proby") {
            await loadZastepyAndHarcerze();
        }

        await load();
    }

    //pomocnicze

    function esc(value) {
        return String(value ?? "")
            .replaceAll("&", "&amp;")
            .replaceAll("<", "&lt;")
            .replaceAll(">", "&gt;")
            .replaceAll('"', "&quot;")
            .replaceAll("'", "&#039;");
    }

    function debounce(fn, delay) {
        let timer;
        return (...args) => {
            clearTimeout(timer);
            timer = setTimeout(() => fn(...args), delay);
        };
    }

    function jsonBody(data) {
        return {
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify(data)
        };
    }

    function getId(item) {
        return item?.id ?? item?.harcerzId ?? item?.probaId;
    }

    function showAlert(message, error = false) {
        const box = $("alert-box");
        if (!box) return;

        box.className = error ? "error" : "success";
        box.textContent = message;
        box.classList.remove("hidden");

        clearTimeout(showAlert.timer);
        showAlert.timer = setTimeout(() => box.classList.add("hidden"), 5000);
    }

    function imageUrl(nazwaPliku) {
        return nazwaPliku ? `/api/pliki/${encodeURIComponent(nazwaPliku)}` : null;
    }

    function objectRows(obj, exclude = []) {
        if (!obj || typeof obj !== "object") {
            return `<p>${esc(obj)}</p>`;
        }

        return Object.entries(obj)
            .filter(([key, value]) =>
                !["id", "password", "passwordHash", ...exclude].includes(key) &&
                value !== null &&
                typeof value !== "object"
            )
            .map(([key, value]) => `
                <div class="detail-row">
                    <span>${esc(key)}</span>
                    <strong>${esc(value)}</strong>
                </div>
            `).join("");
    }

    function listButton(label, action, id, type = "") {
        return `
            <button type="button"
                    class="small-action ${type}"
                    data-action="${esc(action)}"
                    data-id="${esc(id)}">
                ${esc(label)}
            </button>
        `;
    }

    //dane

    async function loadZastepyAndHarcerze() {
        try {
            state.zastepy = await api("/api/zastepy");
        } catch (e) {
            state.zastepy = [];
        }

        try {
            state.harcerze = await api("/api/harcerze");
        } catch (e) {
            try {
                const me = await api("/api/harcerze/ja");
                state.harcerze = me ? [me] : [];
            } catch (_) {
                state.harcerze = [];
            }
        }
    }

    async function initProby() {
        const context = $("module-context");

        context.innerHTML = `
            <label for="proby-harcerz">Wybierz harcerza</label>
            <select id="proby-harcerz">
                <option value="">Wybierz harcerza...</option>
            </select>
        `;

        try {
            const harcerze = await api("/api/harcerze");
            state.harcerze = harcerze;

            const select = $("proby-harcerz");

            select.innerHTML += harcerze.map(h => `
                <option value="${esc(h.id)}">
                    ${esc([h.imie, h.miano, h.nazwisko].filter(Boolean).join(" "))}
                </option>
            `).join("");

            select.addEventListener("change", () => {
                state.contextId = select.value || null;
                state.selected = null;
                renderDetailPlaceholder();
                load();
            });

        } catch (e) {
            showAlert("Nie udało się pobrać listy harcerzy: " + e.message, true);
        }
    }

    function initKonspekty() {
        $("module-context").innerHTML = `
            <div class="context-grid">
                <label>
                    ID wydarzenia
                    <input type="number" id="konspekt-event">
                </label>

                <label>
                    ID bloku
                    <input type="number" id="konspekt-block">
                </label>

                <button type="button" class="btn" id="konspekt-load">
                    Wczytaj konspekty
                </button>
            </div>
        `;

        $("konspekt-load").addEventListener("click", () => {
            const eventId = $("konspekt-event").value;
            const blockId = $("konspekt-block").value;

            if (!eventId && !blockId) {
                showAlert("Podaj ID wydarzenia lub bloku.", true);
                return;
            }

            state.contextId = eventId || blockId;
            state.contextType = eventId ? "wydarzenie" : "blok";

            load();
        });
    }

    async function load() {
        if (state.loading) return;

        if (MODULE === "proby" && !state.contextId) {
            state.items = [];
            renderList();
            return;
        }

        if (MODULE === "konspekty" && !state.contextId) {
            state.items = [];
            renderList();
            return;
        }

        state.loading = true;

        $("module-list").innerHTML = `
            <div class="module-loading">Pobieranie danych...</div>
        `;

        try {
            let url = config.endpoint;

            if (MODULE === "proby") {
                url += "/harcerz/" + encodeURIComponent(state.contextId);
            }

            if (MODULE === "konspekty") {
                url += "/" + state.contextType + "/" +
                    encodeURIComponent(state.contextId);
            }

            const params = new URLSearchParams();

            if (state.search) {
                if (MODULE === "harcerze" || MODULE === "pomysly") {
                    params.set("q", state.search);
                }
            }

            if (MODULE === "harcerze" && state.secondary) {
                params.set("zastepId", state.secondary);
            }

            if (MODULE === "sprawnosci" && state.secondary) {
                params.set("dzial", state.secondary);
            }

            if (MODULE === "dokumenty" && state.secondary) {
                params.set("typ", state.secondary);
            }

            if (MODULE === "pomysly" && state.secondary) {
                params.set("dziedzina", state.secondary);
            }

            if (params.toString()) {
                url += "?" + params.toString();
            }

            state.items = await api(url);

            if (!Array.isArray(state.items)) {
                state.items = [];
            }

            if (MODULE === "pomysly") {
                try {
                    state.zastepy = await api("/api/zastepy");
                    if (!Array.isArray(state.zastepy)) state.zastepy = [];
                } catch (e) {
                    state.zastepy = [];
                }
            }

            if (MODULE === "zastepy") {
                try {
                    state.harcerze = await api("/api/harcerze");
                    if (!Array.isArray(state.harcerze)) state.harcerze = [];
                } catch (e) {
                    state.harcerze = [];
                }
            }

            renderList();

        } catch (e) {
            state.items = [];
            renderList();
            showAlert(e.message, true);
        } finally {
            state.loading = false;
        }
    }

    function isIndividualItem(item) {
        const scopeFields = [
            item.zakres,
            item.rodzaj,
            item.typZakresu,
            item.przeznaczenie,
            item.kategoria,
            item.widocznosc,
            item.typ
        ];

        const individualFlags = [
            item.indywidualne,
            item.indywidualny,
            item.czyIndywidualny,
            item.osobiste,
            item.czyOsobisty
        ];

        if (individualFlags.some(value => value === true)) {
            return true;
        }

        if (individualFlags.some(value => value === false)) {
            return false;
        }

        const scope = scopeFields
            .filter(value => value !== null && value !== undefined)
            .join(" ")
            .toLowerCase()
            .normalize("NFD")
            .replace(/[\u0300-\u036f]/g, "");

        if (
            scope.includes("indywidual") ||
            scope.includes("osobist") ||
            scope.includes("harcerz") ||
            scope.includes("uczestnik") ||
            scope.includes("osoba")
        ) {
            return true;
        }

        return false;
    }

    function renderItems(items) {
        if (!items.length) {
            return `
                <div class="module-group-empty">
                    Brak pozycji w tej kategorii.
                </div>
            `;
        }

        return items.map(item => {
            const id = getId(item);

            const active = state.selected &&
                String(getId(state.selected)) === String(id);

            const iconField = config.listIcon;
            const iconValue = iconField ? item[iconField] : null;

            const iconHtml = iconValue
                ? `
                    <div class="list-item-icon list-item-icon--image">
                        <img src="${imageUrl(iconValue)}" alt="">
                    </div>
                `
                : `
                    <div class="list-item-icon">
                        ${esc((config.itemTitle(item) || "?").charAt(0).toUpperCase())}
                    </div>
                `;

            return `
                <article class="module-list-item ${active ? "active" : ""}"
                         data-id="${esc(id)}">

                    ${iconHtml}

                    <div class="list-item-content">
                        <strong>${esc(config.itemTitle(item))}</strong>
                        <span>${esc(config.itemSubtitle(item))}</span>
                    </div>

                    <span class="list-item-arrow">›</span>
                </article>
            `;
        }).join("");
    }

    function liniaHarcerza(h) {
        return [h.stopien, h.imie, h.miano, h.nazwisko].filter(Boolean).join(" ")
            || h.username
            || "Harcerz";
    }

    function renderZastepySiatka() {
        const ludzie = Array.isArray(state.harcerze) ? state.harcerze : [];
        return `<div class="zastep-grid">${state.items.map(z => kartaZastepu(z, ludzie)).join("")}</div>`;
    }

    function kartaZastepu(z, ludzie) {
        const id = getId(z);
        const czlonkowie = ludzie
            .filter(h => String(h.zastepId) === String(id))
            .sort((a, b) => {
                const az = String(a.id) === String(z.zastepowyId);
                const bz = String(b.id) === String(z.zastepowyId);
                if (az !== bz) return az ? -1 : 1;
                return liniaHarcerza(a).localeCompare(liniaHarcerza(b), "pl");
            });
        const lider = czlonkowie.find(h => String(h.id) === String(z.zastepowyId))
            || ludzie.find(h => String(h.id) === String(z.zastepowyId));
        const reszta = czlonkowie.filter(h => !lider || String(h.id) !== String(lider.id));

        return `
            <article class="zastep-karta">
                <label class="zastep-foto">
                    ${z.zdjecie
            ? `<img src="${imageUrl(z.zdjecie)}" alt="">`
            : `<span>Dodaj zdjęcie</span>`}
                    <input type="file" accept="image/*" data-zastep-foto="${esc(id)}">
                </label>
                <h3 class="zastep-nazwa">${esc(z.nazwa || "Zastęp")}</h3>
                <div class="zastep-sklad">
                    <p class="zastep-lider">
                        <span>Zastępowy</span>
                        <strong>${lider ? esc(liniaHarcerza(lider)) : "Nie przypisano"}</strong>
                    </p>
                    ${reszta.map(h => `<p class="zastep-czlonek">${esc(liniaHarcerza(h))}</p>`).join("")}
                </div>
                <label class="zastep-przypisz">
                    <span>Przypisz zastępowego</span>
                    <select data-zastep-zastepowy="${esc(id)}">
                        <option value="">Wybierz harcerza…</option>
                        ${ludzie.map(h => `
                            <option value="${esc(h.id)}"
                                ${String(h.id) === String(z.zastepowyId) ? "selected" : ""}>
                                ${esc(liniaHarcerza(h))}
                            </option>
                        `).join("")}
                    </select>
                </label>
                <div class="zastep-akcje">
                    <button type="button" class="small-action" data-zastep-akcja="edit" data-id="${esc(id)}">Edytuj</button>
                    <button type="button" class="small-action danger" data-zastep-akcja="delete" data-id="${esc(id)}">Usuń</button>
                </div>
            </article>
        `;
    }

    async function zastepKartaZmiana(event) {
        if (MODULE !== "zastepy") return;
        const foto = event.target.closest("[data-zastep-foto]");
        const sel = event.target.closest("[data-zastep-zastepowy]");
        try {
            if (foto?.files?.[0]) {
                const id = foto.dataset.zastepFoto;
                const body = new FormData();
                body.append("plik", foto.files[0]);
                const wgrany = await api("/api/pliki", { method: "POST", body });
                await api(`/api/zastepy/${id}/zdjecie`, {
                    method: "PUT",
                    ...jsonBody({ zdjecie: wgrany.plik })
                });
                await load();
                showAlert("Zapisano zdjęcie zastępu.");
            }
            if (sel) {
                await api(`/api/zastepy/${sel.dataset.zastepZastepowy}/zastepowy`, {
                    method: "PUT",
                    ...jsonBody({ harcerzId: sel.value ? Number(sel.value) : null })
                });
                await load();
                showAlert("Przypisano zastępowego.");
            }
        } catch (e) {
            showAlert(e.message, true);
        }
    }

    function rodzajPomyslu(priorytet) {
        const n = Number(priorytet);
        if (n >= 2) return { klucz: "obowiazkowy", nazwa: "Obowiązkowe", opis: "Wszystkie muszą być przez was wykonane." };
        if (n === 1) return { klucz: "drugorzedny", nazwa: "Drugorzędne", opis: "Też bardzo ważne, ale brak jednego nie jest tragedią." };
        return { klucz: "dodatkowy", nazwa: "Dodatkowe", opis: "Gdy zostanie czas albo potrzebujecie luzu." };
    }

    function renderKoszyk() {
        const zastepy = Array.isArray(state.zastepy) ? state.zastepy : [];
        const grupy = [
            { min: 2 },
            { dokladnie: 1 },
            { max: 0 }
        ].map(regula => {
            const rodzaj = regula.min != null
                ? rodzajPomyslu(2)
                : regula.dokladnie != null ? rodzajPomyslu(1) : rodzajPomyslu(0);
            const items = state.items.filter(p => {
                const n = Number(p.priorytet) || 0;
                if (regula.min != null) return n >= regula.min;
                if (regula.dokladnie != null) return n === regula.dokladnie;
                return n <= regula.max;
            });
            return { ...rodzaj, items };
        }).filter(g => g.items.length);

        const naglowki = zastepy.map(z =>
            `<th class="koszyk-zastep">${esc(z.nazwa || "Zastęp")}</th>`
        ).join("");

        const legenda = `
            <div class="koszyk-legenda">
                <span class="obowiazkowy"><i></i>Obowiązkowe</span>
                <span class="drugorzedny"><i></i>Drugorzędne</span>
                <span class="dodatkowy"><i></i>Dodatkowe</span>
                <span class="koszyk-legenda-uwaga">Tak — zrobione, Nie — jeszcze nie. Opis widać po wybraniu tematu.</span>
            </div>
            ${zastepy.length ? "" : `<p class="koszyk-podpowiedz">Najpierw dodaj zastęp, żeby oznaczać realizację.</p>`}
        `;

        return legenda + grupy.map(g => `
            <section class="koszyk-grupa">
                <header class="koszyk-grupa-naglowek ${g.klucz}">
                    <div>
                        <h3>${esc(g.nazwa)}</h3>
                        <p>${esc(g.opis)}</p>
                    </div>
                    <span>${g.items.length}</span>
                </header>
                <div class="koszyk-scroll">
                    <table class="koszyk-tabela">
                        <thead>
                            <tr>
                                <th>Temat</th>
                                <th>Zalecany okres</th>
                                ${naglowki}
                            </tr>
                        </thead>
                        <tbody>
                            ${g.items.map(p => wierszKoszyka(p, zastepy)).join("")}
                        </tbody>
                    </table>
                </div>
            </section>
        `).join("");
    }

    function wierszKoszyka(p, zastepy) {
        const id = getId(p);
        const active = state.selected && String(getId(state.selected)) === String(id);
        const zrobione = new Set((p.zrealizowaneZastepy || []).map(String));
        const meta = [p.dziedzina, p.dzial].filter(Boolean).join(" · ");
        const komorki = zastepy.map(z => {
            const tak = zrobione.has(String(z.id));
            return `
                <td class="koszyk-komorka">
                    <button type="button"
                            class="koszyk-stan ${tak ? "tak" : "nie"}"
                            data-koszyk-stan
                            data-id="${esc(id)}"
                            data-zastep="${esc(z.id)}"
                            data-stan="${tak ? "tak" : "nie"}">${tak ? "Tak" : "Nie"}</button>
                </td>
            `;
        }).join("");

        return `
            <tr class="module-list-item koszyk-wiersz ${active ? "active" : ""}" data-id="${esc(id)}">
                <td>
                    <strong>${esc(p.temat || "Pomysł")}</strong>
                    ${meta ? `<span class="koszyk-meta">${esc(meta)}</span>` : ""}
                </td>
                <td class="koszyk-okres">${esc(p.zalecanyOkres || "—")}</td>
                ${komorki}
            </tr>
        `;
    }

    async function ustawRealizacjeNaLiscie(pomyslId, zastepId, zrealizowany) {
        await api(`/api/pomysly/${pomyslId}/zastepy/${zastepId}`, {
            method: "PUT",
            ...jsonBody({ zrealizowany })
        });
        const item = state.items.find(x => String(getId(x)) === String(pomyslId));
        if (item) {
            const ids = new Set((item.zrealizowaneZastepy || []).map(String));
            if (zrealizowany) ids.add(String(zastepId));
            else ids.delete(String(zastepId));
            item.zrealizowaneZastepy = [...ids].map(Number);
        }
        renderList();
        if (state.selected && String(getId(state.selected)) === String(pomyslId)) {
            await renderDetail();
        }
    }

    function renderList() {
        const list = $("module-list");
        const empty = $("module-empty");

        if (!list || !empty) {
            console.error(
                "Brakuje elementu #module-list lub #module-empty w HTML."
            );
            return;
        }

        if (MODULE === "dokumenty" && config.cardView) {
            renderDokumentyKarty(state.items);
            return;
        }

        if (MODULE === "zastepy") {
            root.classList.add("widok-zastepow");
        }

        $("list-heading").textContent = config.title;

        const total = state.items.length;
        $("list-count").textContent =
            total + (total === 1 ? " pozycja" : " pozycji");

        if (!total) {
            list.innerHTML = "";
            empty.classList.remove("hidden");
            return;
        }

        empty.classList.add("hidden");

        if (MODULE === "zastepy") {
            list.innerHTML = renderZastepySiatka();
            return;
        }

        if (MODULE === "pomysly") {
            root.classList.add("widok-pomyslow");
            list.innerHTML = renderKoszyk();
            return;
        }

        if (config.flatList) {
            list.innerHTML = `
                <div class="module-list-group-items">
                    ${renderItems(state.items)}
                </div>
            `;
            return;
        }

        const individualItems = state.items.filter(isIndividualItem);
        const groupItems = state.items.filter(item => !isIndividualItem(item));

        list.innerHTML = `
        <section class="module-list-group">
            <header class="module-list-group-heading">
                <div>
                    <h3>Indywidualne</h3>
                    <p>Wpisy dotyczące poszczególnych osób.</p>
                </div>
                <span>${individualItems.length}</span>
            </header>

            <div class="module-list-group-items">
                ${renderItems(individualItems)}
            </div>
        </section>

        <section class="module-list-group">
            <header class="module-list-group-heading">
                <div>
                    <h3>Ogólno-drużynowe / grupowe</h3>
                    <p>Wpisy dotyczące całej drużyny, zastępu lub grupy.</p>
                </div>
                <span>${groupItems.length}</span>
            </header>

            <div class="module-list-group-items">
                ${renderItems(groupItems)}
            </div>
        </section>
    `;
    }

    function renderDokumentyKarty(items) {
        const list = $("module-list");
        if (!list) return;

        if (!items.length) {
            list.innerHTML = `
                <div class="module-group-empty">
                    <strong>Brak pozycji</strong><br>
                    Nie znaleziono dokumentów do wyświetlenia.
                </div>`;
            return;
        }

        list.innerHTML = `
            <div class="dokumenty-siatka">
                ${items.map(d => {
            const id = getId(d);
            const active = state.selected && String(getId(state.selected)) === String(id);
            const podglad = zbudujPodgladLokalnie(d.trescHtml || "");
            return `
                        <article class="doc-card ${active ? "active" : ""}" data-id="${esc(id)}">
                            <div class="doc-card-header">
                                <span class="doc-type">${esc(d.typ || "INNY")}</span>
                                <span class="doc-date">${fmtDateShort(d.updatedAt || d.createdAt)}</span>
                            </div>
                            <h3 class="doc-title">${esc(d.tytul || "Bez tytułu")}</h3>
                            <div class="doc-preview">${esc(podglad)}</div>
                            <div class="doc-meta"><span>${esc(d.utworzonyPrzezUsername || "")}</span></div>
                        </article>`;
        }).join("")}
            </div>`;
    }

    function zbudujPodgladLokalnie(html) {
        if (!html) return "(brak treści)";
        const cleaned = cleanHtmlForStorage(html);
        const tekst = cleaned
            .replace(/<br\s*\/?>/gi, " ")
            .replace(/<\/(p|h[1-6]|li|div|tr)>/gi, " ")
            .replace(/<[^>]+>/g, " ")
            .replace(/\s+/g, " ")
            .trim();
        return tekst.length > 220 ? tekst.substring(0, 220) + "…" : tekst;
    }

    function sanitizeDocumentPreview(html) {
        return cleanHtmlForStorage(html || "");
    }

    function fmtDateShort(iso) {
        if (!iso) return "";
        try {
            return new Date(iso).toLocaleDateString("pl-PL", { day: "2-digit", month: "2-digit", year: "numeric" });
        } catch { return ""; }
    }


    async function listClick(event) {
        const stan = event.target.closest("[data-koszyk-stan]");
        if (stan) {
            try {
                await ustawRealizacjeNaLiscie(
                    stan.dataset.id,
                    stan.dataset.zastep,
                    stan.dataset.stan !== "tak"
                );
            } catch (e) {
                showAlert(e.message, true);
            }
            return;
        }

        const docCard = event.target.closest(".doc-card");
        if (docCard && MODULE === "dokumenty") {
            await selectItem(docCard.dataset.id);
            return;
        }

        if (MODULE === "zastepy") {
            const btn = event.target.closest("[data-zastep-akcja]");
            if (!btn) return;
            const id = btn.dataset.id;
            if (btn.dataset.zastepAkcja === "delete") {
                if (!confirm("Czy na pewno usunąć ten zastęp?")) return;
                await api(config.endpoint + "/" + id, { method: "DELETE" });
                await load();
                showAlert("Zastęp został usunięty.");
                return;
            }
            openForm(state.items.find(x => String(getId(x)) === String(id)));
            return;
        }

        const item = event.target.closest(".module-list-item");
        if (!item) return;

        const id = item.dataset.id;
        await selectItem(id);
    }

    async function selectItem(id) {
        try {
            let url = config.endpoint + "/" + encodeURIComponent(id);

            if (MODULE === "harcerze") {
                url = "/api/harcerze/" + encodeURIComponent(id);
            }

            if (MODULE === "proby") {
                url = "/api/proby/" + encodeURIComponent(id);
            }

            const result = await api(url);

            if (MODULE === "rozkazy" && result && result.rozkaz) {
                state.selected = {
                    ...result.rozkaz,
                    kategorie: result.kategorie,
                    sprawnosci: result.sprawnosci,
                    proby: result.proby
                };
            } else {
                state.selected = result;
            }

            renderList();
            await renderDetail();

        } catch (e) {
            showAlert(e.message, true);
        }
    }

    /* =====================================================
       SZCZEGÓŁY
    ===================================================== */

    async function renderDetail() {
        const d = state.selected;
        if (!d) return;

        const id = getId(d);

        let html = `
            <div class="detail-header">
                <div>
                    <div class="module-eyebrow">${esc(config.title.toUpperCase())}</div>
                    <h2>${esc(config.itemTitle(d))}</h2>
                    <p>${esc(config.itemSubtitle(d))}</p>
                </div>

                ${MODULE === "pomysly" ? "" : `<span class="detail-id">#${esc(id)}</span>`}
            </div>

            <div class="detail-actions">
                ${listButton("Edytuj", "edit", id)}
        `;

        if (MODULE !== "harcerze") {
            html += listButton("Usuń", "delete", id, "danger");
        }

        if (MODULE === "rozkazy" || MODULE === "dokumenty") {
            html += listButton("Pobierz PDF", "pdf", id);
        }

        html += `</div><div class="detail-content">`;

        if (MODULE === "zastepy") {
            html += await detailZastepy(id);
        }

        else if (MODULE === "harcerze") {
            html += await detailHarcerze(id);
        }

        else if (MODULE === "sprawnosci") {
            html += await detailSprawnosci(id);
        }

        else if (MODULE === "proby") {
            html += await detailProby(id);
        }

        else if (MODULE === "rozkazy") {
            html += await detailRozkazy(id);
        }

        else if (MODULE === "magazyn") {
            html += await detailMagazyn(id);
        }

        else if (MODULE === "pomysly") {
            html += await detailPomysly(id);
        }

        else if (MODULE === "dokumenty") {
            html += await detailDokumenty(id);
        }

        else if (MODULE === "konspekty") {
            html += await detailKonspekty(id);
        }

        html += "</div>";

        $("module-detail").innerHTML = html;
        if (MODULE === "rozkazy") dopasujPodgladRozkazu();
    }

    function renderDetailPlaceholder() {
        $("module-detail").innerHTML = `
            <div class="module-detail-placeholder">
                Wybierz pozycję z listy, aby zobaczyć szczegóły.
            </div>
        `;
    }


    async function detailZastepy(id) {
        return `
            <h3>Dane zastępu</h3>
            ${objectRows(state.selected, ["listaZrealizowanychZbiorek"])}
        `;
    }

    async function detailHarcerze(id) {
        let charakterystyka = null;
        let zgody = [];
        let historia = [];

        try {
            charakterystyka = await api(`/api/harcerze/${id}/charakterystyka`);
        } catch (_) {}

        try {
            zgody = await api(`/api/harcerze/${id}/zgody`);
        } catch (_) {}

        try {
            historia = await api(`/api/harcerze/${id}/historia`);
        } catch (_) {}

        return `
            <h3>Dane harcerza</h3>
            ${objectRows(state.selected)}

            <div class="detail-section">
                <h3>Charakterystyka</h3>
                ${charakterystyka ? objectRows(charakterystyka) : "<p>Brak charakterystyki.</p>"}
                <button class="btn" data-action="character-edit" data-id="${id}">
                    Edytuj charakterystykę
                </button>
            </div>

            <div class="detail-section">
                <h3>Zgody (${zgody.length})</h3>
                ${zgody.map(z => `
                    <div class="sublist-item">
                        <div>
                            <strong>${esc(z.typ)}</strong>
                            <p>${esc(z.tresc || "")}</p>
                            <small>${z.dostarczona ? "Dostarczona" : "Niedostarczona"}</small>
                        </div>
                        <button class="small-action"
                                data-action="consent-toggle"
                                data-id="${esc(z.id)}"
                                data-value="${z.dostarczona ? "false" : "true"}">
                            ${z.dostarczona ? "Oznacz jako niedostarczoną" : "Oznacz jako dostarczoną"}
                        </button>
                    </div>
                `).join("") || "<p>Brak zgód.</p>"}

                <button class="btn" data-action="consent-add" data-id="${id}">
                    + Dodaj zgodę
                </button>
            </div>

            <div class="detail-section">
                <h3>Historia przynależności</h3>
                ${historia.map(h => `
                    <div class="sublist-item">
                        <strong>${esc(h.opis || "")}</strong>
                        <small>${esc(h.data || "")}</small>
                    </div>
                `).join("") || "<p>Brak historii.</p>"}

                <div class="detail-actions">
                    <button class="btn secondary" data-action="leave" data-id="${id}">
                        Zapisz odejście
                    </button>
                    <button class="btn secondary" data-action="return" data-id="${id}">
                        Zapisz powrót
                    </button>
                </div>
            </div>
        `;
    }

    async function detailSprawnosci(id) {
        return `
            <h3>Dane sprawności</h3>
            ${objectRows(state.selected)}

            <div class="detail-section">
                <h3>Akcje</h3>
                <button class="btn"
                        data-action="skill-assign"
                        data-id="${id}">
                    Przyznaj sprawność
                </button>

                <button class="btn secondary"
                        data-action="skill-link"
                        data-id="${id}">
                    Powiąż inną sprawność
                </button>
            </div>
        `;
    }

    async function detailProby(id) {
        const d = state.selected;

        let tasks = d.zadania || d.zadaniaNaProbe || [];

        if (!Array.isArray(tasks)) {
            tasks = [];
        }

        return `
            <h3>Informacje o próbie</h3>
            ${objectRows(d)}

            <div class="detail-section">
                <div class="detail-section-heading">
                    <h3>Zadania próby</h3>
                    <span>${tasks.length}</span>
                </div>

                ${tasks.map(t => `
                    <div class="task-card">
                        <strong>${esc(t.rodzajZadania || "Zadanie")}</strong>
                        <p>${esc(t.trescZadania || "")}</p>
                        <small>${esc(t.wyznacznikRealizacji || "")}</small>

                        <div class="detail-actions">
                            ${listButton("Zgłoś", "task-submit", t.id)}
                            ${listButton("Zatwierdź", "task-approve", t.id)}
                            ${listButton("Odrzuć", "task-reject", t.id)}
                            ${listButton("Usuń", "task-delete", t.id, "danger")}
                        </div>
                    </div>
                `).join("")}

                <button class="btn"
                        data-action="task-add"
                        data-id="${id}">
                    + Dodaj zadanie
                </button>
            </div>

            <div class="detail-section">
                <h3>Stan próby</h3>

                <button class="btn"
                        data-action="trial-end"
                        data-id="${id}"
                        data-value="true">
                    Zakończ pomyślnie
                </button>

                <button class="btn secondary"
                        data-action="trial-end"
                        data-id="${id}"
                        data-value="false">
                    Nieukończona
                </button>
            </div>
        `;
    }

    function dopasujPodgladRozkazu() {
        const wrap = document.querySelector("#module-detail .rozkaz-podglad-wrap");
        const frame = wrap?.querySelector("iframe.rozkaz-podglad");
        if (!wrap || !frame) return;

        const dopasuj = () => {
            const doc = frame.contentDocument;
            const szer = Math.max(doc?.documentElement?.scrollWidth || 0, 794);
            const wys = Math.max(
                doc?.documentElement?.scrollHeight || 0,
                doc?.body?.scrollHeight || 0,
                480
            );
            const skala = wrap.clientWidth / szer;

            frame.style.width = szer + "px";
            frame.style.height = wys + "px";
            frame.style.transformOrigin = "top left";
            frame.style.transform = "scale(" + skala + ")";
            wrap.style.height = Math.ceil(wys * skala) + "px";
        };

        frame.addEventListener("load", dopasuj);
        window.addEventListener("resize", dopasuj);
    }

    async function detailRozkazy(id) {
        return `
        <div class="rozkaz-podglad-wrap">
            <iframe class="rozkaz-podglad"
                    title="Podgląd rozkazu"
                    src="/api/rozkazy/${encodeURIComponent(id)}/podglad"></iframe>
        </div>

        <div class="detail-section">
            <h3>Powiązania</h3>
            <button class="btn secondary" data-action="order-skill" data-id="${id}">
                Powiąż sprawność
            </button>
            <button class="btn secondary" data-action="order-trial" data-id="${id}">
                Powiąż próbę
            </button>
        </div>
    `;
    }

    async function detailMagazyn(id) {
        let items = [];
        let keys = [];

        try {
            items = await api(`/api/magazyn/${id}/przedmioty`);
        } catch (_) {}

        try {
            keys = await api(`/api/magazyn/${id}/klucze`);
        } catch (_) {}

        return `
            <h3>Dane magazynu</h3>
            ${objectRows(state.selected)}

            <div class="detail-section">
                <h3>Wyposażenie (${items.length})</h3>

                ${items.map(x => `
                    <div class="sublist-item">
                        <div>
                            <strong>${esc(x.nazwa)}</strong>
                            <span>${esc(x.kategoria || "")}</span>
                            <span>${esc(x.opisMiejsca || "")}</span>
                        </div>

                        <button class="small-action danger"
                                data-action="item-delete"
                                data-id="${esc(x.id)}">
                            Usuń
                        </button>
                    </div>
                `).join("")}

                <button class="btn"
                        data-action="item-add"
                        data-id="${id}">
                    + Dodaj przedmiot
                </button>

                <button class="btn secondary"
                        data-action="inventory"
                        data-id="${id}">
                    Spis z natury
                </button>
            </div>

            <div class="detail-section">
                <h3>Osoby posiadające klucze (${keys.length})</h3>

                ${keys.map(k => `
                    <div class="sublist-item">
                        <strong>${esc(k.username || k.userId)}</strong>
                        <button class="small-action danger"
                                data-action="key-remove"
                                data-magazyn="${id}"
                                data-id="${esc(k.userId)}">
                            Odbierz klucz
                        </button>
                    </div>
                `).join("")}

                <button class="btn"
                        data-action="key-add"
                        data-id="${id}">
                    + Nadaj klucz
                </button>
            </div>
        `;
    }

    async function detailPomysly(id) {
        const p = state.selected || {};
        const rodzaj = rodzajPomyslu(p.priorytet);
        let skills = [];
        let zastepy = [];
        try { skills = await api(`/api/pomysly/${id}/sprawnosci`); } catch (_) {}
        try { zastepy = await api(`/api/pomysly/${id}/zastepy`); } catch (_) {}

        const fakty = [
            ["Rodzaj", rodzaj.nazwa.replace(/e$/, "y")],
            ["Dziedzina", p.dziedzina],
            ["Dział", p.dzial],
            ["Zalecany okres", p.zalecanyOkres],
            ["Czas", p.przewidywanyCzas ? p.przewidywanyCzas + " min" : null]
        ].filter(([, v]) => v);

        return `
            <div class="koszyk-fakty">
                ${fakty.map(([k, v]) => `
                    <div><span>${esc(k)}</span><strong>${esc(v)}</strong></div>
                `).join("")}
            </div>
            <h3>Treść pomysłu</h3>
            <div class="koszyk-tresc">${p.tresc ? esc(p.tresc) : "Brak opisu. Tu wklejasz przebieg zbiórki, opis gry albo konspekt."}</div>
            <div class="detail-section">
                <h3>Realizacja w zastępach</h3>
                ${zastepy.length ? `<div class="koszyk-realizacje">${zastepy.map(z => `
                    <div class="koszyk-realizacja">
                        <span>${esc(z.nazwa)}</span>
                        <button type="button"
                                class="koszyk-stan ${z.zrealizowany ? "tak" : "nie"}"
                                data-action="idea-zastep"
                                data-id="${esc(id)}"
                                data-zastep="${esc(z.id)}"
                                data-stan="${z.zrealizowany ? "tak" : "nie"}">${z.zrealizowany ? "Tak" : "Nie"}</button>
                    </div>
                `).join("")}</div>` : "<p>Najpierw dodaj zastęp.</p>"}
            </div>
            <div class="detail-section">
                <h3>Powiązane sprawności</h3>
                ${skills.map(s => `<div class="sublist-item"><strong>${esc(s.nazwa)}</strong></div>`).join("")
        || "<p>Brak powiązanych sprawności.</p>"}
                <button class="btn" data-action="idea-skills" data-id="${id}">Ustaw sprawności</button>
            </div>
        `;
    }

    async function detailDokumenty(id) {
        const d = state.selected;
        if (!d) return "<p>Brak danych dokumentu.</p>";

        const autor = d.utworzonyPrzezUsername || "—";
        const utworzono = fmtDateTime(d.createdAt);
        const zmieniono = fmtDateTime(d.updatedAt);

        return `
            <h3>Dokument</h3>
            <div class="detail-row">
                <span>Tytuł</span>
                <strong>${esc(d.tytul || "—")}</strong>
            </div>
            <div class="detail-row">
                <span>Typ</span>
                <strong>${esc(d.typ || "—")}</strong>
            </div>
            <div class="detail-row">
                <span>Autor</span>
                <strong>${esc(autor)}</strong>
            </div>
            <div class="detail-row">
                <span>Utworzono</span>
                <strong>${esc(utworzono)}</strong>
            </div>
            <div class="detail-row">
                <span>Zmieniono</span>
                <strong>${esc(zmieniono)}</strong>
            </div>

            <div class="detail-section">
                <h3>Treść</h3>
                <div class="document-preview">
                    ${sanitizeDocumentPreview(d.trescHtml) || "<p>Brak treści.</p>"}
                </div>
            </div>
        `;
    }

    /** Data i godzina po polsku (bez „Z” z ISO) */
    function fmtDateTime(iso) {
        if (!iso) return "—";
        try {
            return new Date(iso).toLocaleString("pl-PL", {
                day: "2-digit",
                month: "2-digit",
                year: "numeric",
                hour: "2-digit",
                minute: "2-digit"
            });
        } catch {
            return String(iso);
        }
    }

    function sanitizeDocumentPreview(html) {
        if (!html) return "";
        return html
            .replace(/<span[^>]*class="[^"]*doc-img-toolbar[^"]*"[^>]*>[\s\S]*?<\/span>/gi, "")
            .replace(/<span[^>]*class="[^"]*doc-img-handle[^"]*"[^>]*>[\s\S]*?<\/span>/gi, "")
            // zostaw <img> z wrappera, usuń tylko opakowanie contenteditable
            .replace(/<span([^>]*class="[^"]*doc-img-wrap[^"]*"[^>]*)>/gi, "<span$1>")
            .replace(/\scontenteditable="[^"]*"/gi, "");
    }

    async function detailKonspekty(id) {
        const d = state.selected;
        let materialy = [];

        try {
            materialy = await api(`/api/konspekty/${id}/materialy`);
        } catch (_) {}

        return `
            <h3>Konspekt</h3>
            ${objectRows(d)}

            <div class="detail-section">
                <h3>Decyzja kadry</h3>
                <button class="btn"
                        data-action="conspect-decision"
                        data-id="${id}"
                        data-status="ZATWIERDZONY">
                    Zatwierdź
                </button>
                <button class="btn secondary"
                        data-action="conspect-decision"
                        data-id="${id}"
                        data-status="DO_POPRAWY">
                    Do poprawy
                </button>
                <button class="btn danger"
                        data-action="conspect-decision"
                        data-id="${id}"
                        data-status="ODRZUCONY">
                    Odrzuć
                </button>
            </div>

            <div class="detail-section">
                <h3>Materiały (${materialy.length})</h3>
                ${materialy.map(m => `
                    <div class="sublist-item">
                        <div>
                            <strong>${esc(m.tytul)}</strong>
                            <span>${esc(m.typ || "")}</span>
                            <p>${esc(m.tresc || "")}</p>
                        </div>
                        <button class="small-action danger"
                                data-action="material-delete"
                                data-id="${esc(m.id)}">
                            Usuń
                        </button>
                    </div>
                `).join("") || "<p>Brak materiałów.</p>"}

                <button class="btn"
                        data-action="material-add"
                        data-id="${id}">
                    + Dodaj materiał
                </button>
            </div>
        `;
    }


    function renderPole(f, item) {
        const value = item ? (item[f.name] ?? "") : "";

        if (f.type === "checkbox") {
            return `
                <label class="module-checkbox">
                    <input type="checkbox"
                           id="field-${f.name}"
                           name="${f.name}"
                           ${value ? "checked" : ""}>
                    ${esc(f.label)}
                </label>
            `;
        }

        if (f.type === "select") {
            return `
                <label>
                    ${esc(f.label)}
                    <select id="field-${f.name}" name="${f.name}" class="form-control" ${f.required ? "required" : ""}>
                        ${(f.options || []).map(o => `
                            <option value="${esc(o.value)}"
                                ${String(value) === String(o.value) ? "selected" : ""}>
                                ${esc(o.label)}
                            </option>
                        `).join("")}
                    </select>
                </label>
            `;
        }

        if (f.textarea) {
            return `
                <label>
                    ${esc(f.label)}
                    <textarea id="field-${f.name}"
                              name="${f.name}"
                              class="form-control"
                              rows="4"
                              ${f.required ? "required" : ""}>${esc(value)}</textarea>
                </label>
            `;
        }

        return `
            <label>
                ${esc(f.label)}
                <input type="${f.type || "text"}"
                       id="field-${f.name}"
                       name="${f.name}"
                       class="form-control"
                       value="${esc(value)}"
                       ${f.required ? "required" : ""}>
            </label>
        `;
    }

    function openForm(item = null, customFields = null, customTitle = null) {
        if (MODULE === "dokumenty" && !customFields) {
            openDocumentEditor(item);
            return;
        }

        state.editingId = item ? getId(item) : null;

        const fields = customFields || config.fields;
        const title = customTitle || (state.editingId ? "Edytuj pozycję" : "Dodaj nową pozycję");

        const titleEl = $("modal-title");
        if (titleEl) titleEl.textContent = title;

        const fieldsContainer = $("module-form-fields");
        if (!fieldsContainer) {
            showAlert("Błąd formularza – brak elementu module-form-fields.", true);
            return;
        }

        const rozkazForm = MODULE === "rozkazy" && !customFields;
        const przed = [];
        const po = [];
        let poPodpisie = false;

        fields.forEach(f => {
            if (rozkazForm && f.name === "podpisInstruktora") {
                poPodpisie = true;
            }
            (poPodpisie ? po : przed).push(f);
        });

        if (rozkazForm) {
            const istniejace = item && Array.isArray(item.kategorie) ? item.kategorie : [];
            state.rozkazKategorieDraft = istniejace.map(c => ({
                clientId: "srv-" + c.id,
                id: c.id,
                nazwa: c.nazwa || "",
                tresc: c.tresc || ""
            }));
        }

        fieldsContainer.innerHTML =
            przed.map(f => renderPole(f, item)).join("")
            + (rozkazForm ? htmlBlokuKategorii() : "")
            + po.map(f => renderPole(f, item)).join("");

        if (rozkazForm) {
            podepnijKategorieWFormularzu();
        }

        $("module-modal")?.classList.remove("hidden");
    }

    function htmlBlokuKategorii() {
        return `
            <div class="detail-section">
                <div class="detail-section-heading">
                    <h3>Treść rozkazu</h3>
                </div>
                <div id="rozkaz-kategorie-lista">${htmlListyKategorii()}</div>
                <div class="document-category">
                    <input type="text"
                           id="kategoria-nazwa"
                           placeholder="Nazwa kategorii"
                           class="form-control">
                    <textarea id="kategoria-tresc"
                              placeholder="Treść kategorii"
                              rows="4"
                              class="form-control"></textarea>
                    <div class="detail-actions">
                        <button type="button" class="btn" id="kategoria-zapisz">
                            Zapisz kategorię
                        </button>
                        <button type="button" class="btn secondary" id="kategoria-anuluj">
                            Anuluj
                        </button>
                    </div>
                </div>
            </div>
        `;
    }

    function htmlListyKategorii() {
        return (state.rozkazKategorieDraft || []).map(c => `
            <div class="document-category">
                <strong>${esc(c.nazwa || "")}</strong>
                <p>${esc(c.tresc || "")}</p>
                <button type="button"
                        class="small-action danger"
                        data-draft-usun="${esc(c.clientId)}">
                    Usuń kategorię
                </button>
            </div>
        `).join("");
    }

    function odswiezListeKategorii() {
        const box = $("rozkaz-kategorie-lista");
        if (box) box.innerHTML = htmlListyKategorii();
    }

    function podepnijKategorieWFormularzu() {
        $("kategoria-zapisz")?.addEventListener("click", zapiszKategorieZFormularza);
        $("kategoria-anuluj")?.addEventListener("click", () => {
            const nazwa = $("kategoria-nazwa");
            const tresc = $("kategoria-tresc");
            if (nazwa) nazwa.value = "";
            if (tresc) tresc.value = "";
            $("kategoria-nazwa")?.focus();
        });
        $("rozkaz-kategorie-lista")?.addEventListener("click", async (event) => {
            const btn = event.target.closest("[data-draft-usun]");
            if (!btn) return;
            await usunKategorieZFormularza(btn.dataset.draftUsun);
        });
    }

    async function zapiszKategorieZFormularza() {
        const nazwa = ($("kategoria-nazwa")?.value || "").trim();
        const tresc = $("kategoria-tresc")?.value || "";
        if (!nazwa) {
            showAlert("Nazwa kategorii jest wymagana.", true);
            return;
        }

        try {
            if (state.editingId != null) {
                const saved = await api(`/api/rozkazy/${state.editingId}/kategorie`, {
                    method: "POST",
                    ...jsonBody({
                        nazwa,
                        tresc,
                        kolejnosc: state.rozkazKategorieDraft.length
                    })
                });
                state.rozkazKategorieDraft.push({
                    clientId: "srv-" + saved.id,
                    id: saved.id,
                    nazwa: saved.nazwa || nazwa,
                    tresc: saved.tresc || tresc
                });
                if (state.selected) {
                    state.selected.kategorie = state.rozkazKategorieDraft
                        .filter(k => k.id)
                        .map(k => ({ id: k.id, nazwa: k.nazwa, tresc: k.tresc }));
                }
            } else {
                state.rozkazKategorieDraft.push({
                    clientId: "tmp-" + Date.now(),
                    id: null,
                    nazwa,
                    tresc
                });
            }

            $("kategoria-nazwa").value = "";
            $("kategoria-tresc").value = "";
            odswiezListeKategorii();
            $("kategoria-nazwa")?.focus();
        } catch (e) {
            showAlert(e.message, true);
        }
    }

    async function usunKategorieZFormularza(clientId) {
        const k = (state.rozkazKategorieDraft || []).find(x => x.clientId === clientId);
        if (!k) return;
        if (!confirm("Usunąć kategorię?")) return;

        try {
            if (k.id) {
                await api(`/api/rozkazy/kategorie/${k.id}`, { method: "DELETE" });
            }
            state.rozkazKategorieDraft = state.rozkazKategorieDraft.filter(x => x.clientId !== clientId);
            if (state.selected && Array.isArray(state.selected.kategorie)) {
                state.selected.kategorie = state.selected.kategorie.filter(c => c.id !== k.id);
            }
            odswiezListeKategorii();
        } catch (e) {
            showAlert(e.message, true);
        }
    }

    function closeForm() {
        $("module-modal")?.classList.add("hidden");
        state.editingId = null;
        state.rozkazKategorieDraft = [];
        $("module-form").onsubmit = saveForm;
    }

    function readForm(fields) {
        const data = {};

        fields.forEach(f => {
            const el = $(`field-${f.name}`);
            if (!el) return;

            if (f.type === "checkbox") {
                data[f.name] = el.checked;
            } else if (f.type === "number") {
                data[f.name] = el.value === "" ? null : Number(el.value);
            } else {
                data[f.name] = el.value;
            }
        });

        return data;
    }

    async function saveForm(e) {
        e.preventDefault();
        if (saveForm.busy) return;
        saveForm.busy = true;

        const fields = config.fields;
        const body = readForm(fields);

        try {
            let url = config.endpoint;
            let method = "POST";
            const isCreating = state.editingId === null;

            if (!isCreating) {
                method = "PUT";
                url += "/" + state.editingId;
            }

            if (MODULE === "rozkazy") {
                delete body.tresc;
            }

            const saved = await api(url, {
                method,
                ...jsonBody(body)
            });

            let idPoZapisie = state.editingId;

            if (MODULE === "rozkazy") {
                const niedokonczona = ($("kategoria-nazwa")?.value || "").trim();
                if (niedokonczona) {
                    state.rozkazKategorieDraft.push({
                        clientId: "tmp-" + Date.now(),
                        id: null,
                        nazwa: niedokonczona,
                        tresc: $("kategoria-tresc")?.value || ""
                    });
                }

                const newId = saved?.id ?? state.editingId;
                idPoZapisie = newId;

                if (newId != null) {
                    let kolejnosc = (state.rozkazKategorieDraft || []).filter(k => k.id).length;
                    for (const k of state.rozkazKategorieDraft || []) {
                        if (k.id) continue;
                        await api(`/api/rozkazy/${newId}/kategorie`, {
                            method: "POST",
                            ...jsonBody({ nazwa: k.nazwa, tresc: k.tresc, kolejnosc: kolejnosc++ })
                        });
                    }
                }
            }

            const wasEditing = !isCreating;

            closeForm();
            await load();

            if (idPoZapisie != null && (wasEditing || MODULE === "rozkazy")) {
                await selectItem(idPoZapisie);
            }

            showAlert("Zapisano.");

        } catch (err) {
            showAlert(err.message, true);
        }
        finally {
            saveForm.busy = false;
        }
    }


    const DOC_FONT_SIZES = [10, 11, 12, 14, 16, 18, 20, 21, 22, 24, 28, 32, 36, 48];

    const DOC_FONTS = [
        { name: "Arial", css: "Arial, Helvetica, sans-serif" },
        { name: "Times New Roman", css: "\"Times New Roman\", Times, serif" },
        { name: "Georgia", css: "Georgia, serif" },
        { name: "Verdana", css: "Verdana, Geneva, sans-serif" },
        { name: "Tahoma", css: "Tahoma, Geneva, sans-serif" },
        { name: "Trebuchet MS", css: "\"Trebuchet MS\", Helvetica, sans-serif" },
        { name: "Courier New", css: "\"Courier New\", Courier, monospace" },
        { name: "Comic Sans MS", css: "\"Comic Sans MS\", cursive" },
        { name: "Calibri", css: "Calibri, Candara, Segoe, sans-serif" },
        { name: "Garamond", css: "Garamond, \"Palatino Linotype\", serif" },
        { name: "Roboto", css: "Roboto, Arial, sans-serif" },
        { name: "Open Sans", css: "\"Open Sans\", Arial, sans-serif" }
    ];

    // Małe ikony SVG (styl Material / Docs)
    const ICO = {
        undo: '<svg viewBox="0 0 24 24"><path d="M12.5 8c-2.65 0-5.05.99-6.9 2.6L2 7v9h9l-3.62-3.62c1.39-1.16 3.16-1.88 5.12-1.88 3.54 0 6.55 2.31 7.6 5.5l2.37-.78C21.08 11.03 17.15 8 12.5 8z"/></svg>',
        redo: '<svg viewBox="0 0 24 24"><path d="M18.4 10.6C16.55 8.99 14.15 8 11.5 8c-4.65 0-8.58 3.03-9.96 7.22l2.36.78c1.05-3.19 4.05-5.5 7.6-5.5 1.95 0 3.73.72 5.12 1.88L13 16h9V7l-3.6 3.6z"/></svg>',
        bold: '<svg viewBox="0 0 24 24"><path d="M15.6 10.79c.97-.67 1.65-1.77 1.65-2.79 0-2.26-1.75-4-4-4H7v14h7.04c2.09 0 3.71-1.7 3.71-3.79 0-1.52-.86-2.82-2.15-3.42zM10 6.5h3c.83 0 1.5.67 1.5 1.5s-.67 1.5-1.5 1.5h-3v-3zm3.5 9H10v-3h3.5c.83 0 1.5.67 1.5 1.5s-.67 1.5-1.5 1.5z"/></svg>',
        italic: '<svg viewBox="0 0 24 24"><path d="M10 4v3h2.21l-3.42 8H6v3h8v-3h-2.21l3.42-8H18V4z"/></svg>',
        underline: '<svg viewBox="0 0 24 24"><path d="M12 17c3.31 0 6-2.69 6-6V3h-2.5v8c0 1.93-1.57 3.5-3.5 3.5S8.5 12.93 8.5 11V3H6v8c0 3.31 2.69 6 6 6zm-7 2v2h14v-2H5z"/></svg>',
        strike: '<svg viewBox="0 0 24 24"><path d="M10 19h4v-3h-4v3zM5 4v3h5v3h4V7h5V4H5zM3 14h18v-2H3v2z"/></svg>',
        link: '<svg viewBox="0 0 24 24"><path d="M3.9 12c0-1.71 1.39-3.1 3.1-3.1h4V7H7c-2.76 0-5 2.24-5 5s2.24 5 5 5h4v-1.9H7c-1.71 0-3.1-1.39-3.1-3.1zM8 13h8v-2H8v2zm9-6h-4v1.9h4c1.71 0 3.1 1.39 3.1 3.1s-1.39 3.1-3.1 3.1h-4V17h4c2.76 0 5-2.24 5-5s-2.24-5-5-5z"/></svg>',
        unlink: '<svg viewBox="0 0 24 24"><path d="M17 7h-4v1.9h4c1.71 0 3.1 1.39 3.1 3.1 0 1.43-.98 2.63-2.31 2.98l1.46 1.46C20.88 15.61 22 13.95 22 12c0-2.76-2.24-5-5-5zm-1 4h-2.19l2 2H16v-2zM2 4.27l3.11 3.11C3.29 8.12 2 9.91 2 12c0 2.76 2.24 5 5 5h4v-1.9H7c-1.71 0-3.1-1.39-3.1-3.1 0-1.59 1.21-2.9 2.76-3.07L8.73 11H8v2h2.73L13 15.27V17h1.73l4.99 5L21 20.73 3.27 3 2 4.27z"/></svg>',
        image: '<svg viewBox="0 0 24 24"><path d="M21 19V5c0-1.1-.9-2-2-2H5c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h14c1.1 0 2-.9 2-2zM8.5 13.5l2.5 3.01L14.5 12l4.5 6H5l3.5-4.5z"/></svg>',
        hr: '<svg viewBox="0 0 24 24"><path d="M4 11h16v2H4z"/></svg>',
        alignLeft: '<svg viewBox="0 0 24 24"><path d="M15 15H3v2h12v-2zm0-8H3v2h12V7zM3 13h18v-2H3v2zm0 8h18v-2H3v2zM3 3v2h18V3H3z"/></svg>',
        alignCenter: '<svg viewBox="0 0 24 24"><path d="M7 15v2h10v-2H7zm-4 6h18v-2H3v2zm0-8h18v-2H3v2zm4-6v2h10V7H7zM3 3v2h18V3H3z"/></svg>',
        alignRight: '<svg viewBox="0 0 24 24"><path d="M3 21h18v-2H3v2zm6-4h12v-2H9v2zm-6-4h18v-2H3v2zm6-4h12V7H9v2zM3 3v2h18V3H3z"/></svg>',
        alignJustify: '<svg viewBox="0 0 24 24"><path d="M3 21h18v-2H3v2zm0-4h18v-2H3v2zm0-4h18v-2H3v2zm0-4h18V7H3v2zm0-6v2h18V3H3z"/></svg>',
        listUl: '<svg viewBox="0 0 24 24"><path d="M4 10.5c-.83 0-1.5.67-1.5 1.5s.67 1.5 1.5 1.5 1.5-.67 1.5-1.5-.67-1.5-1.5-1.5zm0-6c-.83 0-1.5.67-1.5 1.5S3.17 7.5 4 7.5 5.5 6.83 5.5 6 4.83 4.5 4 4.5zm0 12c-.83 0-1.5.68-1.5 1.5s.68 1.5 1.5 1.5 1.5-.68 1.5-1.5-.67-1.5-1.5-1.5zM7 19h14v-2H7v2zm0-6h14v-2H7v2zm0-8v2h14V5H7z"/></svg>',
        listOl: '<svg viewBox="0 0 24 24"><path d="M2 17h2v.5H3v1h1v.5H2v1h3v-4H2v1zm1-9h1V4H2v1h1v3zm-1 3h1.8L2 13.1v.9h3v-1H3.2L5 10.9V10H2v1zm5-6v2h14V5H7zm0 14h14v-2H7v2zm0-6h14v-2H7v2z"/></svg>',
        indent: '<svg viewBox="0 0 24 24"><path d="M3 21h18v-2H3v2zM3 8v8l4-4-4-4zm8 9h10v-2H11v2zM3 3v2h18V3H3zm8 6h10V7H11v2zm0 4h10v-2H11v2z"/></svg>',
        outdent: '<svg viewBox="0 0 24 24"><path d="M11 17h10v-2H11v2zm-8-5l4 4V8l-4 4zm0 9h18v-2H3v2zM3 3v2h18V3H3zm8 6h10V7H11v2zm0 4h10v-2H11v2z"/></svg>',
        clear: '<svg viewBox="0 0 24 24"><path d="M12.65 5.73l3.62 6.26L19.5 5.73H12.65zM6.5 5.73L3.5 11h3.59l1.5-2.6 1.5 2.6h3.59l-3-5.27H6.5zM3 18h18v2H3z"/></svg>'
    };

    function ensureDocumentEditor() {
        if ($("document-editor")) return;

        const fontOptions = DOC_FONTS.map(f =>
            `<option value="${f.css.replace(/"/g, "&quot;")}" style="font-family:${f.css}">${f.name}</option>`
        ).join("");

        document.body.insertAdjacentHTML("beforeend", `
            <div id="document-editor" class="document-editor hidden">
                <div class="document-editor-topbar">
                    <div class="document-editor-fields">
                        <input type="text" id="doc-ed-tytul" class="document-editor-title"
                               placeholder="Tytuł dokumentu" autocomplete="off">
                        <select id="doc-ed-typ">
                            ${COMMON_TYPES.map(t => `<option value="${t}">${t}</option>`).join("")}
                        </select>
                    </div>
                    <div class="document-editor-actions">
                        <button type="button" class="btn secondary" id="doc-ed-cancel">Anuluj</button>
                        <button type="button" class="btn" id="doc-ed-save">Zapisz dokument</button>
                    </div>
                </div>

                <div class="document-editor-toolbar" id="doc-ed-toolbar">
                    <div class="tb-group">
                        <button type="button" data-cmd="undo" title="Cofnij (Ctrl+Z)">${ICO.undo}</button>
                        <button type="button" data-cmd="redo" title="Ponów (Ctrl+Y)">${ICO.redo}</button>
                    </div>
                    <span class="tb-sep"></span>

                    <div class="tb-group">
                        <select class="tb-select style-select" id="doc-ed-block" title="Styl tekstu">
                            <option value="P">Zwykły tekst</option>
                            <option value="H1">Nagłówek 1</option>
                            <option value="H2">Nagłówek 2</option>
                            <option value="H3">Nagłówek 3</option>
                            <option value="H4">Nagłówek 4</option>
                        </select>
                    </div>

                    <div class="tb-group">
                        <select class="tb-select font-select" id="doc-ed-font" title="Czcionka">
                            ${fontOptions}
                        </select>
                    </div>

                    <div class="tb-group">
                        <div class="tb-size-wrap" title="Rozmiar czcionki">
                            <button type="button" id="doc-ed-size-minus" title="Zmniejsz">−</button>
                            <input type="text" id="doc-ed-size" value="11" maxlength="3" inputmode="numeric">
                            <button type="button" id="doc-ed-size-plus" title="Zwiększ">+</button>
                        </div>
                    </div>
                    <span class="tb-sep"></span>

                    <div class="tb-group">
                        <button type="button" data-cmd="bold" title="Pogrubienie (Ctrl+B)">${ICO.bold}</button>
                        <button type="button" data-cmd="italic" title="Kursywa (Ctrl+I)">${ICO.italic}</button>
                        <button type="button" data-cmd="underline" title="Podkreślenie (Ctrl+U)">${ICO.underline}</button>
                        <button type="button" data-cmd="strikeThrough" title="Przekreślenie">${ICO.strike}</button>
                    </div>

                    <div class="tb-group">
                        <div class="tb-color" title="Kolor tekstu">
                            <span class="tb-color-letter">A</span>
                            <span class="tb-color-swatch" id="doc-ed-color-swatch" style="background:#000"></span>
                            <input type="color" id="doc-ed-color" value="#000000">
                        </div>
                        <div class="tb-color" title="Kolor tła">
                            <span class="tb-color-letter" style="font-size:11px;top:6px;">▮</span>
                            <span class="tb-color-swatch" id="doc-ed-bg-swatch" style="background:#ffe566"></span>
                            <input type="color" id="doc-ed-bgcolor" value="#ffe566">
                        </div>
                    </div>
                    <span class="tb-sep"></span>

                    <div class="tb-group">
                        <button type="button" id="doc-ed-link" title="Wstaw link (Ctrl+K)">${ICO.link}</button>
                        <button type="button" id="doc-ed-image" title="Wstaw obraz">${ICO.image}</button>
                        <button type="button" data-cmd="insertHorizontalRule" title="Linia pozioma">${ICO.hr}</button>
                    </div>
                    <span class="tb-sep"></span>

                    <div class="tb-group">
                        <button type="button" data-cmd="justifyLeft" title="Do lewej">${ICO.alignLeft}</button>
                        <button type="button" data-cmd="justifyCenter" title="Do środka">${ICO.alignCenter}</button>
                        <button type="button" data-cmd="justifyRight" title="Do prawej">${ICO.alignRight}</button>
                        <button type="button" data-cmd="justifyFull" title="Justowanie">${ICO.alignJustify}</button>
                    </div>
                    <span class="tb-sep"></span>

                    <div class="tb-group">
                        <button type="button" data-cmd="insertUnorderedList" title="Lista punktowana">${ICO.listUl}</button>
                        <button type="button" data-cmd="insertOrderedList" title="Lista numerowana">${ICO.listOl}</button>
                        <button type="button" data-cmd="outdent" title="Zmniejsz wcięcie">${ICO.outdent}</button>
                        <button type="button" data-cmd="indent" title="Zwiększ wcięcie (Tab)">${ICO.indent}</button>
                    </div>
                    <span class="tb-sep"></span>

                    <div class="tb-group">
                        <button type="button" data-cmd="removeFormat" title="Wyczyść formatowanie">${ICO.clear}</button>
                        <button type="button" id="doc-ed-remove-link" title="Usuń link">${ICO.unlink}</button>
                    </div>

                    <input type="file" id="doc-ed-image-input" accept="image/*" style="display:none">
                </div>

                <div class="document-editor-page">
                    <div id="doc-ed-body" class="document-editor-body"
                         contenteditable="true" spellcheck="true"></div>
                </div>
            </div>
        `);

        const body = $("doc-ed-body");

        $("document-editor").querySelectorAll("[data-cmd]").forEach(btn => {
            btn.addEventListener("click", (e) => {
                e.preventDefault();
                body.focus();
                document.execCommand(btn.dataset.cmd, false, btn.dataset.value || null);
                body.focus();
            });
        });

        $("doc-ed-block").addEventListener("change", (e) => {
            const v = e.target.value;
            if (!v) return;
            body.focus();
            document.execCommand("formatBlock", false, v);
        });

        $("doc-ed-font").addEventListener("change", (e) => {
            body.focus();
            document.execCommand("fontName", false, e.target.value);
            body.focus();
        });

        function applyFontSizePx(px) {
            px = Math.max(8, Math.min(72, parseInt(px, 10) || 11));
            $("doc-ed-size").value = "13";
            body.focus();
            document.execCommand("fontSize", false, "3");
            body.querySelectorAll('font[size="3"]').forEach(el => {
                el.removeAttribute("size");
                el.style.fontSize = px + "pt";
            });
            body.focus();
        }

        function stepSize(dir) {
            const cur = parseInt($("doc-ed-size").value, 10) || 11;
            const i = DOC_FONT_SIZES.indexOf(cur);
            if (dir < 0) {
                if (i > 0) applyFontSizePx(DOC_FONT_SIZES[i - 1]);
                else {
                    const s = [...DOC_FONT_SIZES].reverse().find(x => x < cur);
                    applyFontSizePx(s || Math.max(8, cur - 1));
                }
            } else {
                if (i >= 0 && i < DOC_FONT_SIZES.length - 1) applyFontSizePx(DOC_FONT_SIZES[i + 1]);
                else {
                    const s = DOC_FONT_SIZES.find(x => x > cur);
                    applyFontSizePx(s || cur + 1);
                }
            }
        }

        $("doc-ed-size-minus").addEventListener("click", () => stepSize(-1));
        $("doc-ed-size-plus").addEventListener("click", () => stepSize(1));
        $("doc-ed-size").addEventListener("change", () => applyFontSizePx($("doc-ed-size").value));
        $("doc-ed-size").addEventListener("keydown", (e) => {
            if (e.key === "Enter") {
                e.preventDefault();
                applyFontSizePx($("doc-ed-size").value);
            }
        });

        $("doc-ed-color").addEventListener("input", (e) => {
            $("doc-ed-color-swatch").style.background = e.target.value;
            body.focus();
            document.execCommand("foreColor", false, e.target.value);
        });
        $("doc-ed-bgcolor").addEventListener("input", (e) => {
            $("doc-ed-bg-swatch").style.background = e.target.value;
            body.focus();
            try { document.execCommand("hiliteColor", false, e.target.value); }
            catch (_) { document.execCommand("backColor", false, e.target.value); }
        });

        $("doc-ed-link").addEventListener("click", () => {
            const url = prompt("Adres linku (https://...):", "https://");
            if (!url) return;
            body.focus();
            document.execCommand("createLink", false, url);
        });
        $("doc-ed-remove-link").addEventListener("click", () => {
            body.focus();
            document.execCommand("unlink", false, null);
        });

        $("doc-ed-image").addEventListener("click", () => $("doc-ed-image-input").click());
        $("doc-ed-image-input").addEventListener("change", async (e) => {
            const file = e.target.files?.[0];
            if (!file) return;
            e.target.value = "";
            const formData = new FormData();
            formData.append("plik", file);
            try {
                const res = await fetch("/api/pliki", {
                    method: "POST", body: formData, credentials: "include"
                });
                if (!res.ok) {
                    const err = await res.json().catch(() => ({}));
                    throw new Error(err.message || "Nie udało się wgrać pliku");
                }
                const data = await res.json();
                body.focus();
                document.execCommand("insertHTML", false,
                    buildResizableImageHtml(`/api/pliki/${data.plik}`, 480));
                wireImageControls(body);
            } catch (err) {
                showAlert("Błąd wgrywania zdjęcia: " + err.message, true);
            }
        });

        body.addEventListener("click", (ev) => {
            const wrap = ev.target.closest(".doc-img-wrap");
            body.querySelectorAll(".doc-img-wrap.selected")
                .forEach(w => w.classList.remove("selected"));
            if (wrap) {
                wrap.classList.add("selected");
                ev.preventDefault();
            }
        });
        body.addEventListener("input", () => wireImageControls(body));

        body.addEventListener("keydown", (ev) => {
            if (ev.key === "Tab") {
                ev.preventDefault();
                body.focus();
                if (ev.shiftKey) document.execCommand("outdent", false, null);
                else {
                    if (!document.execCommand("indent", false, null)) {
                        document.execCommand("insertText", false, "\t");
                    }
                }
                return;
            }
            if (ev.ctrlKey || ev.metaKey) {
                const k = ev.key.toLowerCase();
                if (k === "b") { ev.preventDefault(); document.execCommand("bold"); }
                else if (k === "i") { ev.preventDefault(); document.execCommand("italic"); }
                else if (k === "u") { ev.preventDefault(); document.execCommand("underline"); }
                else if (k === "k") { ev.preventDefault(); $("doc-ed-link").click(); }
            }
            if (ev.key === "Backspace" || ev.key === "Delete") {
                const sel = body.querySelector(".doc-img-wrap.selected");
                if (sel) { sel.remove(); ev.preventDefault(); }
            }
        });

        $("doc-ed-cancel").addEventListener("click", closeDocumentEditor);
        $("doc-ed-save").addEventListener("click", saveDocumentEditor);
    }

    function buildResizableImageHtml(url, widthPx) {
        const w = widthPx || 480;
        return (
            `<span class="doc-img-wrap" contenteditable="false" data-align="inline" style="width:${w}px;max-width:100%;">` +
            `<img src="${url}" alt="" style="width:100%;height:auto;display:block;">` +
            `<span class="doc-img-handle nw" data-dir="nw"></span>` +
            `<span class="doc-img-handle ne" data-dir="ne"></span>` +
            `<span class="doc-img-handle sw" data-dir="sw"></span>` +
            `<span class="doc-img-handle se" data-dir="se"></span>` +
            `<span class="doc-img-toolbar">` +
            `<button type="button" data-img-align="left" title="Do lewej">⬅</button>` +
            `<button type="button" data-img-align="center" title="Wyśrodkuj">↔</button>` +
            `<button type="button" data-img-align="right" title="Do prawej">➡</button>` +
            `<button type="button" data-img-align="inline" title="W tekście">▢</button>` +
            `<button type="button" data-img-delete title="Usuń">✕</button>` +
            `</span></span>`
        );
    }

    function wireImageControls(root) {
        if (!root) return;

        root.querySelectorAll("img").forEach(img => {
            if (img.closest(".doc-img-wrap")) return;
            const wrap = document.createElement("span");
            wrap.className = "doc-img-wrap";
            wrap.contentEditable = "false";
            wrap.dataset.align = "inline";
            const w = img.getAttribute("width") || img.naturalWidth || 480;
            wrap.style.width = Math.min(Number(w) || 480, 700) + "px";
            wrap.style.maxWidth = "100%";
            img.style.width = "100%";
            img.style.height = "auto";
            img.style.display = "block";
            img.removeAttribute("width");
            img.removeAttribute("height");
            img.parentNode.insertBefore(wrap, img);
            wrap.appendChild(img);
            ["nw", "ne", "sw", "se"].forEach(dir => {
                const h = document.createElement("span");
                h.className = "doc-img-handle " + dir;
                h.dataset.dir = dir;
                wrap.appendChild(h);
            });
            const tb = document.createElement("span");
            tb.className = "doc-img-toolbar";
            tb.innerHTML =
                `<button type="button" data-img-align="left" title="Do lewej">⬅</button>` +
                `<button type="button" data-img-align="center" title="Wyśrodkuj">↔</button>` +
                `<button type="button" data-img-align="right" title="Do prawej">➡</button>` +
                `<button type="button" data-img-align="inline" title="W tekście">▢</button>` +
                `<button type="button" data-img-delete title="Usuń">✕</button>`;
            wrap.appendChild(tb);
        });

        root.querySelectorAll(".doc-img-handle").forEach(handle => {
            if (handle.dataset.wired) return;
            handle.dataset.wired = "1";
            handle.addEventListener("mousedown", (ev) => {
                ev.preventDefault();
                ev.stopPropagation();
                const wrap = handle.closest(".doc-img-wrap");
                if (!wrap) return;
                const startX = ev.clientX;
                const startW = wrap.getBoundingClientRect().width;
                const dir = handle.dataset.dir || "se";
                function onMove(e) {
                    let dx = e.clientX - startX;
                    if (dir === "nw" || dir === "sw") dx = -dx;
                    wrap.style.width = Math.max(80, Math.min(startW + dx, 760)) + "px";
                }
                function onUp() {
                    document.removeEventListener("mousemove", onMove);
                    document.removeEventListener("mouseup", onUp);
                }
                document.addEventListener("mousemove", onMove);
                document.addEventListener("mouseup", onUp);
            });
        });

        root.querySelectorAll(".doc-img-toolbar button").forEach(btn => {
            if (btn.dataset.wired) return;
            btn.dataset.wired = "1";
            btn.addEventListener("click", (ev) => {
                ev.preventDefault();
                ev.stopPropagation();
                const wrap = btn.closest(".doc-img-wrap");
                if (!wrap) return;
                if (btn.hasAttribute("data-img-delete")) {
                    wrap.remove();
                    return;
                }
                const align = btn.getAttribute("data-img-align");
                wrap.classList.remove("align-left", "align-right", "align-center");
                wrap.dataset.align = align || "inline";
                if (align === "left") wrap.classList.add("align-left");
                else if (align === "right") wrap.classList.add("align-right");
                else if (align === "center") wrap.classList.add("align-center");
            });
        });
    }

    function openDocumentEditor(item) {
        ensureDocumentEditor();
        state.editingId = item ? getId(item) : null;
        $("doc-ed-tytul").value = item?.tytul || "";
        $("doc-ed-typ").value = item?.typ || "INNY";
        const body = $("doc-ed-body");
        body.innerHTML = item?.trescHtml || "<p><br></p>";
        wireImageControls(body);
        $("document-editor").classList.remove("hidden");
        document.body.classList.add("document-editor-open");
        $("doc-ed-tytul").focus();
    }

    function closeDocumentEditor() {
        $("document-editor")?.classList.add("hidden");
        document.body.classList.remove("document-editor-open");
        state.editingId = null;
    }

    function cleanHtmlForStorage(html) {
        if (!html) return "";

        const tmp = document.createElement("div");
        tmp.innerHTML = html;

        tmp.querySelectorAll(".doc-img-toolbar, .doc-img-handle").forEach(el => el.remove());

        tmp.querySelectorAll(".doc-img-wrap").forEach(wrap => {
            const img = wrap.querySelector("img");
            if (!img) {
                wrap.remove();
                return;
            }
            const w = wrap.style.width || img.style.width;
            if (w) {
                img.style.width = w;
                img.style.maxWidth = "100%";
                img.style.height = "auto";
            }
            img.removeAttribute("contenteditable");
            wrap.replaceWith(img);
        });

        tmp.querySelectorAll("span").forEach(sp => {
            if (!sp.textContent.trim() && !sp.querySelector("img")) sp.remove();
        });

        let out = tmp.innerHTML;

        out = out.replace(/[⬅➡↔←→⇄⇅⇤⇥▢□✕×✖]/g, "");

        out = out
            .replace(/&amp;nbsp;/gi, " ")
            .replace(/&amp;amp;/gi, "&amp;")
            .replace(/&nbsp;/gi, " ")
            .replace(/\u00a0/g, " ");

        out = out.replace(/[ \t]{2,}/g, " ");

        return out.trim();
    }

    async function saveDocumentEditor() {
        const tytul = $("doc-ed-tytul").value.trim();
        if (!tytul) {
            showAlert("Podaj tytuł dokumentu.", true);
            return;
        }

        const bodyEl = $("doc-ed-body");
        bodyEl.querySelectorAll(".doc-img-wrap.selected")
            .forEach(w => w.classList.remove("selected"));


        const trescHtml = cleanHtmlForStorage(bodyEl.innerHTML);

        const payload = {
            tytul,
            typ: $("doc-ed-typ").value,
            trescHtml
        };

        try {
            let url = config.endpoint;
            let method = "POST";
            if (state.editingId !== null) {
                method = "PUT";
                url += "/" + state.editingId;
            }
            await api(url, { method, ...jsonBody(payload) });
            const wasEditing = state.editingId !== null;
            const editedId = state.editingId;
            closeDocumentEditor();
            await load();
            if (wasEditing) await selectItem(editedId);
            showAlert("Dokument został zapisany.");
        } catch (e) {
            showAlert(e.message, true);
        }
    }

    /** HTML obrazka z uchwytami zmiany rozmiaru i paskiem wyrównania */
    function buildResizableImageHtml(url, widthPx) {
        const w = widthPx || 480;
        return `
            <span class="doc-img-wrap" contenteditable="false" data-align="inline" style="width:${w}px;max-width:100%;">
                <img src="${url}" alt="" style="width:100%;height:auto;display:block;">
                <span class="doc-img-handle nw" data-dir="nw"></span>
                <span class="doc-img-handle ne" data-dir="ne"></span>
                <span class="doc-img-handle sw" data-dir="sw"></span>
                <span class="doc-img-handle se" data-dir="se"></span>
                <span class="doc-img-toolbar">
                    <button type="button" data-img-align="left" title="Do lewej">⬅</button>
                    <button type="button" data-img-align="center" title="Wyśrodkuj">↔</button>
                    <button type="button" data-img-align="right" title="Do prawej">➡</button>
                    <button type="button" data-img-align="inline" title="W tekście">▢</button>
                    <button type="button" data-img-delete title="Usuń">✕</button>
                </span>
            </span>
        `.replace(/\n\s+/g, "");
    }

    /** Podpina drag-resize i przyciski wyrównania do wszystkich obrazków w edytorze */
    function wireImageControls(root) {
        if (!root) return;

        // stary format: goły <img> bez wrappera → owiń
        root.querySelectorAll("img").forEach(img => {
            if (img.closest(".doc-img-wrap")) return;
            const wrap = document.createElement("span");
            wrap.className = "doc-img-wrap";
            wrap.contentEditable = "false";
            wrap.dataset.align = "inline";
            const w = img.getAttribute("width") || img.naturalWidth || 480;
            wrap.style.width = Math.min(Number(w) || 480, 700) + "px";
            wrap.style.maxWidth = "100%";
            img.style.width = "100%";
            img.style.height = "auto";
            img.style.display = "block";
            img.removeAttribute("width");
            img.removeAttribute("height");
            img.parentNode.insertBefore(wrap, img);
            wrap.appendChild(img);
            ["nw","ne","sw","se"].forEach(dir => {
                const h = document.createElement("span");
                h.className = "doc-img-handle " + dir;
                h.dataset.dir = dir;
                wrap.appendChild(h);
            });
            const tb = document.createElement("span");
            tb.className = "doc-img-toolbar";
            tb.innerHTML = `
                <button type="button" data-img-align="left" title="Do lewej">⬅</button>
                <button type="button" data-img-align="center" title="Wyśrodkuj">↔</button>
                <button type="button" data-img-align="right" title="Do prawej">➡</button>
                <button type="button" data-img-align="inline" title="W tekście">▢</button>
                <button type="button" data-img-delete title="Usuń">✕</button>`;
            wrap.appendChild(tb);
        });

        // uchwyty – drag resize
        root.querySelectorAll(".doc-img-handle").forEach(handle => {
            if (handle.dataset.wired) return;
            handle.dataset.wired = "1";
            handle.addEventListener("mousedown", (ev) => {
                ev.preventDefault();
                ev.stopPropagation();
                const wrap = handle.closest(".doc-img-wrap");
                if (!wrap) return;
                const startX = ev.clientX;
                const startW = wrap.getBoundingClientRect().width;
                const dir = handle.dataset.dir || "se";

                function onMove(e) {
                    let dx = e.clientX - startX;
                    if (dir === "nw" || dir === "sw") dx = -dx;
                    let newW = Math.max(80, Math.min(startW + dx, 760));
                    wrap.style.width = newW + "px";
                }
                function onUp() {
                    document.removeEventListener("mousemove", onMove);
                    document.removeEventListener("mouseup", onUp);
                }
                document.addEventListener("mousemove", onMove);
                document.addEventListener("mouseup", onUp);
            });
        });

        // przyciski wyrównania / usuwania
        root.querySelectorAll(".doc-img-toolbar button").forEach(btn => {
            if (btn.dataset.wired) return;
            btn.dataset.wired = "1";
            btn.addEventListener("click", (ev) => {
                ev.preventDefault();
                ev.stopPropagation();
                const wrap = btn.closest(".doc-img-wrap");
                if (!wrap) return;

                if (btn.hasAttribute("data-img-delete")) {
                    wrap.remove();
                    return;
                }

                const align = btn.getAttribute("data-img-align");
                wrap.classList.remove("align-left", "align-right", "align-center");
                wrap.dataset.align = align || "inline";
                if (align === "left") wrap.classList.add("align-left");
                else if (align === "right") wrap.classList.add("align-right");
                else if (align === "center") wrap.classList.add("align-center");
            });
        });
    }

    function openDocumentEditor(item) {
        ensureDocumentEditor();

        state.editingId = item ? getId(item) : null;

        $("doc-ed-tytul").value = item?.tytul || "";
        $("doc-ed-typ").value = item?.typ || "INNY";

        const body = $("doc-ed-body");
        body.innerHTML = item?.trescHtml || "<p><br></p>";

        // upewnij się, że stare obrazki mają uchwyty
        wireImageControls(body);

        $("document-editor").classList.remove("hidden");
        document.body.classList.add("document-editor-open");

        $("doc-ed-tytul").focus();
    }

    function closeDocumentEditor() {
        $("document-editor")?.classList.add("hidden");
        document.body.classList.remove("document-editor-open");
        state.editingId = null;
    }

    async function saveDocumentEditor() {
        const tytul = $("doc-ed-tytul").value.trim();

        if (!tytul) {
            showAlert("Podaj tytuł dokumentu.", true);
            return;
        }

        // przed zapisem: zdejmij zaznaczenie z obrazków (klasy .selected)
        const bodyEl = $("doc-ed-body");
        bodyEl.querySelectorAll(".doc-img-wrap.selected").forEach(w => w.classList.remove("selected"));

        const body = {
            tytul,
            typ: $("doc-ed-typ").value,
            trescHtml: bodyEl.innerHTML.trim()
        };

        // Wklejanie obrazków z schowka (Ctrl+V)
        bodyEl.addEventListener("paste", async (ev) => {
            const items = ev.clipboardData && ev.clipboardData.items;
            if (!items) return;

            for (const item of items) {
                if (item.type && item.type.startsWith("image/")) {
                    ev.preventDefault();
                    const file = item.getAsFile();
                    if (!file) return;
                    try {
                        const fd = new FormData();
                        fd.append("plik", file, file.name || "wklejony.png");
                        const res = await fetch("/api/pliki", {
                            method: "POST",
                            body: fd,
                            credentials: "same-origin"
                        });
                        if (!res.ok) throw new Error("Upload nieudany");
                        const data = await res.json();
                        const url = data.url || data.sciezka || data.path || ("/api/pliki/" + (data.id || data.nazwa));
                        const html = typeof buildResizableImageHtml === "function"
                            ? buildResizableImageHtml(url, 320)
                            : `<img src="${url}" style="max-width:320px;height:auto;"/>`;
                        document.execCommand("insertHTML", false, html);
                        if (typeof wireImageControls === "function") wireImageControls(bodyEl);
                    } catch (e) {
                        showAlert("Nie udało się wkleić obrazka: " + e.message, true);
                    }
                    return;
                }
            }
            // zwykły tekst – czyść śmieci z Worda przy wklejeniu
            const text = ev.clipboardData.getData("text/html") || ev.clipboardData.getData("text/plain");
            if (text && text.includes("doc-img-toolbar")) {
                ev.preventDefault();
                const cleaned = typeof cleanHtmlForStorage === "function"
                    ? cleanHtmlForStorage(text)
                    : text;
                document.execCommand("insertHTML", false, cleaned);
            }
        });

        try {
            let url = config.endpoint;
            let method = "POST";

            if (state.editingId !== null) {
                method = "PUT";
                url += "/" + state.editingId;
            }

            await api(url, {
                method,
                ...jsonBody(body)
            });

            const wasEditing = state.editingId !== null;
            const editedId = state.editingId;

            closeDocumentEditor();
            await load();

            if (wasEditing) {
                await selectItem(editedId);
            }

            showAlert("Dokument został zapisany.");

        } catch (e) {
            showAlert(e.message, true);
        }
    }



    async function detailClick(event) {
        const btn = event.target.closest("[data-action]");
        if (!btn) return;

        const action = btn.dataset.action;
        const id = btn.dataset.id;

        try {
            switch (action) {

                case "edit":
                    if (MODULE === "dokumenty") {
                        openDocumentEditor(state.selected);
                    } else {
                        openForm(state.selected);
                    }
                    break;

                case "delete":
                    if (!confirm("Czy na pewno usunąć tę pozycję?")) return;

                    await api(config.endpoint + "/" + id, {
                        method: "DELETE"
                    });

                    state.selected = null;
                    renderDetailPlaceholder();
                    await load();
                    showAlert("Pozycja została usunięta.");
                    break;

                case "pdf":
                    window.open(config.endpoint + "/" + id + "/pdf", "_blank");
                    break;

                case "leave": {
                    const opis = prompt("Opis odejścia:");
                    if (opis === null) return;

                    await api(`/api/harcerze/${id}/odejscie`, {
                        method: "POST",
                        ...jsonBody({ opis })
                    });

                    await selectItem(id);
                    showAlert("Zapisano odejście.");
                    break;
                }

                case "return": {
                    const opis = prompt("Opis powrotu:");
                    if (opis === null) return;

                    await api(`/api/harcerze/${id}/powrot`, {
                        method: "POST",
                        ...jsonBody({ opis })
                    });

                    await selectItem(id);
                    showAlert("Zapisano powrót.");
                    break;
                }

                case "character-edit": {
                    const current = await api(`/api/harcerze/${id}/charakterystyka`);

                    openForm(current || {}, [
                        { name: "tresc", label: "Treść", textarea: true },
                        { name: "mocneStrony", label: "Mocne strony", textarea: true },
                        { name: "slabeStrony", label: "Słabe strony", textarea: true },
                        { name: "zalecenia", label: "Zalecenia", textarea: true }
                    ], "Charakterystyka harcerza");

                    $("module-form").onsubmit = async e => {
                        e.preventDefault();

                        try {
                            await api(`/api/harcerze/${id}/charakterystyka`, {
                                method: "PUT",
                                ...jsonBody(readForm([
                                    { name: "tresc" },
                                    { name: "mocneStrony" },
                                    { name: "slabeStrony" },
                                    { name: "zalecenia" }
                                ]))
                            });

                            closeForm();
                            $("module-form").onsubmit = saveForm;
                            await selectItem(id);
                            showAlert("Zapisano charakterystykę.");

                        } catch (err) {
                            showAlert(err.message, true);
                        }
                    };
                    break;
                }

                case "consent-add": {
                    const typ = prompt("Typ zgody:");
                    if (!typ) return;

                    const tresc = prompt("Opis zgody:");
                    if (tresc === null) return;

                    await api(`/api/harcerze/${id}/zgody`, {
                        method: "POST",
                        ...jsonBody({
                            typ,
                            tresc,
                            dostarczona: false
                        })
                    });

                    await selectItem(id);
                    break;
                }

                case "consent-toggle":
                    await api(`/api/harcerze/zgody/${id}/dostarczona`, {
                        method: "POST",
                        ...jsonBody({
                            dostarczona: btn.dataset.value === "true"
                        })
                    });

                    await selectItem(state.selected.id);
                    break;

                case "skill-assign": {
                    const harcerzId = prompt("ID harcerza:");
                    if (!harcerzId) return;

                    await api(`/api/sprawnosci/${id}/przyznaj`, {
                        method: "POST",
                        ...jsonBody({ harcerzId: Number(harcerzId) })
                    });

                    await selectItem(id);
                    showAlert("Przyznano sprawność.");
                    break;
                }

                case "skill-link": {
                    const sprawnoscId = prompt("ID sprawności do powiązania:");
                    if (!sprawnoscId) return;

                    await api(`/api/sprawnosci/${id}/powiaz`, {
                        method: "POST",
                        ...jsonBody({ sprawnoscId: Number(sprawnoscId) })
                    });

                    await selectItem(id);
                    break;
                }

                case "task-add": {
                    const rodzajZadania = prompt("Rodzaj zadania:");
                    if (!rodzajZadania) return;

                    const trescZadania = prompt("Treść zadania:");
                    if (!trescZadania) return;

                    const wyznacznikRealizacji = prompt("Wyznacznik realizacji:");
                    if (wyznacznikRealizacji === null) return;

                    const przewidywanyTermin = prompt("Termin (RRRR-MM-DD), opcjonalnie:");

                    await api(`/api/proby/${id}/zadania`, {
                        method: "POST",
                        ...jsonBody({
                            rodzajZadania,
                            trescZadania,
                            wyznacznikRealizacji,
                            przewidywanyTermin: przewidywanyTermin || null
                        })
                    });

                    await selectItem(id);
                    break;
                }

                case "task-submit":
                    await api(`/api/proby/zadania/${id}/zglos`, {
                        method: "POST"
                    });
                    await selectItem(state.selected.id);
                    break;

                case "task-approve":
                case "task-reject":
                    await api(`/api/proby/zadania/${id}/zatwierdz`, {
                        method: "POST",
                        ...jsonBody({
                            zatwierdzone: action === "task-approve"
                        })
                    });
                    await selectItem(state.selected.id);
                    break;

                case "task-delete":
                    if (!confirm("Usunąć zadanie?")) return;

                    await api(`/api/proby/zadania/${id}`, {
                        method: "DELETE"
                    });

                    await selectItem(state.selected.id);
                    break;

                case "trial-end":
                    await api(`/api/proby/${id}/zakoncz`, {
                        method: "POST",
                        ...jsonBody({
                            ukonczona: btn.dataset.value === "true"
                        })
                    });

                    await selectItem(id);
                    break;

                case "category-add":
                    state.addingCategory = true;
                    await renderDetail();
                    $("kategoria-nazwa")?.focus();
                    break;

                case "category-cancel":
                    state.addingCategory = false;
                    await renderDetail();
                    break;

                case "category-save": {
                    const nazwa = ($("kategoria-nazwa")?.value || "").trim();
                    const tresc = $("kategoria-tresc")?.value || "";

                    if (!nazwa) {
                        showAlert("Nazwa kategorii jest wymagana.", true);
                        return;
                    }

                    await api(`/api/rozkazy/${id}/kategorie`, {
                        method: "POST",
                        ...jsonBody({
                            nazwa,
                            tresc,
                            kolejnosc: 0
                        })
                    });

                    state.addingCategory = false;
                    await selectItem(id);
                    break;
                }

                case "category-delete":
                    if (!confirm("Usunąć kategorię?")) return;

                    await api(`/api/rozkazy/kategorie/${id}`, {
                        method: "DELETE"
                    });

                    await selectItem(state.selected.id);
                    break;

                case "order-skill": {
                    const nazwaSprawnosci = prompt("Nazwa sprawności:");
                    if (!nazwaSprawnosci) return;

                    let lista = [];
                    try {
                        lista = await api("/api/sprawnosci");
                    } catch (e) {
                        showAlert("Nie udało się pobrać listy sprawności: " + e.message, true);
                        return;
                    }

                    const szukana = nazwaSprawnosci.trim().toLowerCase();
                    const dopasowania = lista.filter(s =>
                        (s.nazwa || "").toLowerCase().includes(szukana)
                    );

                    if (dopasowania.length === 0) {
                        showAlert(`Nie znaleziono sprawności o nazwie "${nazwaSprawnosci}".`, true);
                        return;
                    }

                    if (dopasowania.length > 1) {
                        showAlert(
                            `Znaleziono kilka sprawności pasujących do "${nazwaSprawnosci}": ` +
                            dopasowania.map(s => s.nazwa).join(", ") +
                            ". Wpisz dokładniejszą nazwę.",
                            true
                        );
                        return;
                    }

                    await api(`/api/rozkazy/${id}/sprawnosci`, {
                        method: "POST",
                        ...jsonBody({ sprawnoscId: dopasowania[0].id })
                    });

                    await selectItem(id);
                    showAlert(`Powiązano sprawność "${dopasowania[0].nazwa}".`);
                    break;
                }

                case "order-trial": {
                    const nazwaHarcerza = prompt("Imię i nazwisko (lub miano) harcerza:");
                    if (!nazwaHarcerza) return;

                    let harcerze = [];
                    try {
                        harcerze = await api(`/api/harcerze?q=${encodeURIComponent(nazwaHarcerza)}`);
                    } catch (e) {
                        showAlert("Nie udało się wyszukać harcerza: " + e.message, true);
                        return;
                    }

                    if (harcerze.length === 0) {
                        showAlert(`Nie znaleziono harcerza "${nazwaHarcerza}".`, true);
                        return;
                    }

                    const opisHarcerza = h =>
                        [h.imie, h.miano, h.nazwisko].filter(Boolean).join(" ") || h.username;

                    let harcerz = harcerze[0];

                    if (harcerze.length > 1) {
                        const lista = harcerze.map((h, i) => `${i + 1}. ${opisHarcerza(h)}`).join("\n");
                        const wybor = prompt(
                            `Znaleziono kilku harcerzy, podaj numer:\n${lista}`
                        );
                        const idx = Number(wybor) - 1;
                        if (!harcerze[idx]) return;
                        harcerz = harcerze[idx];
                    }

                    let proby = [];
                    try {
                        proby = await api(`/api/proby/harcerz/${harcerz.id}`);
                    } catch (e) {
                        showAlert("Nie udało się pobrać prób harcerza: " + e.message, true);
                        return;
                    }

                    if (proby.length === 0) {
                        showAlert(`Harcerz ${opisHarcerza(harcerz)} nie ma żadnej próby.`, true);
                        return;
                    }

                    let proba = proby[0];

                    if (proby.length > 1) {
                        const lista = proby
                            .map((p, i) => `${i + 1}. ${p.stopien}${p.ukonczona ? " (ukończona)" : ""}`)
                            .join("\n");
                        const wybor = prompt(
                            `${opisHarcerza(harcerz)} ma kilka prób, podaj numer:\n${lista}`
                        );
                        const idx = Number(wybor) - 1;
                        if (!proby[idx]) return;
                        proba = proby[idx];
                    }

                    await api(`/api/rozkazy/${id}/proby`, {
                        method: "POST",
                        ...jsonBody({ probaId: proba.id })
                    });

                    await selectItem(id);
                    showAlert(`Powiązano próbę (${opisHarcerza(harcerz)} — ${proba.stopien}).`);
                    break;
                }

                case "item-add": {
                    const nazwa = prompt("Nazwa przedmiotu:");
                    if (!nazwa) return;

                    const kategoria = prompt("Kategoria:");
                    if (kategoria === null) return;

                    const opisMiejsca = prompt("Miejsce przechowywania:");

                    await api(`/api/magazyn/${id}/przedmioty`, {
                        method: "POST",
                        ...jsonBody({
                            nazwa,
                            kategoria,
                            opisMiejsca
                        })
                    });

                    await selectItem(id);
                    break;
                }

                case "item-delete":
                    if (!confirm("Usunąć przedmiot?")) return;

                    await api(`/api/magazyn/przedmioty/${id}`, {
                        method: "DELETE"
                    });

                    await selectItem(state.selected.id);
                    break;

                case "inventory": {
                    const inventory = await api(
                        `/api/magazyn/${id}/spis-z-natury`
                    );

                    showAlert("Spis z natury zawiera " + inventory.length + " pozycji.");
                    break;
                }

                case "key-add": {
                    const userId = prompt("ID użytkownika:");
                    if (!userId) return;

                    await api(`/api/magazyn/${id}/klucze`, {
                        method: "POST",
                        ...jsonBody({ userId: Number(userId) })
                    });

                    await selectItem(id);
                    break;
                }

                case "key-remove":
                    if (!confirm("Odebrać klucz?")) return;

                    await api(`/api/magazyn/${btn.dataset.magazyn}/klucze/${id}`, {
                        method: "DELETE"
                    });

                    await selectItem(btn.dataset.magazyn);
                    break;

                case "idea-zastep": {
                    const zastepId = btn.dataset.zastep;
                    const zrealizowany = btn.dataset.stan ? btn.dataset.stan !== "tak" : !!btn.checked;
                    await ustawRealizacjeNaLiscie(id, zastepId, zrealizowany);
                    break;
                }

                case "idea-skills": {
                    const raw = prompt("Podaj ID sprawności oddzielone przecinkami:");
                    if (raw === null) return;

                    const ids = raw.trim()
                        ? raw.split(",").map(x => Number(x.trim())).filter(Number.isFinite)
                        : [];

                    await api(`/api/pomysly/${id}/sprawnosci`, {
                        method: "PUT",
                        ...jsonBody(ids)
                    });

                    await selectItem(id);
                    break;
                }

                case "conspect-decision": {
                    const uwagi = prompt("Uwagi kadry (opcjonalnie):");
                    if (uwagi === null) return;

                    await api(`/api/konspekty/${id}/decyzja`, {
                        method: "POST",
                        ...jsonBody({
                            status: btn.dataset.status,
                            uwagi
                        })
                    });

                    await selectItem(id);
                    break;
                }

                case "material-add": {
                    const typ = prompt("Typ materiału:");
                    if (!typ) return;

                    const tytul = prompt("Tytuł materiału:");
                    if (!tytul) return;

                    const tresc = prompt("Treść materiału:");

                    await api("/api/konspekty/materialy", {
                        method: "POST",
                        ...jsonBody({
                            konspektId: Number(id),
                            blokId: state.selected.blokId || null,
                            typ,
                            tytul,
                            tresc
                        })
                    });

                    await selectItem(id);
                    break;
                }

                case "material-delete":
                    if (!confirm("Usunąć materiał?")) return;

                    await api(`/api/konspekty/materialy/${id}`, {
                        method: "DELETE"
                    });

                    await selectItem(state.selected.id);
                    break;
            }

        } catch (e) {
            showAlert(e.message, true);
        }
    }

})();