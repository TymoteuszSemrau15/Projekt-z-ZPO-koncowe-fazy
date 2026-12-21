(() => {
    "use strict";

    const $ = id => document.getElementById(id);

    const stan = {
        lista: [],
        wybraneId: null,
        powiazane: [],
        ktoMa: [],
        osoby: [],
        szukaj: "",
        dzial: "",
        gwiazdki: ""
    };

    document.addEventListener("DOMContentLoaded", () => {
        document.querySelectorAll("[data-zamknij]").forEach(el => {
            el.addEventListener("click", () => zamknij(el.dataset.zamknij));
        });
        document.addEventListener("keydown", e => {
            if (e.key === "Escape") {
                document.querySelectorAll(".spr-modal:not(.hidden)")
                    .forEach(m => m.classList.add("hidden"));
            }
        });

        $("btn-odswiez").addEventListener("click", wczytaj);
        $("btn-dodaj").addEventListener("click", () => otworzFormularz(null));
        $("form-sprawnosc").addEventListener("submit", zapisz);
        $("form-przyznaj").addEventListener("submit", przyznaj);
        $("form-powiaz").addEventListener("submit", powiaz);
        $("spr-wzor-plik").addEventListener("change", wgrajWzor);
        $("filtr-szukaj").addEventListener("input", e => {
            stan.szukaj = e.target.value;
            renderLista();
        });
        $("filtr-dzial").addEventListener("change", e => {
            stan.dzial = e.target.value;
            renderLista();
        });
        $("filtr-gwiazdki").addEventListener("change", e => {
            stan.gwiazdki = e.target.value;
            renderLista();
        });
        $("powiaz-szukaj").addEventListener("input", e => {
            uzupelnijSelectPowiaz(e.target.value);
        });

        wczytaj();
    });

    async function wczytaj() {
        try {
            const [lista, osoby] = await Promise.all([
                api("/api/sprawnosci"),
                api("/api/magazyn/osoby").catch(() => [])
            ]);
            stan.lista = lista || [];
            stan.osoby = osoby || [];
            uzupelnijFiltrDzialow();
            uzupelnijDatalistDzialow();
            renderLista();
            if (stan.wybraneId) {
                const s = stan.lista.find(x => x.id === stan.wybraneId);
                if (s) await pokazSzczegoly(s);
                else {
                    stan.wybraneId = null;
                    $("spr-szczegoly").innerHTML = `<p class="spr-pusto">Wybierz sprawność z listy.</p>`;
                }
            }
        } catch (e) {
            showAlert(e.message, true);
        }
    }

    function uzupelnijFiltrDzialow() {
        const sel = $("filtr-dzial");
        const current = stan.dzial;
        const dzialy = [...new Set(stan.lista.map(s => s.dzial).filter(Boolean))]
            .sort((a, b) => a.localeCompare(b, "pl", { sensitivity: "base" }));
        sel.innerHTML = `<option value="">Wszystkie działy</option>` +
            dzialy.map(d => `<option value="${esc(d)}"${d === current ? " selected" : ""}>${esc(d)}</option>`).join("");
    }

    function uzupelnijDatalistDzialow() {
        const dzialy = [...new Set(stan.lista.map(s => s.dzial).filter(Boolean))]
            .sort((a, b) => a.localeCompare(b, "pl", { sensitivity: "base" }));
        $("lista-dzialow").innerHTML = dzialy.map(d => `<option value="${esc(d)}">`).join("");
    }

    function widoczne() {
        const q = stan.szukaj.trim().toLowerCase();
        return stan.lista.filter(s => {
            if (stan.dzial && (s.dzial || "") !== stan.dzial) return false;
            if (stan.gwiazdki !== "" && String(s.liczbaGwiazdek ?? 0) !== stan.gwiazdki) return false;
            if (!q) return true;
            const hay = [s.nazwa, s.dzial, s.zadaniaDoZrealizowania]
                .filter(Boolean).join(" ").toLowerCase();
            return hay.includes(q);
        });
    }

    function renderLista() {
        const lista = widoczne();
        const root = $("spr-lista");
        if (!lista.length) {
            root.innerHTML = `<div class="spr-dzial"><p class="spr-pusto">Brak sprawności dla tego filtra.</p></div>`;
            return;
        }

        const grupy = new Map();
        lista.forEach(s => {
            const k = s.dzial || "Bez działu";
            if (!grupy.has(k)) grupy.set(k, []);
            grupy.get(k).push(s);
        });

        const nazwy = [...grupy.keys()].sort((a, b) => {
            if (a === "Bez działu") return 1;
            if (b === "Bez działu") return -1;
            return a.localeCompare(b, "pl", { sensitivity: "base" });
        });

        root.innerHTML = nazwy.map(dzial => {
            const pozycje = grupy.get(dzial).slice().sort((a, b) => {
                const g = (a.liczbaGwiazdek || 0) - (b.liczbaGwiazdek || 0);
                if (g !== 0) return g;
                return (a.nazwa || "").localeCompare(b.nazwa || "", "pl", { sensitivity: "base" });
            });
            return `
                <section class="spr-dzial">
                    <div class="spr-dzial-naglowek">
                        <h2>${esc(dzial)}</h2>
                        <span>${pozycje.length}</span>
                    </div>
                    <div class="spr-sciezki">
                        ${pozycje.map(karta).join("")}
                    </div>
                </section>`;
        }).join("");

        root.querySelectorAll("[data-id]").forEach(el => {
            el.addEventListener("click", () => {
                const s = stan.lista.find(x => String(x.id) === el.dataset.id);
                if (s) pokazSzczegoly(s);
            });
        });
    }

    function karta(s) {
        const aktywna = stan.wybraneId === s.id ? " aktywna" : "";
        return `
            <article class="spr-karta${aktywna}" data-id="${esc(s.id)}">
                ${ikonaHtml(s.wzorDoWyszycia, s.nazwa)}
                ${oznaczenieHtml(s.liczbaGwiazdek)}
                <div class="spr-karta-nazwa">${esc(s.nazwa)}</div>
            </article>`;
    }

    function ikonaHtml(wzor, nazwa) {
        if (wzor) {
            return `<img class="spr-karta-ikona" src="/api/pliki/${encodeURIComponent(wzor)}" alt="" loading="lazy"
                onerror="this.classList.add('pusto');this.removeAttribute('src');this.textContent='${esc((nazwa || '?')[0] || '?').toUpperCase()}'">`;
        }
        const litera = (nazwa || "?").trim().charAt(0).toUpperCase() || "?";
        return `<div class="spr-karta-ikona pusto">${esc(litera)}</div>`;
    }

    /** 1–3 = gwiazdki, 4 = M, 5 = P */
    function oznaczenieHtml(n) {
        const k = Number(n) || 0;
        if (k === 1) return `<span class="spr-ozn gwiazdki">★</span>`;
        if (k === 2) return `<span class="spr-ozn gwiazdki">★★</span>`;
        if (k === 3) return `<span class="spr-ozn gwiazdki">★★★</span>`;
        if (k === 4) return `<span class="spr-ozn mistrzowska" title="Mistrzowska">M</span>`;
        if (k === 5) return `<span class="spr-ozn proba" title="Próba">P</span>`;
        return `<span class="spr-ozn pusto">—</span>`;
    }

    function oznaczenieTekst(n) {
        const k = Number(n) || 0;
        if (k === 1) return "★";
        if (k === 2) return "★★";
        if (k === 3) return "★★★";
        if (k === 4) return "M";
        if (k === 5) return "P";
        return "—";
    }

    async function pokazSzczegoly(s) {
        stan.wybraneId = s.id;
        renderLista();

        const panel = $("spr-szczegoly");
        panel.innerHTML = `<p class="spr-pusto">Ładowanie…</p>`;

        try {
            const [powiazane, ktoMa] = await Promise.all([
                api(`/api/sprawnosci/${s.id}/powiazane`).catch(() => []),
                api(`/api/sprawnosci/${s.id}/kto-ma`).catch(() => [])
            ]);
            stan.powiazane = powiazane || [];
            stan.ktoMa = ktoMa || [];
        } catch (_) {
            stan.powiazane = [];
            stan.ktoMa = [];
        }

        const ikona = s.wzorDoWyszycia
            ? `<img class="spr-szczegoly-ikona" src="/api/pliki/${encodeURIComponent(s.wzorDoWyszycia)}" alt="">`
            : "";

        panel.innerHTML = `
            ${ikona}
            <div>${oznaczenieHtml(s.liczbaGwiazdek)}</div>
            <h2>${esc(s.nazwa)}</h2>
            <div class="spr-meta">${esc(s.dzial || "Bez działu")} · #${esc(s.id)}</div>
            <div class="spr-btn-rzad">
                <button type="button" class="secondary" id="btn-edytuj">Edytuj</button>
                <button type="button" class="danger" id="btn-usun">Usuń</button>
            </div>
            <div class="spr-btn-rzad">
                <button type="button" id="btn-przyznaj">Przyznaj sprawność</button>
                <button type="button" class="secondary" id="btn-powiaz">Powiąż inną sprawność</button>
            </div>
            <h3>Zadania do zrealizowania</h3>
            <div class="spr-zadania">${esc(s.zadaniaDoZrealizowania || "—")}</div>
            <h3>Powiązane (${stan.powiazane.length})</h3>
            <ul class="spr-powiazane">
                ${stan.powiazane.map(p => `
                    <li>
                        <span>${oznaczenieTekst(p.liczbaGwiazdek)} ${esc(p.nazwa)}</span>
                    </li>`).join("") || `<li class="spr-pusto" style="border:0;justify-content:center">Brak powiązań</li>`}
            </ul>
            <h3>Kto ma (${stan.ktoMa.length})</h3>
            <ul class="spr-kto-ma">
                ${stan.ktoMa.map(k => `
                    <li>
                        <span>${esc(k.harcerzNazwa || k.username || "Osoba")}</span>
                        <button type="button" class="secondary" data-odbierz="${esc(k.userId)}">Odbierz</button>
                    </li>`).join("") || `<li class="spr-pusto" style="border:0;justify-content:center">Nikt jeszcze nie ma</li>`}
            </ul>`;

        $("btn-edytuj").addEventListener("click", () => otworzFormularz(s));
        $("btn-usun").addEventListener("click", () => usun(s));
        $("btn-przyznaj").addEventListener("click", () => otworzPrzyznaj(s));
        $("btn-powiaz").addEventListener("click", () => otworzPowiaz(s));
        panel.querySelectorAll("[data-odbierz]").forEach(btn => {
            btn.addEventListener("click", async () => {
                if (!confirm("Odebrać sprawność?")) return;
                try {
                    await api(`/api/sprawnosci/${s.id}/przyznanie/${btn.dataset.odbierz}`, { method: "DELETE" });
                    showAlert("Odebrano sprawność.");
                    await pokazSzczegoly(s);
                } catch (e) {
                    showAlert(e.message, true);
                }
            });
        });
    }

    function otworzFormularz(s) {
        $("modal-sprawnosc-tytul").textContent = s ? "Edytuj sprawność" : "Dodaj sprawność";
        $("spr-id").value = s ? s.id : "";
        $("spr-nazwa").value = s ? (s.nazwa || "") : "";
        $("spr-dzial").value = s ? (s.dzial || "") : "";
        $("spr-gwiazdki").value = String(s ? (s.liczbaGwiazdek ?? 1) : 1);
        $("spr-zadania").value = s ? (s.zadaniaDoZrealizowania || "") : "";
        $("spr-wzor-nazwa").value = s ? (s.wzorDoWyszycia || "") : "";
        $("spr-wzor-plik").value = "";
        const pod = $("spr-wzor-podglad");
        if (s && s.wzorDoWyszycia) {
            pod.classList.remove("hidden");
            pod.innerHTML = `<img src="/api/pliki/${encodeURIComponent(s.wzorDoWyszycia)}" alt=""><span>Aktualny wzór</span>`;
        } else {
            pod.classList.add("hidden");
            pod.innerHTML = "";
        }
        otworz("modal-sprawnosc");
        $("spr-nazwa").focus();
    }

    async function wgrajWzor() {
        const input = $("spr-wzor-plik");
        const plik = input.files && input.files[0];
        if (!plik) return;
        const fd = new FormData();
        fd.append("plik", plik);
        try {
            const res = await fetch("/api/pliki", { method: "POST", body: fd, credentials: "same-origin" });
            if (!res.ok) {
                let msg = "Nie udało się wgrać pliku.";
                try {
                    const data = await res.json();
                    msg = data.error || data.message || msg;
                } catch (_) {}
                throw new Error(msg);
            }
            const data = await res.json();
            const nazwa = data.plik || data.nazwa;
            if (!nazwa) throw new Error("Serwer nie zwrócił nazwy pliku.");
            $("spr-wzor-nazwa").value = nazwa;
            const pod = $("spr-wzor-podglad");
            pod.classList.remove("hidden");
            pod.innerHTML = `<img src="/api/pliki/${encodeURIComponent(nazwa)}" alt=""><span>Nowy wzór</span>`;
            showAlert("Wgrano wzór.");
        } catch (e) {
            showAlert(e.message, true);
            input.value = "";
        }
    }

    async function zapisz(e) {
        e.preventDefault();
        const body = {
            nazwa: $("spr-nazwa").value.trim(),
            dzial: $("spr-dzial").value.trim() || null,
            liczbaGwiazdek: Number($("spr-gwiazdki").value) || 0,
            wzorDoWyszycia: $("spr-wzor-nazwa").value.trim() || null,
            zadaniaDoZrealizowania: $("spr-zadania").value.trim() || null
        };
        if (!body.nazwa) {
            showAlert("Nazwa jest wymagana.", true);
            return;
        }
        const id = $("spr-id").value;
        try {
            let zapisana;
            if (id) {
                zapisana = await api(`/api/sprawnosci/${id}`, { method: "PUT", body: JSON.stringify(body) });
                showAlert("Zapisano sprawność.");
            } else {
                zapisana = await api("/api/sprawnosci", { method: "POST", body: JSON.stringify(body) });
                showAlert("Dodano sprawność.");
            }
            zamknij("modal-sprawnosc");
            await wczytaj();
            if (zapisana && zapisana.id) await pokazSzczegoly(zapisana);
        } catch (err) {
            showAlert(err.message, true);
        }
    }

    async function usun(s) {
        if (!confirm(`Usunąć sprawność „${s.nazwa}”?`)) return;
        try {
            await api(`/api/sprawnosci/${s.id}`, { method: "DELETE" });
            stan.wybraneId = null;
            showAlert("Usunięto sprawność.");
            $("spr-szczegoly").innerHTML = `<p class="spr-pusto">Wybierz sprawność z listy.</p>`;
            await wczytaj();
        } catch (e) {
            showAlert(e.message, true);
        }
    }

    function otworzPrzyznaj(s) {
        $("przyznaj-opis").textContent = `Sprawność: ${s.nazwa}`;
        $("przyznaj-harcerz").innerHTML =
            `<option value="">Wybierz osobę…</option>` +
            stan.osoby.map(o =>
                `<option value="${esc(o.id)}">${esc(o.wyswietlanaNazwa || o.username)}</option>`
            ).join("");
        $("form-przyznaj").dataset.sprawnoscId = s.id;
        otworz("modal-przyznaj");
    }

    async function przyznaj(e) {
        e.preventDefault();
        const sprawnoscId = $("form-przyznaj").dataset.sprawnoscId;
        const harcerzId = Number($("przyznaj-harcerz").value);
        if (!harcerzId) {
            showAlert("Wybierz harcerza.", true);
            return;
        }
        try {
            await api(`/api/sprawnosci/${sprawnoscId}/przyznaj`, {
                method: "POST",
                body: JSON.stringify({ harcerzId })
            });
            zamknij("modal-przyznaj");
            showAlert("Przyznano sprawność.");
            const s = stan.lista.find(x => String(x.id) === String(sprawnoscId));
            if (s) await pokazSzczegoly(s);
        } catch (err) {
            showAlert(err.message, true);
        }
    }

    function otworzPowiaz(s) {
        $("form-powiaz").dataset.sprawnoscId = s.id;
        $("powiaz-szukaj").value = "";
        uzupelnijSelectPowiaz("");
        otworz("modal-powiaz");
    }

    function uzupelnijSelectPowiaz(q) {
        const id = $("form-powiaz").dataset.sprawnoscId;
        const qq = (q || "").trim().toLowerCase();
        const opcje = stan.lista.filter(s =>
            String(s.id) !== String(id) &&
            (!qq || (s.nazwa || "").toLowerCase().includes(qq))
        ).slice(0, 40);
        $("powiaz-wybor").innerHTML =
            `<option value="">Wybierz…</option>` +
            opcje.map(s =>
                `<option value="${esc(s.id)}">${oznaczenieTekst(s.liczbaGwiazdek)} ${esc(s.nazwa)}</option>`
            ).join("");
    }

    async function powiaz(e) {
        e.preventDefault();
        const sprawnoscId = $("form-powiaz").dataset.sprawnoscId;
        const inna = Number($("powiaz-wybor").value);
        if (!inna) {
            showAlert("Wybierz sprawność.", true);
            return;
        }
        try {
            await api(`/api/sprawnosci/${sprawnoscId}/powiaz`, {
                method: "POST",
                body: JSON.stringify({ sprawnoscId: inna })
            });
            zamknij("modal-powiaz");
            showAlert("Powiązano sprawności.");
            const s = stan.lista.find(x => String(x.id) === String(sprawnoscId));
            if (s) await pokazSzczegoly(s);
        } catch (err) {
            showAlert(err.message, true);
        }
    }

    function otworz(id) { $(id).classList.remove("hidden"); }
    function zamknij(id) { $(id).classList.add("hidden"); }

    function esc(s) {
        return String(s ?? "")
            .replace(/&/g, "&amp;")
            .replace(/</g, "&lt;")
            .replace(/>/g, "&gt;")
            .replace(/"/g, "&quot;")
            .replace(/'/g, "&#39;");
    }
})();