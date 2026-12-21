(() => {
    "use strict";

    const $ = id => document.getElementById(id);

    const stan = {
        users: [],
        harcerze: [],
        zastepy: [],
        wybraneId: null,
        isAdmin: document.body.dataset.isAdmin === "true",
        q: "",
        rola: "",
        status: ""
    };

    document.addEventListener("DOMContentLoaded", () => {
        document.querySelectorAll("[data-zamknij]").forEach(el => {
            el.addEventListener("click", () => zamknij(el.dataset.zamknij));
        });
        document.addEventListener("keydown", e => {
            if (e.key === "Escape") {
                document.querySelectorAll(".usr-modal:not(.hidden)")
                    .forEach(m => m.classList.add("hidden"));
            }
        });

        $("btn-odswiez")?.addEventListener("click", wczytaj);
        $("btn-new-user")?.addEventListener("click", () => {
            $("form-user").reset();
            otworz("modal-user");
            $("user-login").focus();
        });
        $("form-user")?.addEventListener("submit", utworzKonto);
        $("form-haslo")?.addEventListener("submit", zmienHaslo);

        $("filter-q")?.addEventListener("input", e => {
            stan.q = e.target.value;
            renderLista();
        });
        $("filter-rola")?.addEventListener("change", e => {
            stan.rola = e.target.value;
            renderLista();
        });
        $("filter-status")?.addEventListener("change", e => {
            stan.status = e.target.value;
            renderLista();
        });

        wczytaj();
    });

    async function wczytaj() {
        try {
            const [users, harcerze, zastepy] = await Promise.all([
                api("/api/admin/uzytkownicy"),
                api("/api/harcerze").catch(() => []),
                api("/api/zastepy").catch(() => [])
            ]);
            stan.users = Array.isArray(users) ? users : [];
            stan.harcerze = Array.isArray(harcerze) ? harcerze : [];
            stan.zastepy = Array.isArray(zastepy) ? zastepy : [];
            renderLista();
            if (stan.wybraneId) {
                const u = stan.users.find(x => x.id === stan.wybraneId);
                if (u) await renderSzczegoly(u);
                else {
                    stan.wybraneId = null;
                    $("usr-szczegoly").innerHTML = `<p class="usr-pusto">Wybierz użytkownika z listy.</p>`;
                }
            }
        } catch (e) {
            showAlert(e.message, true);
        }
    }

    function profil(userId) {
        return stan.harcerze.find(h => h.userId === userId || h.id === userId) || null;
    }

    function nazwaOsoby(p) {
        if (!p) return "";
        return [p.imie, p.miano, p.nazwisko].filter(Boolean).join(" ");
    }

    function nazwaUsera(u) {
        const p = profil(u.id);
        return nazwaOsoby(p) || u.username || "";
    }

    function widoczne() {
        const q = stan.q.trim().toLowerCase();
        return stan.users.filter(u => {
            const p = profil(u.id);
            if (stan.rola && (u.rola || u.role) !== stan.rola) return false;
            if (stan.status === "1" && u.enabled === false) return false;
            if (stan.status === "0" && u.enabled !== false) return false;
            if (!q) return true;
            const hay = [
                u.username, u.email, u.rola || u.role,
                nazwaOsoby(p), p?.stopien, p?.zastepNazwa, p?.funkcjaWDruzynie,
                p?.telefon, p?.telefonAwaryjny
            ].filter(Boolean).join(" ").toLowerCase();
            return hay.includes(q);
        });
    }

    function renderLista() {
        const lista = widoczne().slice().sort((a, b) =>
            (a.username || "").localeCompare(b.username || "", "pl", { sensitivity: "base" })
        );
        $("usr-meta").textContent = `${lista.length} z ${stan.users.length} kont`;

        const tbody = $("users-tbody");
        if (!lista.length) {
            tbody.innerHTML = `<tr><td colspan="5" class="usr-pusto">Brak użytkowników dla filtra.</td></tr>`;
            return;
        }

        tbody.innerHTML = lista.map(u => {
            const p = profil(u.id);
            const aktywny = stan.wybraneId === u.id ? " aktywny" : "";
            const enabled = u.enabled !== false;
            return `
                <tr class="${aktywny.trim()}" data-id="${esc(u.id)}">
                    <td class="usr-login">${esc(u.username)}</td>
                    <td>${esc(nazwaOsoby(p) || "—")}</td>
                    <td><span class="usr-badge">${esc(u.rola || u.role || "—")}</span></td>
                    <td>${esc(p?.zastepNazwa || "—")}</td>
                    <td><span class="usr-badge${enabled ? "" : " off"}">${enabled ? "Aktywne" : "Wyłączone"}</span></td>
                </tr>`;
        }).join("");

        tbody.querySelectorAll("tr[data-id]").forEach(tr => {
            tr.addEventListener("click", () => {
                const u = stan.users.find(x => String(x.id) === tr.dataset.id);
                if (u) renderSzczegoly(u);
            });
        });
    }

    async function renderSzczegoly(u) {
        stan.wybraneId = u.id;
        renderLista();

        const panel = $("usr-szczegoly");
        panel.innerHTML = `<p class="usr-pusto">Ładowanie…</p>`;

        let p = profil(u.id);
        let proby = [];
        let sprawnosci = [];
        try {
            const [szczegoly, probyRes, sprawRes] = await Promise.all([
                api(`/api/harcerze/${u.id}`).catch(() => null),
                api(`/api/proby/harcerz/${u.id}`).catch(() => []),
                api(`/api/sprawnosci/harcerz/${u.id}`).catch(() => [])
            ]);
            if (szczegoly) p = szczegoly;
            proby = Array.isArray(probyRes) ? probyRes : [];
            sprawnosci = Array.isArray(sprawRes) ? sprawRes : [];
        } catch (_) {}

        p = p || {
            imie: "", miano: "", nazwisko: "", stopien: "", funkcjaWDruzynie: "",
            telefon: "", telefonAwaryjny: "",
            zastepId: null, rodzicId: null, przelozonyId: null,
            oplaconeSkladki: false, zgody: [], charakterystyka: null
        };

        const rodzice = stan.users.filter(x => {
            const r = x.rola || x.role;
            return r === "RODZIC" || r === "ADMIN";
        });
        const kadra = stan.users.filter(x =>
            ["ADMIN", "DRUZYNOWY", "KADROWICZ", "ZASTEPOWY"].includes(x.rola || x.role)
        );

        const opcjeZastepow = `<option value="">— brak —</option>` +
            stan.zastepy.map(z =>
                `<option value="${esc(z.id)}"${String(z.id) === String(p.zastepId || "") ? " selected" : ""}>${esc(z.nazwa)}</option>`
            ).join("");

        const opcjeRodzicow = `<option value="">— brak —</option>` +
            rodzice.map(r =>
                `<option value="${esc(r.id)}"${String(r.id) === String(p.rodzicId || "") ? " selected" : ""}>${esc(nazwaUsera(r))} (${esc(r.username)})</option>`
            ).join("");

        const opcjePrzelozonych = `<option value="">— brak —</option>` +
            kadra.map(r =>
                `<option value="${esc(r.id)}"${String(r.id) === String(p.przelozonyId || "") ? " selected" : ""}>${esc(nazwaUsera(r))} (${esc(r.username)})</option>`
            ).join("");

        const ch = p.charakterystyka || {};
        const zgody = Array.isArray(p.zgody) ? p.zgody : [];
        const enabled = u.enabled !== false;

        const probyHtml = proby.length
            ? `<ul class="usr-lista-powiazan">${proby.map(pr => `
                    <li>
                        <strong>${esc(pr.stopien || "Próba")}</strong>
                        <span>${pr.ukonczona ? "ukończona" : "w toku"}
                        ${pr.przewidywanyTerminZakonczenia ? " · do " + esc(pr.przewidywanyTerminZakonczenia) : ""}</span>
                    </li>`).join("")}</ul>`
            : `<p class="usr-pusto" style="padding:8px 0">Brak prób</p>`;

        const sprawHtml = sprawnosci.length
            ? `<ul class="usr-lista-powiazan">${sprawnosci.map(s => `
                    <li>
                        <strong>${esc(s.nazwa || "Sprawność")}</strong>
                        <span>${ozn(s.liczbaGwiazdek)}${s.dataPrzyznania ? " · " + esc(s.dataPrzyznania) : ""}</span>
                    </li>`).join("")}</ul>`
            : `<p class="usr-pusto" style="padding:8px 0">Brak sprawności</p>`;

        const zgodyHtml = zgody.length
            ? `<ul class="usr-lista-powiazan">${zgody.map(z => `
                    <li>
                        <strong>${esc(z.typ || "Zgoda")}</strong>
                        <span>${z.dostarczona ? "dostarczona" : "brak"}
                        ${z.dataDostarczenia ? " · " + esc(z.dataDostarczenia) : ""}</span>
                    </li>`).join("")}</ul>`
            : `<p class="usr-pusto" style="padding:8px 0">Brak zgód</p>`;

        panel.innerHTML = `
            <h2>${esc(u.username)}</h2>
            <div class="usr-meta-line">${esc(u.rola || u.role || "—")} · #${esc(u.id)}</div>

            <form id="form-profil">
                <div class="usr-grid">
                    <label class="pelne">E-mail
                        <input id="p-email" type="email" value="${esc(u.email || "")}">
                    </label>

                    <label>Imię<input id="p-imie" value="${esc(p.imie || "")}"></label>
                    <label>Miano<input id="p-miano" value="${esc(p.miano || "")}"></label>
                    <label>Nazwisko<input id="p-nazwisko" value="${esc(p.nazwisko || "")}"></label>
                    <label>Stopień<input id="p-stopien" value="${esc(p.stopien || "")}"></label>

                    <label>Telefon
                        <input id="p-telefon" value="${esc(p.telefon || "")}" placeholder="+48 …">
                    </label>
                    <label>Telefon awaryjny
                        <input id="p-telefon-awaryjny" value="${esc(p.telefonAwaryjny || "")}" placeholder="+48 …">
                    </label>

                    <label class="pelne">Funkcja w drużynie
                        <input id="p-funkcja" value="${esc(p.funkcjaWDruzynie || "")}" placeholder="np. Drużynowy Harcerzy">
                    </label>

                    <label>Zastęp<select id="p-zastep">${opcjeZastepow}</select></label>
                    <label>Rola (system)
                        <select id="p-rola">
                            ${["ADMIN","DRUZYNOWY","KADROWICZ","ZASTEPOWY","HARCERZ","RODZIC","GOSC"].map(r =>
            `<option value="${r}"${(u.rola || u.role) === r ? " selected" : ""}>${r}</option>`
        ).join("")}
                        </select>
                    </label>

                    <label class="pelne">Rodzic (konto RODZIC)
                        <select id="p-rodzic">${opcjeRodzicow}</select>
                    </label>
                    <label class="pelne">Przełożony
                        <select id="p-przelozony">${opcjePrzelozonych}</select>
                    </label>

                    <label class="pelne" style="flex-direction:row;align-items:center;gap:8px;font-weight:600">
                        <input type="checkbox" id="p-skladki" ${p.oplaconeSkladki ? "checked" : ""}>
                        Opłacone składki
                    </label>
                </div>

                <h3 class="usr-sekcja">Charakterystyka</h3>
                <div class="usr-grid">
                    <label class="pelne">Treść<textarea id="p-char-tresc">${esc(ch.tresc || "")}</textarea></label>
                    <label class="pelne">Mocne strony<textarea id="p-char-mocne">${esc(ch.mocneStrony || "")}</textarea></label>
                    <label class="pelne">Słabe strony<textarea id="p-char-slabe">${esc(ch.slabeStrony || "")}</textarea></label>
                    <label class="pelne">Zalecenia<textarea id="p-char-zalecenia">${esc(ch.zalecenia || "")}</textarea></label>
                </div>

                <div class="usr-btn-rzad">
                    <button type="submit">Zapisz dane</button>
                    <button type="button" class="secondary" id="btn-haslo">Zmień hasło</button>
                    <button type="button" class="secondary" id="btn-toggle">${enabled ? "Dezaktywuj" : "Aktywuj"}</button>
                    ${stan.isAdmin ? `<button type="button" class="danger" id="btn-usun">Usuń konto</button>` : ""}
                </div>
            </form>

            <h3 class="usr-sekcja">Próby harcerskie (${proby.length})</h3>
            ${probyHtml}

            <h3 class="usr-sekcja">Przyznane sprawności (${sprawnosci.length})</h3>
            ${sprawHtml}

            <h3 class="usr-sekcja">Zgody (${zgody.length})</h3>
            ${zgodyHtml}
        `;

        $("form-profil").addEventListener("submit", e => zapiszProfil(e, u));
        $("btn-haslo").addEventListener("click", () => {
            $("form-haslo").dataset.userId = u.id;
            $("haslo-opis").textContent = `Hasło dla: ${u.username}`;
            $("haslo-nowe").value = "";
            $("haslo-powtorz").value = "";
            otworz("modal-haslo");
            $("haslo-nowe").focus();
        });
        $("btn-toggle").addEventListener("click", () => przelaczStatus(u, !enabled));
        $("btn-usun")?.addEventListener("click", () => usunKonto(u));
    }

    function ozn(n) {
        const k = Number(n) || 0;
        if (k === 1) return "★";
        if (k === 2) return "★★";
        if (k === 3) return "★★★";
        if (k === 4) return "M";
        if (k === 5) return "P";
        return "";
    }

    async function zapiszProfil(e, u) {
        e.preventDefault();

        const email = ($("p-email")?.value || "").trim().toLowerCase();
        const bodyProfil = {
            imie: $("p-imie").value.trim() || null,
            miano: $("p-miano").value.trim() || null,
            nazwisko: $("p-nazwisko").value.trim() || null,
            stopien: $("p-stopien").value.trim() || null,
            funkcjaWDruzynie: $("p-funkcja").value.trim() || null,
            telefon: $("p-telefon").value.trim() || null,
            telefonAwaryjny: $("p-telefon-awaryjny").value.trim() || null,
            zastepId: liczba($("p-zastep").value),
            rodzicId: liczba($("p-rodzic").value),
            przelozonyId: liczba($("p-przelozony").value),
            oplaconeSkladki: $("p-skladki").checked,
            charakterystyka: {
                tresc: $("p-char-tresc")?.value || "",
                mocneStrony: $("p-char-mocne")?.value || "",
                slabeStrony: $("p-char-slabe")?.value || "",
                zalecenia: $("p-char-zalecenia")?.value || ""
            }
        };
        const nowaRola = $("p-rola").value;

        try {
            await api(`/api/harcerze/${u.id}`, {
                method: "PUT",
                body: JSON.stringify(bodyProfil)
            });

            if (email && email !== (u.email || "").toLowerCase()) {
                await api(`/api/admin/uzytkownicy/${u.id}/email`, {
                    method: "PATCH",
                    body: JSON.stringify({ email })
                });
            }

            if (nowaRola && nowaRola !== (u.rola || u.role)) {
                await api(`/api/admin/uzytkownicy/${u.id}/rola`, {
                    method: "PATCH",
                    body: JSON.stringify({ rola: nowaRola })
                });
            }

            showAlert("Zapisano dane użytkownika.");
            await wczytaj();
            const refreshed = stan.users.find(x => x.id === u.id);
            if (refreshed) await renderSzczegoly(refreshed);
        } catch (err) {
            showAlert(err.message, true);
        }
    }

    async function utworzKonto(e) {
        e.preventDefault();
        if (!stan.isAdmin) {
            showAlert("Tylko administrator może tworzyć konta.", true);
            return;
        }
        const body = {
            username: $("user-login").value.trim(),
            email: $("user-email").value.trim(),
            password: $("user-haslo").value,
            rola: $("user-rola").value
        };
        if (!body.username || !body.email || !body.password) {
            showAlert("Wypełnij wszystkie pola.", true);
            return;
        }
        try {
            const res = await api("/api/admin/uzytkownicy", {
                method: "POST",
                body: JSON.stringify(body)
            });
            zamknij("modal-user");
            showAlert("Utworzono konto.");
            await wczytaj();
            if (res && res.id) {
                const u = stan.users.find(x => x.id === res.id);
                if (u) await renderSzczegoly(u);
            }
        } catch (err) {
            showAlert(err.message, true);
        }
    }

    async function zmienHaslo(e) {
        e.preventDefault();
        const id = $("form-haslo").dataset.userId;
        const a = $("haslo-nowe").value;
        const b = $("haslo-powtorz").value;
        if (a.length < 8) {
            showAlert("Hasło musi mieć min. 8 znaków.", true);
            return;
        }
        if (a !== b) {
            showAlert("Hasła nie są identyczne.", true);
            return;
        }
        try {
            await api(`/api/admin/uzytkownicy/${id}/haslo`, {
                method: "PATCH",
                body: JSON.stringify({ newPassword: a })
            });
            zamknij("modal-haslo");
            showAlert("Hasło zmienione.");
        } catch (err) {
            showAlert(err.message, true);
        }
    }

    async function przelaczStatus(u, enabled) {
        try {
            await api(`/api/admin/uzytkownicy/${u.id}/status`, {
                method: "PUT",
                body: JSON.stringify({ enabled })
            });
            showAlert(enabled ? "Konto aktywowane." : "Konto dezaktywowane.");
            await wczytaj();
        } catch (err) {
            showAlert(err.message, true);
        }
    }

    async function usunKonto(u) {
        if (!confirm(`Na pewno usunąć konto „${u.username}”?`)) return;
        try {
            await api(`/api/admin/uzytkownicy/${u.id}`, { method: "DELETE" });
            stan.wybraneId = null;
            $("usr-szczegoly").innerHTML = `<p class="usr-pusto">Wybierz użytkownika z listy.</p>`;
            showAlert("Usunięto konto.");
            await wczytaj();
        } catch (err) {
            showAlert(err.message, true);
        }
    }

    function otworz(id) { $(id).classList.remove("hidden"); }
    function zamknij(id) { $(id).classList.add("hidden"); }

    function liczba(v) {
        if (v == null || String(v).trim() === "") return null;
        const n = Number(v);
        return Number.isFinite(n) ? n : null;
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