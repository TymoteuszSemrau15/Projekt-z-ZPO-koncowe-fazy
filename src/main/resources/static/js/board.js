

const statusLabels = {
    DO_ZROBIENIA: 'Do zrobienia',
    W_TRAKCIE: 'W trakcie',
    UKONCZONE: 'Ukonczone'
};

let aktualneZadania = [];
let aktualneArchiwum = [];
let edytowaneZadanieId = null;
let wybranyStatusWModalu = 'DO_ZROBIENIA';
let trybArchiwum = false;

function renderujTablice() {
    ['DO_ZROBIENIA', 'W_TRAKCIE', 'UKONCZONE'].forEach(status => {
        const zadaniaWKolumnie = aktualneZadania.filter(z => z.status === status);
        const kontener = document.getElementById('col-' + status);
        const countEl = document.getElementById('count-' + status);
        if (countEl) countEl.textContent = zadaniaWKolumnie.length;

        if (!kontener) return;
        if (!zadaniaWKolumnie.length) {
            kontener.innerHTML = '<div class="empty-column">Brak zadan</div>';
            return;
        }
        kontener.innerHTML = zadaniaWKolumnie.map(renderujKarte).join('');
    });

    document.querySelectorAll('.task-card').forEach(el => {
        el.addEventListener('click', () => otworzZadanie(Number(el.dataset.id), false));
    });
}

function renderujArchiwum() {
    const kontener = document.getElementById('col-ARCHIWUM');
    const countEl = document.getElementById('count-ARCHIWUM');
    if (countEl) countEl.textContent = aktualneArchiwum.length;
    if (!kontener) return;

    if (!aktualneArchiwum.length) {
        kontener.innerHTML = '<div class="empty-column">Archiwum jest puste</div>';
        return;
    }
    kontener.innerHTML = aktualneArchiwum.map(renderujKarte).join('');
    kontener.querySelectorAll('.task-card').forEach(el => {
        el.addEventListener('click', () => otworzZadanie(Number(el.dataset.id), true));
    });
}

function renderujKarte(z) {
    const wykonane = (z.podzadania || []).filter(p => p.wykonane).length;
    const wszystkie = (z.podzadania || []).length;
    const przypisanie = z.przypisanyDo ? ('&rarr; ' + z.przypisanyDo) : 'nieprzypisane';
    return '<div class="task-card" data-id="' + z.id + '">' +
        '<div class="task-title">' + escapeHtml(z.tytul) + '</div>' +
        '<div class="task-meta"><span>' + escapeHtml(z.utworzonePrzez || '') + ' ' + przypisanie + '</span>' +
        '<span class="badge ' + z.status + '">' + (statusLabels[z.status] || z.status) + '</span></div>' +
        (wszystkie ? '<div class="subtask-progress">Podzadania: ' + wykonane + '/' + wszystkie + '</div>' : '') +
        '</div>';
}

function escapeHtml(s) {
    const div = document.createElement('div');
    div.textContent = s || '';
    return div.innerHTML;
}

async function zaladujTablice() {
    try {
        aktualneZadania = await apiFetch.get('/api/zadania');
        renderujTablice();
    } catch (e) {
        console.error(e);
    }
}

async function zaladujArchiwum() {
    try {
        aktualneArchiwum = await apiFetch.get('/api/zadania/archiwum');
        renderujArchiwum();
    } catch (e) {
        console.error(e);
    }
}

const modal = document.getElementById('modal-task');
const selectPrzypisany = document.getElementById('task-przypisany');
const templateSelect = document.getElementById('template-user-select');
if (selectPrzypisany && templateSelect) {
    selectPrzypisany.innerHTML = templateSelect.innerHTML;
}

function otworzModalNowe() {
    edytowaneZadanieId = null;
    wybranyStatusWModalu = 'DO_ZROBIENIA';
    document.getElementById('modal-task-title').textContent = 'Nowe zadanie';
    document.getElementById('task-tytul').value = '';
    document.getElementById('task-opis').value = '';
    if (selectPrzypisany) selectPrzypisany.value = '';
    document.getElementById('status-block').style.display = 'none';
    document.getElementById('subtasks-block').style.display = 'none';
    document.getElementById('btn-delete-task').style.display = 'none';
    document.getElementById('btn-archive-task').style.display = 'none';
    document.getElementById('btn-unarchive-task').style.display = 'none';
    modal.classList.remove('hidden');
}

async function otworzZadanie(id, zArchiwum) {
    const zadanie = await apiFetch.get('/api/zadania/' + id);
    edytowaneZadanieId = id;
    wybranyStatusWModalu = zadanie.status;

    document.getElementById('modal-task-title').textContent = 'Edycja zadania';
    document.getElementById('task-tytul').value = zadanie.tytul;
    document.getElementById('task-opis').value = zadanie.opis || '';
    if (selectPrzypisany) selectPrzypisany.value = zadanie.przypisanyDo || '';

    document.getElementById('status-block').style.display = 'block';
    zaznaczStatusWModalu(zadanie.status);

    document.getElementById('subtasks-block').style.display = 'block';
    renderujPodzadania(zadanie.podzadania || []);

    document.getElementById('btn-delete-task').style.display = 'inline-block';
    document.getElementById('btn-archive-task').style.display = zArchiwum ? 'none' : 'inline-block';
    document.getElementById('btn-unarchive-task').style.display = zArchiwum ? 'inline-block' : 'none';

    modal.classList.remove('hidden');
}

function zaznaczStatusWModalu(status) {
    wybranyStatusWModalu = status;
    document.querySelectorAll('#status-tabs button').forEach(b => {
        b.classList.toggle('active', b.dataset.status === status);
    });
}

