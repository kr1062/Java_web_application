'use strict';

/* =====================================================================
 * ИСНУ — клиентская часть. Работает с сервером только через REST API,
 * авторизация — JWT-токен в заголовке Authorization.
 * ===================================================================== */

let token = localStorage.getItem('token');
let currentUser = JSON.parse(localStorage.getItem('user') || 'null');
let currentTaxpayerId = null;
let currentAccruals = [];
let taxpayersCache = [];
let allDeclarationsCache = [];
let taxTypesCache = [];
let chartStatus = null;
let chartType = null;
let debounceTimer = null;
let modalSaveFn = null;
let currentSection = null;

const sortState = {
    taxpayers: { field: 'id', dir: 1 },
    declarations: { field: 'id', dir: -1 }
};

const ROLE_LABELS = { ADMIN: 'Администратор', INSPECTOR: 'Инспектор', TAXPAYER: 'Налогоплательщик' };
const TYPE_LABELS = { LEGAL_ENTITY: 'Юр. лицо', INDIVIDUAL: 'Физ. лицо', INDIVIDUAL_ENTREPRENEUR: 'ИП' };
const STATUS_LABELS = {
    PAID: 'Оплачено', OVERDUE: 'Просрочено', ACCRUED: 'Начислено', PARTIALLY_PAID: 'Частично оплачено',
    DRAFT: 'Черновик', SUBMITTED: 'На проверке', APPROVED: 'Одобрена', REJECTED: 'Отклонена'
};

/* ---------- Утилиты ---------- */

