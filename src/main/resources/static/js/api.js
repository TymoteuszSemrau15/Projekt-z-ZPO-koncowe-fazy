function csrfToken() {
    const m = document.cookie.match(/(?:^|;\s*)XSRF-TOKEN=([^;]+)/);
    return m ? decodeURIComponent(m[1]) : null;
}

async function api(url, options = {}) {
    const headers = { ...(options.headers || {}) };
    const metoda = (options.method || "GET").toUpperCase();
    if (!["GET", "HEAD", "OPTIONS", "TRACE"].includes(metoda)) {
        const token = csrfToken();
        if (token) headers["X-XSRF-TOKEN"] = token;
    }

    const form = typeof FormData !== "undefined" && options.body instanceof FormData;
    if (form) {
        delete headers["Content-Type"];
    } else if (options.body && !headers["Content-Type"]) {
        headers["Content-Type"] = "application/json";
    }

    const res = await fetch(url, { ...options, headers });
    if (res.status === 204) return null;
    const text = await res.text();
    let data = {};
    if (text) {
        try { data = JSON.parse(text); } catch (e) { data = { error: text }; }
    }
    if (!res.ok) throw new Error(data.message || data.error || ("Błąd " + res.status));
    return data;
}

function showAlert(message, isError = false) {
    const box = document.getElementById("alert-box");
    if (!box) return;
    box.className = isError ? "error" : "success";
    box.textContent = message;
    box.classList.remove("hidden");
    clearTimeout(showAlert._t);
    showAlert._t = setTimeout(() => box.classList.add("hidden"), 5000);
}