document.querySelectorAll('#status-tabs button').forEach(b => {
    b.addEventListener('click', () => zaznaczStatusWModalu(b.dataset.status));
});

function renderujPodzadania(lista) {
    const kontener = document.getElementById('subtask-list');
    if (!kontener) return;
    if (!lista.length) {
        kontener.innerHTML = '<div class="empty-column">Brak podzadan</div>';
        return;
    }
    kontener.innerHTML = lista.map(p =>
        '<div class="subtask-item" data-id="' + p.id + '">' +
        '<input type="checkbox" ' + (p.wykonane ? 'checked' : '') + '>' +
        '<span class="' + (p.wykonane ? 'done' : '') + '">' + escapeHtml(p.tytul) + '</span>' +
        '<button type="button" data-action="usun">Usun</button>' +
        '</div>'
    ).join('');

    kontener.querySelectorAll('.subtask-item').forEach(item => {
        const id = Number(item.dataset.id);
        item.querySelector('input[type=checkbox]').addEventListener('change', async e => {
            await apiFetch.patch('/api/zadania/podzadania/' + id + '/wykonane', { wykonane: e.target.checked });
            await odswiezPoAkcji();
        });
        item.querySelector('button[data-action=usun]').addEventListener('click', async () => {
            await apiFetch.delete('/api/zadania/podzadania/' + id);
            const zadanie = await apiFetch.get('/api/zadania/' + edytowaneZadanieId);
            renderujPodzadania(zadanie.podzadania || []);
            await odswiezPoAkcji();
        });
    });
}

const btnAddSubtask = document.getElementById('btn-add-subtask');
if (btnAddSubtask) {
    btnAddSubtask.addEventListener('click', async () => {
        const input = document.getElementById('new-subtask-tytul');
        if (!input.value.trim() || !edytowaneZadanieId) return;
        await apiFetch.post('/api/zadania/' + edytowaneZadanieId + '/podzadania', { tytul: input.value.trim() });
        input.value = '';
        const zadanie = await apiFetch.get('/api/zadania/' + edytowaneZadanieId);
        renderujPodzadania(zadanie.podzadania || []);
        await odswiezPoAkcji();
    });
}

const btnSaveTask = document.getElementById('btn-save-task');
if (btnSaveTask) {
    btnSaveTask.addEventListener('click', async () => {
        const tytul = document.getElementById('task-tytul').value.trim();
        if (!tytul) return;
        const opis = document.getElementById('task-opis').value;
        const przypisanyDo = selectPrzypisany ? selectPrzypisany.value : '';

        if (edytowaneZadanieId) {
            await apiFetch.put('/api/zadania/' + edytowaneZadanieId, { tytul, opis, przypisanyDo });
            await apiFetch.patch('/api/zadania/' + edytowaneZadanieId + '/status', { status: wybranyStatusWModalu });
        } else {
            await apiFetch.post('/api/zadania', { tytul, opis, przypisanyDo });
        }
        modal.classList.add('hidden');
        await odswiezPoAkcji();
    });
}

const btnDeleteTask = document.getElementById('btn-delete-task');
if (btnDeleteTask) {
    btnDeleteTask.addEventListener('click', async () => {
        if (!edytowaneZadanieId) return;
        if (!confirm('Na pewno usunac to zadanie wraz z podzadaniami?')) return;
        await apiFetch.delete('/api/zadania/' + edytowaneZadanieId);
        modal.classList.add('hidden');
        await odswiezPoAkcji();
    });
}

const btnArchiveTask = document.getElementById('btn-archive-task');
if (btnArchiveTask) {
    btnArchiveTask.addEventListener('click', async () => {
        if (!edytowaneZadanieId) return;
        await apiFetch.patch('/api/zadania/' + edytowaneZadanieId + '/archiwizuj', {});
        modal.classList.add('hidden');
        await odswiezPoAkcji();
    });
}

const btnUnarchiveTask = document.getElementById('btn-unarchive-task');
if (btnUnarchiveTask) {
    btnUnarchiveTask.addEventListener('click', async () => {
        if (!edytowaneZadanieId) return;
        await apiFetch.patch('/api/zadania/' + edytowaneZadanieId + '/przywroc', {});
        modal.classList.add('hidden');
        await odswiezPoAkcji();
    });
}

const modalTaskClose = document.getElementById('modal-task-close');
if (modalTaskClose) {
    modalTaskClose.addEventListener('click', () => modal.classList.add('hidden'));
}
if (modal) {
    modal.addEventListener('click', e => { if (e.target === modal) modal.classList.add('hidden'); });
}

const btnNewTask = document.getElementById('btn-new-task');
if (btnNewTask) {
    btnNewTask.addEventListener('click', otworzModalNowe);
}

async function odswiezPoAkcji() {
    await zaladujTablice();
    if (trybArchiwum) await zaladujArchiwum();
}

const btnToggleArchive = document.getElementById('btn-toggle-archive');
if (btnToggleArchive) {
    btnToggleArchive.addEventListener('click', async () => {
        trybArchiwum = !trybArchiwum;
        document.getElementById('board-columns').style.display = trybArchiwum ? 'none' : 'grid';
        document.getElementById('archive-columns').style.display = trybArchiwum ? 'grid' : 'none';
        btnToggleArchive.textContent = trybArchiwum ? 'Wroc do tablicy' : 'Pokaz archiwum';
        btnNewTask.style.display = trybArchiwum ? 'none' : 'inline-block';
        if (trybArchiwum) await zaladujArchiwum();
    });
}

if (document.getElementById('board-columns')) {
    zaladujTablice();
}