/** Экранирует спецсимволы HTML: защищает от XSS при выводе данных из БД. */
function esc(value) {
    if (value === null || value === undefined) return '';
    return String(value)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

function isStaff() {
    return currentUser && (currentUser.role === 'ADMIN' || currentUser.role === 'INSPECTOR');
}

function todayIso() {
    const d = new Date();
    const pad = n => String(n).padStart(2, '0');
    return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
}

function formatDate(iso) {
    if (!iso) return '—';
    const [y, m, d] = String(iso).split('-');
    return d && m && y ? `${d}.${m}.${y}` : esc(iso);
}

function formatMoney(n) {
    if (n === null || n === undefined) return '—';
    return new Intl.NumberFormat('ru-RU', { style: 'currency', currency: 'RUB', minimumFractionDigits: 2 }).format(n);
}

function typeLabel(t) { return TYPE_LABELS[t] || esc(t); }
function statusLabel(s) { return STATUS_LABELS[s] || esc(s); }
function roleLabel(r) { return ROLE_LABELS[r] || esc(r); }

function statusBadge(s) {
    return `<span class="status-badge status-${esc(s)}">${statusLabel(s)}</span>`;
}

function emptyRow(colspan, text) {
    return `<tr><td colspan="${colspan}" class="empty-cell">${esc(text)}</td></tr>`;
}

function toast(msg, type = 'info') {
    const container = document.getElementById('toast-container');
    const el = document.createElement('div');
    el.className = 'toast ' + type;
    el.textContent = msg;
    container.appendChild(el);
    setTimeout(() => el.remove(), 4000);
}

function compare(a, b) {
    if (a === null || a === undefined) return 1;
    if (b === null || b === undefined) return -1;
    if (typeof a === 'number' && typeof b === 'number') return a - b;
    return String(a).localeCompare(String(b), 'ru', { numeric: true });
}

/* ---------- Запросы к API ---------- */

async function api(url, method = 'GET', body = null) {
    const opts = { method, headers: {} };
    if (token) opts.headers['Authorization'] = 'Bearer ' + token;
    if (body instanceof FormData) {
        opts.body = body;
    } else if (body !== null) {
        opts.headers['Content-Type'] = 'application/json';
        opts.body = JSON.stringify(body);
    }

    let res;
    try {
        res = await fetch(url, opts);
    } catch (e) {
        throw new Error('Нет соединения с сервером');
    }

    const isJson = (res.headers.get('content-type') || '').includes('application/json');
    const data = isJson ? await res.json().catch(() => null) : null;

    if (res.status === 401 && token) {
        doLogout(true);
        throw new Error('Сеанс истёк, войдите снова');
    }
    if (!res.ok) {
        const message = (data && data.message) || {
            400: 'Некорректные данные', 403: 'Недостаточно прав', 404: 'Запись не найдена',
            409: 'Конфликт данных', 413: 'Файл слишком большой'
        }[res.status] || ('Ошибка сервера (' + res.status + ')');
        const err = new Error(message);
        err.details = data && data.details;
        throw err;
    }
    return data;
}

/* ---------- Вход и выход ---------- */

document.addEventListener('DOMContentLoaded', async () => {
    document.getElementById('modal-save-btn').addEventListener('click', onModalSave);
    document.addEventListener('keydown', e => { if (e.key === 'Escape') closeModal(); });
    document.getElementById('modal-overlay').addEventListener('mousedown', e => {
        if (e.target.id === 'modal-overlay') closeModal();
    });

    if (token && currentUser) {
        try {
            const me = await api('/api/v1/auth/me');
            currentUser = { email: me.email, role: me.role, fullName: me.fullName, taxpayerId: me.taxpayerId };
            localStorage.setItem('user', JSON.stringify(currentUser));
            showApp();
        } catch (e) {
            doLogout(true);
        }
    } else {
        document.getElementById('login-page').style.display = 'flex';
    }
});

async function doLogin() {
    const email = document.getElementById('login-email').value.trim();
    const password = document.getElementById('login-password').value;
    const errEl = document.getElementById('login-error');
    const btn = document.getElementById('login-btn');
    errEl.textContent = '';

    if (!email || !password) {
        errEl.textContent = 'Введите email и пароль';
        return;
    }

    btn.disabled = true;
    try {
        token = null;
        const data = await api('/api/v1/auth/login', 'POST', { email, password });
        token = data.token;
        currentUser = { email: data.email, role: data.role, fullName: data.fullName, taxpayerId: data.taxpayerId };
        localStorage.setItem('token', token);
        localStorage.setItem('user', JSON.stringify(currentUser));
        document.getElementById('login-password').value = '';
        showApp();
    } catch (e) {
        errEl.textContent = e.message;
    } finally {
        btn.disabled = false;
    }
}

function fillDemo(email) {
    document.getElementById('login-email').value = email;
    document.getElementById('login-password').value = 'password';
    document.getElementById('login-password').focus();
}

function doLogout(silent) {
    localStorage.removeItem('token');
    localStorage.removeItem('user');
    token = null;
    currentUser = null;
    currentTaxpayerId = null;
    closeModal();
    document.getElementById('app-page').style.display = 'none';
    document.getElementById('login-page').style.display = 'flex';
    document.body.className = '';
    if (silent !== true) toast('Вы вышли из системы', 'info');
}

function showApp() {
    document.getElementById('login-page').style.display = 'none';
    document.getElementById('app-page').style.display = 'flex';
    document.body.className = 'role-' + currentUser.role;

    const displayName = currentUser.fullName || currentUser.email.split('@')[0];
    document.getElementById('user-name').textContent = displayName;
    document.getElementById('user-name').title = currentUser.email;
    document.getElementById('user-role').textContent = roleLabel(currentUser.role);
    document.getElementById('user-avatar').textContent = displayName[0].toUpperCase();

    const staff = isStaff();
    document.getElementById('nav-dashboard').style.display = staff ? 'flex' : 'none';
    document.getElementById('nav-taxpayers').style.display = staff ? 'flex' : 'none';
    document.getElementById('nav-declarations').style.display = staff ? 'flex' : 'none';
    document.getElementById('nav-users').style.display = currentUser.role === 'ADMIN' ? 'flex' : 'none';
    document.getElementById('nav-my-card').style.display = staff ? 'none' : 'flex';
    document.getElementById('btn-add-taxpayer').style.display = staff ? 'inline-flex' : 'none';

    loadTaxTypes();

    if (staff) {
        showSection('dashboard');
    } else {
        openMyCard();
    }
}

function openMyCard() {
    if (currentUser.taxpayerId) {
        openTaxpayerCard(currentUser.taxpayerId);
    } else {
        showSection('about');
        toast('К вашей учётной записи не привязана карточка налогоплательщика. Обратитесь к инспектору.', 'error');
    }
}

/* ---------- Навигация ---------- */

function showSection(name) {
    currentSection = name;
    document.querySelectorAll('.page-section').forEach(s => s.style.display = 'none');
    const target = document.getElementById('section-' + name);
    if (target) target.style.display = 'block';

    document.querySelectorAll('.nav-item').forEach(b => b.classList.remove('active'));
    const navName = name === 'taxpayer-card' ? (isStaff() ? 'taxpayers' : 'my-card') : name;
    const btn = document.querySelector(`.nav-item[data-section="${navName}"]`);
    if (btn) btn.classList.add('active');

    if (name === 'dashboard') loadDashboard();
    if (name === 'taxpayers') loadTaxpayers();
    if (name === 'declarations') loadAllDeclarations();
    if (name === 'users') loadUsers();
    if (name === 'rates') loadRates();
    window.scrollTo(0, 0);
}

async function loadTaxTypes() {
    try {
        taxTypesCache = await api('/api/v1/tax-types') || [];
    } catch (e) {
        toast('Не удалось загрузить виды налогов: ' + e.message, 'error');
    }
}

/* ---------- Дашборд ---------- */

async function loadDashboard() {
    try {
        const [summary, byStatus, byType] = await Promise.all([
            api('/api/v1/statistics/summary'),
            api('/api/v1/statistics/by-status'),
            api('/api/v1/statistics/by-type')
        ]);

        document.getElementById('stat-taxpayers').textContent = summary.totalTaxpayers;
        document.getElementById('stat-total-amount').textContent = formatMoney(summary.totalAmount);
        document.getElementById('stat-total-paid').textContent = 'оплачено ' + formatMoney(summary.totalPaid);
        document.getElementById('stat-total-debt').textContent = formatMoney(summary.totalDebt);
        document.getElementById('stat-declarations').textContent = summary.totalDeclarations;
        document.getElementById('stat-pending').textContent = 'на проверке: ' + summary.pendingDeclarations;

        renderStatusChart(byStatus);
        renderTypeChart(byType);
    } catch (e) { toast(e.message, 'error'); }
}

function chartsAvailable() {
    if (typeof Chart === 'undefined') {
        document.querySelectorAll('.chart-card canvas').forEach(c => {
            c.replaceWith(Object.assign(document.createElement('p'), {
                className: 'empty-cell', textContent: 'Библиотека диаграмм недоступна (нет доступа к интернету)'
            }));
        });
        return false;
    }
    return true;
}

function renderStatusChart(data) {
    if (!chartsAvailable()) return;
    const ctx = document.getElementById('chart-status');
    if (!ctx) return;
    if (chartStatus) chartStatus.destroy();
    chartStatus = new Chart(ctx, {
        type: 'doughnut',
        data: {
            labels: ['Оплачено', 'Просрочено', 'Начислено', 'Частично оплачено'],
            datasets: [{
                data: [data.PAID || 0, data.OVERDUE || 0, data.ACCRUED || 0, data.PARTIALLY_PAID || 0],
                backgroundColor: ['#15803d', '#b91c1c', '#1d4ed8', '#b45309'], borderWidth: 0
            }]
        },
        options: { responsive: true, maintainAspectRatio: false, plugins: { legend: { position: 'bottom' } } }
    });
}

function renderTypeChart(data) {
    if (!chartsAvailable()) return;
    const ctx = document.getElementById('chart-type');
    if (!ctx) return;
    if (chartType) chartType.destroy();
    chartType = new Chart(ctx, {
        type: 'bar',
        data: {
            labels: ['Юр. лица', 'Физ. лица', 'ИП'],
            datasets: [{
                label: 'Количество',
                data: [data.LEGAL_ENTITY || 0, data.INDIVIDUAL || 0, data.INDIVIDUAL_ENTREPRENEUR || 0],
                backgroundColor: ['#1d4ed8', '#15803d', '#b45309'], borderRadius: 4
            }]
        },
        options: {
            responsive: true, maintainAspectRatio: false,
            plugins: { legend: { display: false } },
            scales: { y: { beginAtZero: true, ticks: { stepSize: 1, precision: 0 } } }
        }
    });
}

/* ---------- Налогоплательщики ---------- */

async function loadTaxpayers() {
    try {
        const query = document.getElementById('filter-name').value.trim();
        const type = document.getElementById('filter-type').value;
        const params = new URLSearchParams();
        if (query) params.set('query', query);
        if (type) params.set('type', type);
        const url = params.toString() ? '/api/v1/taxpayers/search?' + params : '/api/v1/taxpayers';

        const data = await api(url);
        taxpayersCache = (data && data.responses) || [];
        renderTaxpayers();
    } catch (e) { toast(e.message, 'error'); }
}

function debounceLoad() {
    clearTimeout(debounceTimer);
    debounceTimer = setTimeout(loadTaxpayers, 300);
}

function resetTaxpayerFilters() {
    document.getElementById('filter-name').value = '';
    document.getElementById('filter-type').value = '';
    loadTaxpayers();
}

function sortTable(field) {
    const s = sortState.taxpayers;
    s.dir = s.field === field ? -s.dir : 1;
    s.field = field;
    renderTaxpayers();
}

function updateSortIndicators(tableId, state) {
    document.querySelectorAll(`#${tableId} th[data-sort]`).forEach(th => {
        th.classList.remove('sort-asc', 'sort-desc');
        if (th.dataset.sort === state.field) th.classList.add(state.dir > 0 ? 'sort-asc' : 'sort-desc');
    });
}

function renderTaxpayers() {
    const s = sortState.taxpayers;
    const list = [...taxpayersCache].sort((a, b) => s.dir * compare(a[s.field], b[s.field]));
    updateSortIndicators('taxpayers-table', s);
    document.getElementById('taxpayers-count').textContent = 'Найдено: ' + list.length;

    const tbody = document.getElementById('taxpayers-tbody');
    if (!list.length) {
        const filtered = document.getElementById('filter-name').value || document.getElementById('filter-type').value;
        tbody.innerHTML = emptyRow(6, filtered ? 'По заданным условиям ничего не найдено' : 'Нет данных');
        return;
    }
    tbody.innerHTML = list.map(t => `
        <tr>
            <td>${esc(t.id)}</td>
            <td><code>${esc(t.inn)}</code></td>
            <td><strong>${esc(t.name)}</strong></td>
            <td>${typeLabel(t.taxpayerType)}</td>
            <td>${formatDate(t.registrationDate)}</td>
            <td class="actions">
                <button class="btn btn-primary btn-sm" onclick="openTaxpayerCard(${Number(t.id)})">Открыть</button>
                ${isStaff() ? `<button class="btn btn-ghost btn-sm" title="Изменить" onclick="openTaxpayerModal(${Number(t.id)})">✏️</button>` : ''}
                ${currentUser.role === 'ADMIN' ? `<button class="btn btn-danger btn-sm" title="Удалить" onclick="deleteTaxpayer(${Number(t.id)})">🗑</button>` : ''}
            </td>
        </tr>
    `).join('');
}

async function openTaxpayerCard(id) {
    currentTaxpayerId = id;
    try {
        const data = await api(`/api/v1/taxpayers/${id}`);
        currentAccruals = data.accruals || [];

        document.getElementById('btn-back-taxpayers').style.display = isStaff() ? 'inline-flex' : 'none';
        document.getElementById('btn-edit-taxpayer').style.display = isStaff() ? 'inline-flex' : 'none';

        const debt = currentAccruals.filter(a => a.status !== 'PAID')
            .reduce((sum, a) => sum + Number(a.amount) - Number(a.paidAmount), 0);

        document.getElementById('taxpayer-card-header').innerHTML = `
            <div class="taxpayer-title">
                <h2>${esc(data.name)}</h2>
                <div class="debt-chip ${debt > 0 ? 'has-debt' : ''}">Задолженность: ${formatMoney(debt)}</div>
            </div>
            <div class="taxpayer-info-grid">
                <div class="taxpayer-info-item"><div class="label">ИНН</div><div class="value">${esc(data.inn)}</div></div>
                <div class="taxpayer-info-item"><div class="label">КПП</div><div class="value">${esc(data.kpp) || '—'}</div></div>
                <div class="taxpayer-info-item"><div class="label">ОГРН</div><div class="value">${esc(data.ogrn) || '—'}</div></div>
                <div class="taxpayer-info-item"><div class="label">Тип</div><div class="value">${typeLabel(data.taxpayerType)}</div></div>
                <div class="taxpayer-info-item"><div class="label">Адрес</div><div class="value">${esc(data.address) || '—'}</div></div>
                <div class="taxpayer-info-item"><div class="label">Телефон</div><div class="value">${esc(data.phone) || '—'}</div></div>
                <div class="taxpayer-info-item"><div class="label">Email</div><div class="value">${esc(data.email) || '—'}</div></div>
                <div class="taxpayer-info-item"><div class="label">Дата регистрации</div><div class="value">${formatDate(data.registrationDate)}</div></div>
                <div class="taxpayer-info-item"><div class="label">Код инспекции</div><div class="value">${esc(data.taxInspectorateCode) || '—'}</div></div>
            </div>
        `;
        showSection('taxpayer-card');
        showCardTab('accruals');
    } catch (e) { toast(e.message, 'error'); }
}

function showCardTab(tab) {
    document.querySelectorAll('.tab-content').forEach(c => c.style.display = 'none');
    document.getElementById('tab-' + tab).style.display = 'block';
    document.querySelectorAll('.tab').forEach(b => b.classList.remove('active'));
    const btn = document.querySelector(`.tab[data-tab="${tab}"]`);
    if (btn) btn.classList.add('active');

    const taxpayer = currentUser.role === 'TAXPAYER';
    document.getElementById('btn-add-accrual').style.display = taxpayer ? 'none' : 'inline-flex';
    document.getElementById('btn-add-declaration').style.display = taxpayer ? 'inline-flex' : 'none';

    if (tab === 'accruals') loadAccruals();
    if (tab === 'declarations') loadTaxpayerDeclarations();
    if (tab === 'payments') loadPayments();
}

async function loadAccruals() {
    try {
        currentAccruals = await api(`/api/v1/accruals/taxpayer/${currentTaxpayerId}`) || [];
        const tbody = document.getElementById('accruals-tbody');
        if (!currentAccruals.length) { tbody.innerHTML = emptyRow(8, 'Нет начислений'); return; }

        tbody.innerHTML = currentAccruals.map(a => {
            const remaining = Number(a.amount) - Number(a.paidAmount);
            const actions = [];
            if (a.status !== 'PAID') {
                actions.push(`<button class="btn btn-primary btn-sm" onclick="openPaymentModal(${Number(a.id)})">Оплатить</button>`);
            }
            if (isStaff()) {
                actions.push(`<button class="btn btn-danger btn-sm" title="Удалить" onclick="deleteAccrual(${Number(a.id)})">🗑</button>`);
            }
            return `
            <tr>
                <td>${esc(a.taxTypeName)}</td>
                <td>${esc(a.period)}</td>
                <td>${formatMoney(a.amount)}</td>
                <td>${formatMoney(a.paidAmount)}</td>
                <td>${a.status === 'PAID' ? '—' : formatMoney(remaining)}</td>
                <td>${statusBadge(a.status)}</td>
                <td>${formatDate(a.dueDate)}</td>
                <td class="actions">${actions.join('') || '—'}</td>
            </tr>`;
        }).join('');
    } catch (e) { toast(e.message, 'error'); }
}

async function loadTaxpayerDeclarations() {
    try {
        const list = await api(`/api/v1/declarations/taxpayer/${currentTaxpayerId}`) || [];
        const tbody = document.getElementById('declarations-tbody');
        if (!list.length) { tbody.innerHTML = emptyRow(7, 'Нет деклараций'); return; }
        tbody.innerHTML = list.map(d => `
            <tr>
                <td>${esc(d.taxTypeName)}</td>
                <td>${esc(d.period)}</td>
                <td>${formatMoney(d.declaredAmount)}</td>
                <td>${statusBadge(d.status)}</td>
                <td>${esc(d.rejectionReason) || '—'}</td>
                <td><button class="btn btn-ghost btn-sm" onclick="openFileUpload(${Number(d.id)}, '${esc(d.status)}')">📎 Файлы</button></td>
                <td class="actions">${declarationActions(d)}</td>
            </tr>
        `).join('');
    } catch (e) { toast(e.message, 'error'); }
}

function declarationActions(d) {
    if (d.status === 'DRAFT' && currentUser.role === 'TAXPAYER') {
        return `<button class="btn btn-primary btn-sm" onclick="submitDeclaration(${Number(d.id)})">Отправить на проверку</button>`;
    }
    if (d.status === 'SUBMITTED' && isStaff()) {
        return `<button class="btn btn-success btn-sm" onclick="reviewDecl(${Number(d.id)},'APPROVED')">✓ Одобрить</button>
                <button class="btn btn-danger btn-sm" onclick="reviewDecl(${Number(d.id)},'REJECTED')">✗ Отклонить</button>`;
    }
    return '—';
}

async function loadPayments() {
    try {
        const list = await api(`/api/v1/payments/taxpayer/${currentTaxpayerId}`) || [];
        const tbody = document.getElementById('payments-tbody');
        if (!list.length) { tbody.innerHTML = emptyRow(4, 'Нет платежей'); return; }
        const accrualNames = {};
        currentAccruals.forEach(a => { accrualNames[a.id] = `${a.taxTypeName}, ${a.period}`; });
        tbody.innerHTML = list.map(p => `
            <tr>
                <td>${formatMoney(p.amount)}</td>
                <td>${formatDate(p.paymentDate)}</td>
                <td>${esc(p.documentNumber) || '—'}</td>
                <td>${p.taxAccrualId ? esc(accrualNames[p.taxAccrualId] || ('№ ' + p.taxAccrualId)) : 'без привязки'}</td>
            </tr>
        `).join('');
    } catch (e) { toast(e.message, 'error'); }
}

/* ---------- Все декларации (инспектор) ---------- */

async function loadAllDeclarations() {
    try {
        const [all, taxpayersData] = await Promise.all([api('/api/v1/declarations'), api('/api/v1/taxpayers')]);
        const taxpayerMap = {};
        ((taxpayersData && taxpayersData.responses) || []).forEach(t => { taxpayerMap[t.id] = t.name; });
        allDeclarationsCache = (all || []).map(d => ({ ...d, taxpayerName: taxpayerMap[d.taxpayerId] || 'Неизвестный' }));
        renderAllDeclarations();
    } catch (e) { toast(e.message, 'error'); }
}

function sortDeclarations(field) {
    const s = sortState.declarations;
    s.dir = s.field === field ? -s.dir : 1;
    s.field = field;
    renderAllDeclarations();
}

function renderAllDeclarations() {
    const status = document.getElementById('decl-filter-status').value;
    const query = document.getElementById('decl-filter-name').value.trim().toLowerCase();
    const s = sortState.declarations;
    const list = allDeclarationsCache
        .filter(d => !status || d.status === status)
        .filter(d => !query || d.taxpayerName.toLowerCase().includes(query) || String(d.period).toLowerCase().includes(query))
        .sort((a, b) => s.dir * compare(a[s.field], b[s.field]));
    updateSortIndicators('declarations-table', s);

    const tbody = document.getElementById('all-declarations-tbody');
    if (!list.length) { tbody.innerHTML = emptyRow(8, 'Нет деклараций, соответствующих условиям'); return; }
    tbody.innerHTML = list.map(d => `
        <tr>
            <td>${esc(d.id)}</td>
            <td><a href="#" class="link" onclick="event.preventDefault(); openTaxpayerCard(${Number(d.taxpayerId)})">${esc(d.taxpayerName)}</a></td>
            <td>${esc(d.taxTypeName)}</td>
            <td>${esc(d.period)}</td>
            <td>${formatMoney(d.declaredAmount)}</td>
            <td>${statusBadge(d.status)}</td>
            <td><button class="btn btn-ghost btn-sm" onclick="openFileUpload(${Number(d.id)}, '${esc(d.status)}')">📎 Файлы</button></td>
            <td class="actions">${declarationActions(d)}</td>
        </tr>
    `).join('');
}

async function submitDeclaration(id) {
    if (!confirm('Отправить декларацию на проверку? После отправки изменить её будет нельзя.')) return;
    try {
        await api(`/api/v1/declarations/${id}/submit`, 'PUT');
        toast('Декларация отправлена на проверку', 'success');
        loadTaxpayerDeclarations();
    } catch (e) { toast(e.message, 'error'); }
}

function reviewDecl(id, status) {
    if (status === 'APPROVED') {
        if (!confirm('Одобрить декларацию? Будет автоматически создано начисление налога по действующей ставке.')) return;
        doReview(id, status, null);
        return;
    }
    openModal('Отклонение декларации', `
        <div class="form-group">
            <label for="r-reason">Причина отказа <span class="req">*</span></label>
            <textarea id="r-reason" rows="3" maxlength="500" placeholder="Например: неверно указан код ОКТМО"></textarea>
        </div>`, async () => {
        const reason = document.getElementById('r-reason').value.trim();
        if (!reason) throw new Error('Укажите причину отказа');
        await doReview(id, status, reason, true);
    }, 'Отклонить');
}

async function doReview(id, status, reason, rethrow) {
    try {
        const params = new URLSearchParams({ status });
        if (reason) params.set('reason', reason);
        await api(`/api/v1/declarations/${id}/review?${params}`, 'PUT');
        toast('Декларация ' + (status === 'APPROVED' ? 'одобрена, начисление создано' : 'отклонена'), 'success');
        if (currentSection === 'declarations') loadAllDeclarations();
        if (currentSection === 'taxpayer-card') loadTaxpayerDeclarations();
    } catch (e) {
        if (rethrow) throw e;
        toast(e.message, 'error');
    }
}

/* ---------- Пользователи ---------- */

async function loadUsers() {
    try {
        const data = await api('/api/v1/admin/users');
        const tbody = document.getElementById('users-tbody');
        const list = (data && data.responses) || [];
        if (!list.length) { tbody.innerHTML = emptyRow(6, 'Нет данных'); return; }

        tbody.innerHTML = list.map(u => {
            const self = u.email === currentUser.email;
            return `
            <tr>
                <td>${esc(u.id)}</td>
                <td>${esc(u.email) || '—'}</td>
                <td>${esc(u.fullName) || '—'}</td>
                <td><span class="role-badge role-${esc(String(u.role).toLowerCase())}">${roleLabel(u.role)}</span></td>
                <td>${u.isActive ? 'Активен' : 'Заблокирован'}</td>
                <td class="actions">
                    <button class="btn btn-ghost btn-sm" title="Профиль" onclick="openUserProfile(${Number(u.id)})">👁️</button>
                    ${self ? '<span class="muted">это вы</span>' : `<button class="btn btn-danger btn-sm" onclick="deleteUser(${Number(u.id)})">Удалить</button>`}
                </td>
            </tr>`;
        }).join('');
    } catch (e) { toast(e.message, 'error'); }
}

async function openUserProfile(id) {
    try {
        const user = await api(`/api/v1/admin/users/${id}`);
        const html = `
            <div class="profile-head">
                <div class="profile-avatar">${esc(user.fullName ? user.fullName[0].toUpperCase() : '?')}</div>
                <h3>${esc(user.fullName) || 'Без имени'}</h3>
                <p class="muted">${esc(user.email)}</p>
                <span class="role-badge role-${esc(String(user.role).toLowerCase())}">${roleLabel(user.role)}</span>
            </div>
            <div class="profile-rows">
                <div><span class="muted">ID:</span><strong>${esc(user.id)}</strong></div>
                <div><span class="muted">Роль:</span><strong>${roleLabel(user.role)}</strong></div>
                <div><span class="muted">Статус:</span><strong>${user.isActive ? 'Активен' : 'Заблокирован'}</strong></div>
            </div>`;
        openModal('Профиль пользователя', html, null);
    } catch (e) { toast(e.message, 'error'); }
}

async function deleteUser(id) {
    if (!confirm('Удалить пользователя? Связанные с ним записи останутся в системе, но потеряют привязку к учётной записи.')) return;
    try {
        await api(`/api/v1/admin/users/${id}`, 'DELETE');
        toast('Пользователь удалён', 'success');
        loadUsers();
    } catch (e) { toast(e.message, 'error'); }
}

async function deleteTaxpayer(id) {
    if (!confirm('Удалить налогоплательщика? Все его начисления, декларации и платежи также будут удалены.')) return;
    try {
        await api(`/api/v1/taxpayers/${id}`, 'DELETE');
        toast('Налогоплательщик удалён', 'success');
        loadTaxpayers();
    } catch (e) { toast(e.message, 'error'); }
}

/* ---------- Ставки ---------- */

async function loadRates() {
    try {
        const list = await api('/api/v1/tax-rates') || [];
        const tbody = document.getElementById('rates-tbody');
        if (!list.length) { tbody.innerHTML = emptyRow(5, 'Нет данных'); return; }
        tbody.innerHTML = list.map(r => `
            <tr>
                <td>${esc(r.taxTypeName)}</td>
                <td><strong>${esc(r.rate)}%</strong></td>
                <td>${esc(r.regionCode) || 'вся РФ'}</td>
                <td>${formatDate(r.validFrom)}</td>
                <td>${r.validTo ? formatDate(r.validTo) : 'бессрочно'}</td>
            </tr>
        `).join('');
    } catch (e) { toast(e.message, 'error'); }
}

/* ---------- Модальное окно ---------- */

function openModal(title, bodyHtml, saveFn, saveLabel) {
    document.getElementById('modal-title').textContent = title;
    document.getElementById('modal-body').innerHTML = bodyHtml;
    document.getElementById('modal-overlay').classList.add('active');
    modalSaveFn = saveFn;
    const saveBtn = document.getElementById('modal-save-btn');
    saveBtn.style.display = saveFn ? 'inline-flex' : 'none';
    saveBtn.textContent = saveLabel || 'Сохранить';
    saveBtn.disabled = false;
    document.getElementById('modal-cancel-btn').textContent = saveFn ? 'Отмена' : 'Закрыть';
    const first = document.querySelector('#modal-body input:not([disabled]), #modal-body select, #modal-body textarea');
    if (first) setTimeout(() => first.focus(), 50);
}

function closeModal() {
    document.getElementById('modal-overlay').classList.remove('active');
    modalSaveFn = null;
}

async function onModalSave() {
    if (!modalSaveFn) return;
    const btn = document.getElementById('modal-save-btn');
    document.querySelectorAll('#modal-body .field-error').forEach(el => el.remove());
    btn.disabled = true;
    try {
        await modalSaveFn();
        closeModal();
    } catch (e) {
        showFieldErrors(e.details);
        toast(e.message, 'error');
    } finally {
        btn.disabled = false;
    }
}

/** Показывает ошибки валидации сервера под соответствующими полями формы. */
function showFieldErrors(details) {
    if (!details) return;
    Object.entries(details).forEach(([field, message]) => {
        const input = document.querySelector(`#modal-body [data-field="${field}"]`);
        if (input) {
            const el = document.createElement('div');
            el.className = 'field-error';
            el.textContent = message;
            input.insertAdjacentElement('afterend', el);
        }
    });
}

function val(id) {
    const el = document.getElementById(id);
    return el ? el.value.trim() : '';
}

/* ---------- Формы ---------- */

async function openTaxpayerModal(editId = null) {
    const isEdit = editId !== null;
    let t = null;
    if (isEdit) {
        try { t = await api(`/api/v1/taxpayers/${editId}`); } catch (e) { toast(e.message, 'error'); return; }
    }
    const html = `
        <div class="form-row">
            <div class="form-group"><label for="f-type">Тип <span class="req">*</span></label>
                <select id="f-type" data-field="taxpayerType" onchange="updateTaxpayerHints()">
                    <option value="LEGAL_ENTITY">Юридическое лицо</option>
                    <option value="INDIVIDUAL">Физическое лицо</option>
                    <option value="INDIVIDUAL_ENTREPRENEUR">Индивидуальный предприниматель</option>
                </select>
            </div>
            <div class="form-group"><label for="f-inn">ИНН <span class="req">*</span></label>
                <input id="f-inn" data-field="inn" inputmode="numeric" maxlength="12"></div>
        </div>
        <div class="form-row">
            <div class="form-group" id="g-kpp"><label for="f-kpp">КПП <span class="req">*</span></label>
                <input id="f-kpp" data-field="kpp" inputmode="numeric" maxlength="9"></div>
            <div class="form-group" id="g-ogrn"><label for="f-ogrn"><span id="l-ogrn">ОГРН</span> <span class="req">*</span></label>
                <input id="f-ogrn" data-field="ogrn" inputmode="numeric" maxlength="15"></div>
        </div>
        <div class="form-group"><label for="f-name">Наименование / ФИО <span class="req">*</span></label>
            <input id="f-name" data-field="name" maxlength="300"></div>
        <div class="form-group"><label for="f-address">Адрес</label><input id="f-address" data-field="address" maxlength="500"></div>
        <div class="form-row">
            <div class="form-group"><label for="f-phone">Телефон</label>
                <input id="f-phone" data-field="phone" maxlength="20" placeholder="+7 900 000-00-00"></div>
            <div class="form-group"><label for="f-email">Email</label>
                <input id="f-email" data-field="email" type="email" maxlength="100"></div>
        </div>
        <div class="form-row">
            <div class="form-group"><label for="f-regdate">Дата регистрации <span class="req">*</span></label>
                <input id="f-regdate" data-field="registrationDate" type="date" max="${todayIso()}"></div>
            <div class="form-group"><label for="f-code">Код инспекции</label>
                <input id="f-code" data-field="taxInspectorateCode" maxlength="10"></div>
        </div>
        <p class="hint" id="f-hint"></p>
    `;
    openModal(isEdit ? 'Изменение налогоплательщика' : 'Новый налогоплательщик', html, async () => {
        const type = val('f-type');
        const body = {
            inn: val('f-inn'),
            kpp: type === 'LEGAL_ENTITY' ? (val('f-kpp') || null) : null,
            ogrn: type === 'INDIVIDUAL' ? null : (val('f-ogrn') || null),
            name: val('f-name'),
            taxpayerType: type,
            address: val('f-address') || null,
            phone: val('f-phone') || null,
            email: val('f-email') || null,
            registrationDate: val('f-regdate') || null,
            taxInspectorateCode: val('f-code') || null
        };
        validateTaxpayer(body);
        if (isEdit) {
            await api(`/api/v1/taxpayers/${editId}`, 'PUT', body);
            toast('Данные налогоплательщика сохранены', 'success');
        } else {
            await api('/api/v1/taxpayers', 'POST', body);
            toast('Налогоплательщик добавлен', 'success');
        }
        if (currentSection === 'taxpayer-card') openTaxpayerCard(editId); else loadTaxpayers();
    });

    if (t) {
        document.getElementById('f-type').value = t.taxpayerType;
        document.getElementById('f-inn').value = t.inn || '';
        document.getElementById('f-kpp').value = t.kpp || '';
        document.getElementById('f-ogrn').value = t.ogrn || '';
        document.getElementById('f-name').value = t.name || '';
        document.getElementById('f-address').value = t.address || '';
        document.getElementById('f-phone').value = t.phone || '';
        document.getElementById('f-email').value = t.email || '';
        document.getElementById('f-regdate').value = t.registrationDate || '';
        document.getElementById('f-code').value = t.taxInspectorateCode || '';
    } else {
        document.getElementById('f-regdate').value = todayIso();
    }
    updateTaxpayerHints();
}

function updateTaxpayerHints() {
    const type = val('f-type');
    document.getElementById('g-kpp').style.display = type === 'LEGAL_ENTITY' ? 'block' : 'none';
    document.getElementById('g-ogrn').style.display = type === 'INDIVIDUAL' ? 'none' : 'block';
    document.getElementById('l-ogrn').textContent = type === 'INDIVIDUAL_ENTREPRENEUR' ? 'ОГРНИП' : 'ОГРН';
    document.getElementById('f-hint').textContent = {
        LEGAL_ENTITY: 'Юридическое лицо: ИНН — 10 цифр, КПП — 9 цифр, ОГРН — 13 цифр.',
        INDIVIDUAL: 'Физическое лицо: ИНН — 12 цифр.',
        INDIVIDUAL_ENTREPRENEUR: 'Индивидуальный предприниматель: ИНН — 12 цифр, ОГРНИП — 15 цифр.'
    }[type];
}

function validateTaxpayer(b) {
    if (!b.name) throw new Error('Укажите наименование');
    if (!b.registrationDate) throw new Error('Укажите дату регистрации');
    if (b.registrationDate > todayIso()) throw new Error('Дата регистрации не может быть в будущем');
    if (b.taxpayerType === 'LEGAL_ENTITY') {
        if (!/^\d{10}$/.test(b.inn)) throw new Error('ИНН юридического лица — 10 цифр');
        if (!/^\d{9}$/.test(b.kpp || '')) throw new Error('КПП — 9 цифр');
        if (!/^\d{13}$/.test(b.ogrn || '')) throw new Error('ОГРН — 13 цифр');
    } else {
        if (!/^\d{12}$/.test(b.inn)) throw new Error('ИНН физического лица и ИП — 12 цифр');
        if (b.taxpayerType === 'INDIVIDUAL_ENTREPRENEUR' && !/^\d{15}$/.test(b.ogrn || '')) {
            throw new Error('ОГРНИП — 15 цифр');
        }
    }
    if (b.email && !/^\S+@\S+\.\S+$/.test(b.email)) throw new Error('Некорректный email');
}

function editCurrentTaxpayer() { openTaxpayerModal(currentTaxpayerId); }

function taxTypeOptions() {
    if (!taxTypesCache.length) return '<option value="">— нет данных —</option>';
    return taxTypesCache.map(t => `<option value="${Number(t.id)}">${esc(t.name)}</option>`).join('');
}

function openAccrualModal() {
    const html = `
        <div class="form-group"><label for="a-taxtype">Вид налога <span class="req">*</span></label>
            <select id="a-taxtype" data-field="taxTypeId">${taxTypeOptions()}</select></div>
        <div class="form-group"><label for="a-period">Период <span class="req">*</span></label>
            <input id="a-period" data-field="period" placeholder="2026-Q1" maxlength="20"></div>
        <div class="form-row">
            <div class="form-group"><label for="a-accdate">Дата начисления <span class="req">*</span></label>
                <input id="a-accdate" data-field="accrualDate" type="date" value="${todayIso()}"></div>
            <div class="form-group"><label for="a-duedate">Срок уплаты <span class="req">*</span></label>
                <input id="a-duedate" data-field="dueDate" type="date"></div>
        </div>
        <div class="form-group"><label for="a-amount">Сумма, ₽ <span class="req">*</span></label>
            <input id="a-amount" data-field="amount" type="number" step="0.01" min="0.01"></div>
    `;
    openModal('Новое начисление', html, async () => {
        const period = val('a-period');
        const accDate = val('a-accdate');
        const dueDate = val('a-duedate');
        const amount = parseFloat(val('a-amount'));
        if (!val('a-taxtype')) throw new Error('Выберите вид налога');
        if (!period) throw new Error('Укажите период');
        if (!accDate || !dueDate) throw new Error('Укажите даты начисления и уплаты');
        if (dueDate < accDate) throw new Error('Срок уплаты не может быть раньше даты начисления');
        if (isNaN(amount) || amount <= 0) throw new Error('Сумма должна быть больше нуля');

        await api('/api/v1/accruals', 'POST', {
            taxpayerId: currentTaxpayerId,
            taxTypeId: parseInt(val('a-taxtype'), 10),
            period, accrualDate: accDate, dueDate, amount
        });
        toast('Начисление создано', 'success');
        openTaxpayerCard(currentTaxpayerId);
    });
}

async function deleteAccrual(id) {
    if (!confirm('Удалить начисление? Связанные платежи останутся, но потеряют привязку.')) return;
    try {
        await api(`/api/v1/accruals/${id}`, 'DELETE');
        toast('Начисление удалено', 'success');
        openTaxpayerCard(currentTaxpayerId);
    } catch (e) { toast(e.message, 'error'); }
}

function openDeclarationModal() {
    const html = `
        <div class="form-group"><label for="d-taxtype">Вид налога <span class="req">*</span></label>
            <select id="d-taxtype" data-field="taxTypeId">${taxTypeOptions()}</select></div>
        <div class="form-group"><label for="d-period">Период <span class="req">*</span></label>
            <input id="d-period" data-field="period" placeholder="2026-Q1" maxlength="20"></div>
        <div class="form-group"><label for="d-amount">Налоговая база, ₽ <span class="req">*</span></label>
            <input id="d-amount" data-field="declaredAmount" type="number" step="0.01" min="0.01"></div>
        <p class="hint">Декларация сохраняется как черновик. Отправьте её на проверку кнопкой в таблице.</p>
    `;
    openModal('Новая декларация', html, async () => {
        const period = val('d-period');
        const amount = parseFloat(val('d-amount'));
        if (!val('d-taxtype')) throw new Error('Выберите вид налога');
        if (!period) throw new Error('Введите период');
        if (isNaN(amount) || amount <= 0) throw new Error('Введите сумму больше нуля');

        await api('/api/v1/declarations', 'POST', {
            taxpayerId: currentTaxpayerId,
            taxTypeId: parseInt(val('d-taxtype'), 10),
            period, declaredAmount: amount
        });
        toast('Декларация создана (черновик)', 'success');
        loadTaxpayerDeclarations();
    });
}

/** Платёж: по конкретному начислению (accrualId) или с выбором из неоплаченных. */
function openPaymentModal(accrualId = null) {
    const unpaid = currentAccruals.filter(a => a.status !== 'PAID');
    const remainingOf = a => (Number(a.amount) - Number(a.paidAmount)).toFixed(2);
    const options = ['<option value="">— без привязки к начислению —</option>']
        .concat(unpaid.map(a => `<option value="${Number(a.id)}" data-rest="${remainingOf(a)}" ${a.id === accrualId ? 'selected' : ''}>
            ${esc(a.taxTypeName)}, ${esc(a.period)} — остаток ${formatMoney(remainingOf(a))}</option>`)).join('');
    const preset = unpaid.find(a => a.id === accrualId);

    const html = `
        <div class="form-group"><label for="p-accrual">Начисление</label>
            <select id="p-accrual" data-field="taxAccrualId" onchange="onPaymentAccrualChange()">${options}</select></div>
        <div class="form-group"><label for="p-amount">Сумма, ₽ <span class="req">*</span></label>
            <input id="p-amount" data-field="amount" type="number" step="0.01" min="0.01" value="${preset ? remainingOf(preset) : ''}"></div>
        <div class="form-group"><label for="p-date">Дата платежа <span class="req">*</span></label>
            <input id="p-date" data-field="paymentDate" type="date" max="${todayIso()}" value="${todayIso()}"></div>
        <div class="form-group"><label for="p-doc">Номер документа <span class="req">*</span></label>
            <input id="p-doc" data-field="documentNumber" maxlength="50" placeholder="Платёжное поручение № ..."></div>
    `;
    openModal(accrualId ? 'Оплата начисления' : 'Новый платёж', html, async () => {
        const selected = document.getElementById('p-accrual').selectedOptions[0];
        const amount = parseFloat(val('p-amount'));
        const date = val('p-date');
        const docNumber = val('p-doc');

        if (isNaN(amount) || amount <= 0) throw new Error('Введите корректную сумму');
        if (selected && selected.dataset.rest && amount > parseFloat(selected.dataset.rest)) {
            throw new Error('Сумма больше остатка по начислению (' + formatMoney(selected.dataset.rest) + ')');
        }
        if (!date) throw new Error('Введите дату');
        if (date > todayIso()) throw new Error('Дата платежа не может быть в будущем');
        if (!docNumber) throw new Error('Введите номер документа');

        await api('/api/v1/payments', 'POST', {
            taxpayerId: currentTaxpayerId,
            taxAccrualId: val('p-accrual') ? parseInt(val('p-accrual'), 10) : null,
            amount, paymentDate: date, documentNumber: docNumber
        });
        toast('Платёж зарегистрирован', 'success');
        await openTaxpayerCard(currentTaxpayerId);
    });
}

function onPaymentAccrualChange() {
    const selected = document.getElementById('p-accrual').selectedOptions[0];
    if (selected && selected.dataset.rest) document.getElementById('p-amount').value = selected.dataset.rest;
}

function openUserModal() {
    const html = `
        <div class="form-group"><label for="u-email">Email <span class="req">*</span></label>
            <input id="u-email" data-field="email" type="email" maxlength="100" autocomplete="off"></div>
        <div class="form-group"><label for="u-pass">Пароль <span class="req">*</span></label>
            <input id="u-pass" data-field="password" type="password" minlength="6" autocomplete="new-password"></div>
        <div class="form-group"><label for="u-name">ФИО <span class="req">*</span></label>
            <input id="u-name" data-field="fullName" maxlength="200"></div>
        <div class="form-group"><label for="u-role">Роль <span class="req">*</span></label>
            <select id="u-role" data-field="role">
                <option value="TAXPAYER">Налогоплательщик</option>
                <option value="INSPECTOR">Инспектор</option>
                <option value="ADMIN">Администратор</option>
            </select></div>
        <p class="hint">Для налогоплательщика автоматически создаётся карточка с временным ИНН — замените его в реестре.</p>
    `;
    openModal('Новый пользователь', html, async () => {
        const email = val('u-email');
        const pass = document.getElementById('u-pass').value;
        const name = val('u-name');
        if (!email || !pass || !name) throw new Error('Заполните все обязательные поля');
        if (!/^\S+@\S+\.\S+$/.test(email)) throw new Error('Введите корректный email');
        if (pass.length < 6) throw new Error('Пароль должен быть не короче 6 символов');

        await api('/api/v1/admin/users', 'POST', { email, password: pass, fullName: name, role: val('u-role') });
        toast('Пользователь создан', 'success');
        loadUsers();
    });
}

/* ---------- Файлы деклараций ---------- */

function openFileUpload(declarationId, status) {
    const canEdit = currentUser.role === 'TAXPAYER' && (status === 'DRAFT' || status === 'SUBMITTED');
    const html = `
        ${canEdit ? `
        <div class="upload-row">
            <input type="file" id="file-input" accept=".pdf,.doc,.docx,.xls,.xlsx,.jpg,.jpeg,.png">
            <button class="btn btn-primary btn-sm" id="file-upload-btn" onclick="uploadFile(${Number(declarationId)})">Загрузить</button>
        </div>
        <p class="hint">PDF, Word, Excel или изображение, не более 10 МБ.</p>` : ''}
        <div id="file-list" class="file-list"><p class="muted">Загрузка…</p></div>
    `;
    openModal('Файлы декларации № ' + declarationId, html, null);
    document.getElementById('modal-body').dataset.canEdit = canEdit ? '1' : '';
    loadFileList(declarationId);
}

async function uploadFile(declarationId) {
    const input = document.getElementById('file-input');
    if (!input.files.length) { toast('Выберите файл', 'error'); return; }
    const file = input.files[0];
    if (file.size > 10 * 1024 * 1024) { toast('Размер файла превышает 10 МБ', 'error'); return; }

    const formData = new FormData();
    formData.append('file', file);
    const btn = document.getElementById('file-upload-btn');
    btn.disabled = true;
    try {
        await api(`/api/v1/declarations/${declarationId}/file`, 'POST', formData);
        toast('Файл загружен', 'success');
        input.value = '';
        loadFileList(declarationId);
    } catch (e) {
        toast(e.message, 'error');
    } finally {
        btn.disabled = false;
    }
}

async function loadFileList(declarationId) {
    const container = document.getElementById('file-list');
    try {
        const files = await api(`/api/v1/declarations/${declarationId}/files`) || [];
        if (!document.getElementById('file-list')) return;
        if (!files.length) { container.innerHTML = '<p class="muted">Нет загруженных файлов</p>'; return; }

        const canDelete = document.getElementById('modal-body').dataset.canEdit === '1';
        container.innerHTML = '<h4>Загруженные файлы</h4>';
        files.forEach(f => {
            const row = document.createElement('div');
            row.className = 'file-row';
            row.innerHTML = `<span>📄 ${esc(f.name)}</span><div class="actions"></div>`;
            const actions = row.querySelector('.actions');

            const dl = document.createElement('button');
            dl.className = 'btn btn-primary btn-sm';
            dl.textContent = 'Скачать';
            dl.addEventListener('click', () => downloadFile(declarationId, f.fileName, f.name));
            actions.appendChild(dl);

            if (canDelete) {
                const del = document.createElement('button');
                del.className = 'btn btn-danger btn-sm';
                del.textContent = '🗑';
                del.title = 'Удалить';
                del.addEventListener('click', () => deleteFile(declarationId, f.fileName));
                actions.appendChild(del);
            }
            container.appendChild(row);
        });
    } catch (e) {
        container.innerHTML = `<p class="error-text">${esc(e.message)}</p>`;
    }
}

async function deleteFile(declarationId, fileName) {
    if (!confirm('Удалить этот файл?')) return;
    try {
        await api(`/api/v1/declarations/${declarationId}/file/${encodeURIComponent(fileName)}`, 'DELETE');
        toast('Файл удалён', 'success');
        loadFileList(declarationId);
    } catch (e) { toast(e.message, 'error'); }
}

async function downloadFile(declarationId, fileName, originalName) {
    try {
        const res = await fetch(`/api/v1/declarations/${declarationId}/file/${encodeURIComponent(fileName)}`, {
            headers: { 'Authorization': 'Bearer ' + token }
        });
        if (!res.ok) throw new Error(res.status === 404 ? 'Файл не найден' : 'Ошибка скачивания');
        const blob = await res.blob();
        const url = URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = originalName;
        document.body.appendChild(a);
        a.click();
        a.remove();
        setTimeout(() => URL.revokeObjectURL(url), 1000);
    } catch (e) { toast(e.message, 'error'); }
}
