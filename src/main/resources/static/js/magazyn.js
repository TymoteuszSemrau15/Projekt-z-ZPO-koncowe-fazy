(() => {
    "use strict";

    const $ = id => document.getElementById(id);

    const stan = {
        magazyn: null,
        osoby: [],
        kategorie: [],
        przedmioty: [],
        klucze: [],
        szukaj: "",
        sort: "nazwa",
        kategoria: "",
        grupuj: true
    };

    document.addEventListener("DOMContentLoaded", () => {
        document.querySelectorAll("[data-zamknij]").forEach(el => {
            el.addEventListener("click", () => zamknij(el.dataset.zamknij));
        });
        $("form-magazyn").addEventListener("submit", zapiszMagazyn);
        $("form-przedmiot").addEventListener("submit", zapiszPrzedmiot);
        $("form-klucz").addEventListener("submit", nadajKlucz);
        $("przedmiot-kategoria").addEventListener("change", przelaczNowaKategorie);
        document.addEventListener("keydown", e => {
            if (e.key === "Escape") {
                document.querySelectorAll(".mag-modal:not(.hidden)").forEach(m => m.classList.add("hidden"));
            }
        });
        wczytaj();
    });

    async function wczytaj() {
        try {
            stan.osoby = await api("/api/magazyn/osoby");
            try {
                stan.magazyn = await api("/api/magazyn/aktualny");
            } catch (e) {
                if ((e.message || "").includes("Nie znaleziono magazynu")) {
                    stan.magazyn = null;
                } else {
                    throw e;
                }
            }
            if (!stan.magazyn) {
                stan.przedmioty = [];
                stan.klucze = [];
                stan.kategorie = [];
                render();
                return;
            }
            const id = stan.magazyn.id;
            const [kategorie, przedmioty, klucze] = await Promise.all([
                api("/api/magazyn/kategorie"),
                api(`/api/magazyn/${id}/przedmioty`),
                api(`/api/magazyn/${id}/klucze`)
            ]);
            stan.kategorie = kategorie;
            stan.przedmioty = przedmioty;
            stan.klucze = klucze;
            render();
        } catch (e) {
            showAlert(e.message, true);
        }
    }

    function render() {
        const akcje = $("magazyn-akcje");
        const tresc = $("magazyn-tresc");
        if (!stan.magazyn) {
            $("magazyn-opis").textContent = "W drużynie jest jeden magazyn. Załóż go raz, a potem prowadź długą listę przedmiotów.";
            akcje.innerHTML = `<button type="button" id="btn-zaloz">Utwórz magazyn</button>`;
            $("btn-zaloz").addEventListener("click", () => otworzMagazyn(false));
            tresc.innerHTML = `
                <div class="mag-karta mag-pusty">
                    <h2>Nie ma jeszcze magazynu</h2>
                    <p>Po utworzeniu zobaczysz tu listę wyposażenia na środku ekranu.</p>
                    <button type="button" id="btn-zaloz-2">Utwórz magazyn</button>
                </div>`;
            $("btn-zaloz-2").addEventListener("click", () => otworzMagazyn(false));
            return;
        }

        const m = stan.magazyn;
        const kw = m.kwatermistrzNazwa || "nieprzypisany";
        $("magazyn-opis").textContent = `${m.nazwa || "Magazyn"} · kwatermistrz: ${kw}`;

        akcje.innerHTML = `
            <button type="button" class="secondary" id="btn-odswiez">Odśwież</button>
            <button type="button" class="secondary" id="btn-edytuj-magazyn">Edytuj magazyn</button>
            <button type="button" class="danger" id="btn-usun-magazyn">Usuń magazyn</button>
            <button type="button" class="secondary" id="btn-spis">Spis z natury</button>
            <button type="button" id="btn-dodaj">Dodaj przedmiot</button>`;
        $("btn-odswiez").addEventListener("click", wczytaj);
        $("btn-edytuj-magazyn").addEventListener("click", () => otworzMagazyn(true));
        $("btn-usun-magazyn").addEventListener("click", usunMagazyn);
        $("btn-spis").addEventListener("click", pobierzSpis);
        $("btn-dodaj").addEventListener("click", () => otworzPrzedmiot(null));

        const widok = widoczne();
        const sumaWszystkich = stan.przedmioty.reduce((s, p) => s + Number(p.szacowanaWartosc || 0), 0);
        tresc.innerHTML = `
            <div class="mag-meta">
                <span><strong>${stan.przedmioty.length}</strong> przedmiotów</span>
                <span>na liście: <strong>${widok.length}</strong></span>
                <span>suma szacowana: <strong>${zl(sumaWszystkich)}</strong></span>
            </div>
            <div class="mag-narzedzia">
                <label>Szukaj
                    <input id="filtr-szukaj" type="search" placeholder="Nazwa, kategoria, miejsce…" value="${esc(stan.szukaj)}">
                </label>
                <label>Kategoria
                    <select id="filtr-kategoria">
                        <option value="">Wszystkie</option>
                        ${stan.kategorie.map(k => `<option value="${esc(k)}"${k === stan.kategoria ? " selected" : ""}>${esc(k)}</option>`).join("")}
                    </select>
                </label>
                <label>Sortowanie
                    <select id="filtr-sort">
                        ${opcjaSort("nazwa", "Nazwa A–Z")}
                        ${opcjaSort("nazwa-desc", "Nazwa Z–A")}
                        ${opcjaSort("kategoria", "Kategoria")}
                        ${opcjaSort("wartosc", "Wartość rosnąco")}
                        ${opcjaSort("wartosc-desc", "Wartość malejąco")}
                    </select>
                </label>
                <button type="button" id="btn-grupuj" class="mag-grupuj${stan.grupuj ? " wlaczone" : ""}">
                    ${stan.grupuj ? "Grupowanie: włączone" : "Grupuj po kategoriach"}
                </button>
            </div>
            <div class="mag-karta ewidencja">
                <table>
                    <thead>
                        <tr>
                            <th>Nazwa</th>
                            <th>Kategoria</th>
                            <th class="prawo">Szacowana wartość</th>
                            <th>Miejsce</th>
                            <th></th>
                        </tr>
                    </thead>
                    <tbody>${wiersze(widok)}</tbody>
                </table>
            </div>
            <section class="mag-karta klucze">
                <div class="klucze-naglowek">
                    <h2>Osoby posiadające klucze (${stan.klucze.length})</h2>
                    <button type="button" id="btn-klucz">+ Nadaj klucz</button>
                </div>
                ${stan.klucze.map(k => `
                    <div class="klucz-wiersz">
                        <div>
                            <strong>${esc(k.wyswietlanaNazwa || k.username || "Osoba")}</strong>
                            ${k.username && k.wyswietlanaNazwa && k.username !== k.wyswietlanaNazwa
            ? `<small>${esc(k.username)}</small>` : ""}
                        </div>
                        <button type="button" class="niebez" data-odbierz="${esc(k.userId)}">Odbierz klucz</button>
                    </div>
                `).join("") || `<p class="mag-pusto-wiersz">Nikt jeszcze nie ma klucza.</p>`}
            </section>`;

        $("filtr-szukaj").addEventListener("input", e => {
            stan.szukaj = e.target.value;
            render();
            const pole = $("filtr-szukaj");
            pole.focus();
            pole.setSelectionRange(pole.value.length, pole.value.length);
        });
        $("filtr-kategoria").addEventListener("change", e => {
            stan.kategoria = e.target.value;
            render();
        });
        $("filtr-sort").addEventListener("change", e => {
            stan.sort = e.target.value;
            render();
        });
        $("btn-grupuj").addEventListener("click", () => {
            stan.grupuj = !stan.grupuj;
            render();
        });
        $("btn-klucz").addEventListener("click", otworzKlucz);
        tresc.querySelectorAll("[data-edytuj]").forEach(btn => {
            btn.addEventListener("click", () => {
                const p = stan.przedmioty.find(x => String(x.id) === btn.dataset.edytuj);
                if (p) otworzPrzedmiot(p);
            });
        });
        tresc.querySelectorAll("[data-usun]").forEach(btn => {
            btn.addEventListener("click", () => usunPrzedmiot(btn.dataset.usun));
        });
        tresc.querySelectorAll("[data-odbierz]").forEach(btn => {
            btn.addEventListener("click", () => odbierzKlucz(btn.dataset.odbierz));
        });
    }

    function opcjaSort(wartosc, etykieta) {
        return `<option value="${wartosc}"${stan.sort === wartosc ? " selected" : ""}>${etykieta}</option>`;
    }

    function widoczne() {
        const q = stan.szukaj.trim().toLowerCase();
        let lista = stan.przedmioty.filter(p => {
            if (stan.kategoria && (p.kategoria || "") !== stan.kategoria) return false;
            if (!q) return true;
            const hay = [p.nazwa, p.kategoria, p.opisMiejsca].filter(Boolean).join(" ").toLowerCase();
            return hay.includes(q);
        });
        const kier = stan.sort.endsWith("-desc") ? -1 : 1;
        const klucz = stan.sort.replace("-desc", "");
        lista = lista.slice().sort((a, b) => kier * porownaj(a, b, klucz));
        return lista;
    }

    function porownaj(a, b, klucz) {
        if (klucz === "wartosc") {
            return Number(a.szacowanaWartosc || 0) - Number(b.szacowanaWartosc || 0);
        }
        if (klucz === "kategoria") {
            const c = (a.kategoria || "zzz").localeCompare(b.kategoria || "zzz", "pl", { sensitivity: "base" });
            if (c !== 0) return c;
        }
        return (a.nazwa || "").localeCompare(b.nazwa || "", "pl", { sensitivity: "base" });
    }

    function wiersze(lista) {
        if (!lista.length) {
            return `<tr><td class="mag-pusto-wiersz" colspan="5">Brak przedmiotów dla tego filtra.</td></tr>`;
        }
        if (!stan.grupuj) return lista.map(wiersz).join("");
        const grupy = new Map();
        lista.forEach(p => {
            const k = p.kategoria || "Bez kategorii";
            if (!grupy.has(k)) grupy.set(k, []);
            grupy.get(k).push(p);
        });
        const nazwy = [...grupy.keys()].sort((a, b) => {
            if (a === "Bez kategorii") return 1;
            if (b === "Bez kategorii") return -1;
            return a.localeCompare(b, "pl", { sensitivity: "base" });
        });
        return nazwy.map(nazwa => {
            const pozycje = grupy.get(nazwa);
            return `
                <tr class="grupa"><td colspan="5">${esc(nazwa)}<span>${pozycje.length}</span></td></tr>
                ${pozycje.map(wiersz).join("")}`;
        }).join("");
    }

    function wiersz(p) {
        return `
            <tr>
                <td class="nazwa">${esc(p.nazwa)}</td>
                <td>${esc(p.kategoria || "—")}</td>
                <td class="prawo">${zl(p.szacowanaWartosc)}</td>
                <td>${esc(p.opisMiejsca || "—")}</td>
                <td>
                    <div class="wiersz-akcje">
                        <button type="button" data-edytuj="${esc(p.id)}">Edytuj</button>
                        <button type="button" class="niebez" data-usun="${esc(p.id)}">Usuń</button>
                    </div>
                </td>
            </tr>`;
    }

    function otworzMagazyn(edycja) {
        $("modal-magazyn-tytul").textContent = edycja ? "Edytuj magazyn" : "Utwórz magazyn";
        $("magazyn-nazwa").value = edycja ? (stan.magazyn.nazwa || "") : "";
        $("magazyn-kwatermistrz").innerHTML = opcjeOsob(edycja ? stan.magazyn.kwatermistrzId : null, true);
        otworz("modal-magazyn");
    }

    async function zapiszMagazyn(e) {
        e.preventDefault();
        const body = {
            nazwa: $("magazyn-nazwa").value.trim(),
            kwatermistrzId: liczba($("magazyn-kwatermistrz").value)
        };
        try {
            if (stan.magazyn) {
                await api(`/api/magazyn/${stan.magazyn.id}`, { method: "PUT", body: JSON.stringify(body) });
                showAlert("Zapisano dane magazynu.");
            } else {
                await api("/api/magazyn", { method: "POST", body: JSON.stringify(body) });
                showAlert("Utworzono magazyn.");
            }
            zamknij("modal-magazyn");
            await wczytaj();
        } catch (err) {
            showAlert(err.message, true);
        }
    }

    async function usunMagazyn() {
        if (stan.przedmioty.length > 0) {
            showAlert("Najpierw usuń przedmioty. Pusty magazyn można skasować.", true);
            return;
        }
        if (stan.klucze.length > 0) {
            showAlert("Najpierw odbierz klucze. Pusty magazyn można skasować.", true);
            return;
        }
        if (!confirm("Usunąć pusty magazyn?")) return;
        try {
            await api(`/api/magazyn/${stan.magazyn.id}`, { method: "DELETE" });
            stan.magazyn = null;
            showAlert("Usunięto magazyn.");
            await wczytaj();
        } catch (err) {
            showAlert(err.message, true);
        }
    }

    function otworzPrzedmiot(p) {
        $("modal-przedmiot-tytul").textContent = p ? "Edytuj przedmiot" : "Dodaj przedmiot";
        $("przedmiot-id").value = p ? p.id : "";
        $("przedmiot-nazwa").value = p ? (p.nazwa || "") : "";
        $("przedmiot-miejsce").value = p ? (p.opisMiejsca || "") : "";
        $("przedmiot-wartosc").value = p && p.szacowanaWartosc != null
            ? String(p.szacowanaWartosc).replace(".", ",")
            : "";
        const kat = p ? (p.kategoria || "") : "";
        const opcje = stan.kategorie.slice();
        if (kat && !opcje.some(k => k.toLowerCase() === kat.toLowerCase())) opcje.push(kat);
        $("przedmiot-kategoria").innerHTML = `
            <option value="">Bez kategorii</option>
            ${opcje.map(k => `<option value="${esc(k)}"${k === kat ? " selected" : ""}>${esc(k)}</option>`).join("")}
            <option value="__nowa__">+ Dodaj nową kategorię</option>`;
        $("przedmiot-nowa-kategoria").value = "";
        przelaczNowaKategorie();
        otworz("modal-przedmiot");
        $("przedmiot-nazwa").focus();
    }

    function przelaczNowaKategorie() {
        const nowa = $("przedmiot-kategoria").value === "__nowa__";
        $("nowa-kategoria-pole").classList.toggle("hidden", !nowa);
        if (nowa) $("przedmiot-nowa-kategoria").focus();
    }

    async function zapiszPrzedmiot(e) {
        e.preventDefault();
        let kategoria = $("przedmiot-kategoria").value;
        if (kategoria === "__nowa__") {
            kategoria = $("przedmiot-nowa-kategoria").value.trim();
            if (!kategoria) {
                showAlert("Wpisz nazwę nowej kategorii.", true);
                return;
            }
        }
        const body = {
            nazwa: $("przedmiot-nazwa").value.trim(),
            kategoria: kategoria || null,
            opisMiejsca: $("przedmiot-miejsce").value.trim() || null,
            szacowanaWartosc: $("przedmiot-wartosc").value.trim() || null,
            magazynId: stan.magazyn.id
        };
        const id = $("przedmiot-id").value;
        try {
            if (id) {
                await api(`/api/magazyn/przedmioty/${id}`, { method: "PUT", body: JSON.stringify(body) });
                showAlert("Zapisano przedmiot.");
            } else {
                await api(`/api/magazyn/${stan.magazyn.id}/przedmioty`, { method: "POST", body: JSON.stringify(body) });
                showAlert("Dodano przedmiot.");
            }
            zamknij("modal-przedmiot");
            await wczytaj();
        } catch (err) {
            showAlert(err.message, true);
        }
    }

    async function usunPrzedmiot(id) {
        if (!confirm("Usunąć przedmiot?")) return;
        try {
            await api(`/api/magazyn/przedmioty/${id}`, { method: "DELETE" });
            showAlert("Usunięto przedmiot.");
            await wczytaj();
        } catch (err) {
            showAlert(err.message, true);
        }
    }

    function otworzKlucz() {
        const zajete = new Set(stan.klucze.map(k => String(k.userId)));
        const wolne = stan.osoby.filter(o => !zajete.has(String(o.id)));
        $("klucz-osoba").innerHTML = `
            <option value="">Wybierz osobę…</option>
            ${wolne.map(o => `<option value="${esc(o.id)}">${esc(o.wyswietlanaNazwa)}</option>`).join("")}`;
        otworz("modal-klucz");
    }

    async function nadajKlucz(e) {
        e.preventDefault();
        const userId = liczba($("klucz-osoba").value);
        if (!userId) {
            showAlert("Wybierz osobę z listy.", true);
            return;
        }
        try {
            await api(`/api/magazyn/${stan.magazyn.id}/klucze`, {
                method: "POST",
                body: JSON.stringify({ userId })
            });
            zamknij("modal-klucz");
            showAlert("Nadano klucz.");
            await wczytaj();
        } catch (err) {
            showAlert(err.message, true);
        }
    }

    async function odbierzKlucz(userId) {
        if (!confirm("Odebrać klucz?")) return;
        try {
            await api(`/api/magazyn/${stan.magazyn.id}/klucze/${userId}`, { method: "DELETE" });
            showAlert("Odebrano klucz.");
            await wczytaj();
        } catch (err) {
            showAlert(err.message, true);
        }
    }

    async function pobierzSpis() {
        try {
            const res = await fetch(`/api/magazyn/${stan.magazyn.id}/spis-z-natury/plik`);
            if (!res.ok) {
                let msg = "Nie udało się pobrać spisu.";
                try {
                    const data = await res.json();
                    msg = data.error || data.message || msg;
                } catch (_) {}
                throw new Error(msg);
            }
            const blob = await res.blob();
            const a = document.createElement("a");
            a.href = URL.createObjectURL(blob);
            a.download = "spis-z-natury.csv";
            document.body.appendChild(a);
            a.click();
            a.remove();
            URL.revokeObjectURL(a.href);
            showAlert("Pobrano spis z natury.");
        } catch (err) {
            showAlert(err.message, true);
        }
    }

    function opcjeOsob(wybraneId, pozwolPusto) {
        const id = wybraneId == null ? "" : String(wybraneId);
        let html = pozwolPusto ? `<option value="">— nieprzypisany —</option>` : `<option value="">Wybierz osobę…</option>`;
        let jest = false;
        stan.osoby.forEach(o => {
            const selected = String(o.id) === id;
            if (selected) jest = true;
            html += `<option value="${esc(o.id)}"${selected ? " selected" : ""}>${esc(o.wyswietlanaNazwa)}</option>`;
        });
        if (id && !jest && stan.magazyn) {
            const nazwa = stan.magazyn.kwatermistrzNazwa || stan.magazyn.kwatermistrzUsername || "Wybrana osoba";
            html += `<option value="${esc(id)}" selected>${esc(nazwa)}</option>`;
        }
        return html;
    }

    function otworz(id) {
        $(id).classList.remove("hidden");
    }

    function zamknij(id) {
        $(id).classList.add("hidden");
    }

    function liczba(v) {
        if (v == null || String(v).trim() === "") return null;
        const n = Number(v);
        return Number.isFinite(n) ? n : null;
    }

    function zl(v) {
        if (v == null || v === "") return "—";
        const n = Number(v);
        if (!Number.isFinite(n)) return "—";
        return n.toLocaleString("pl-PL", { minimumFractionDigits: 2, maximumFractionDigits: 2 }) + " zł";
    }

    function esc(s) {
        return String(s ?? "")
            .replace(/&/g, "&amp;")
            .replace(/</g, "&lt;")
            .replace(/>/g, "&gt;")
            .replace(/"/g, "&quot;")
            .replace(/'/g, "&#39;");
    }
})();