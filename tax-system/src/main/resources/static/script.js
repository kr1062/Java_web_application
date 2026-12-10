// ===== STATE =====
let token = localStorage.getItem('token');
let currentUser = JSON.parse(localStorage.getItem('user') || 'null');
let currentTaxpayerId = null;
let taxpayersCache = [];
let chartStatus = null;
let chartType = null;
let debounceTimer = null;
let modalSaveFn = null;

// ===== INIT =====
document.addEventListener('DOMContentLoaded', () => {
    if (token && currentUser) showApp();
});

// ===== AUTH =====
async function doLogin() {
    const email = document.getElementById('login-email').value;
    const password = document.getElementById('login-password').value;
    const errEl = document.getElementById('login-error');
    errEl.textContent = '';

    try {
        const res = await fetch('/api/v1/auth/login', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ email, password })
        });
        const data = await res.json();
        if (data.token) {
            token = data.token;
            currentUser = { email: data.email, role: data.role };
            localStorage.setItem('token', token);
            localStorage.setItem('user', JSON.stringify(currentUser));
            showApp();
        } else {
            errEl.textContent = data.message || 'Неверный email или пароль';
        }
    } catch (e) {
        errEl.textContent = 'Ошибка соединения';
    }
}

function doLogout() {
    localStorage.removeItem('token');
    localStorage.removeItem('user');
    token = null;
    currentUser = null;
    location.reload();
}

function showApp() {
    document.getElementById('login-page').style.display = 'none';
    document.getElementById('app-page').style.display = 'flex';
    document.body.className = 'role-' + currentUser.role;
    document.getElementById('user-name').textContent = currentUser.email.split('@')[0];
    document.getElementById('user-role').textContent = currentUser.role;
    document.getElementById('user-avatar').textContent = currentUser.email[0].toUpperCase();
    showSection('dashboard');
}

// ===== NAVIGATION =====
function showSection(name) {
    document.querySelectorAll('.page-section').forEach(s => s.style.display = 'none');
    document.getElementById('section-' + name).style.display = 'block';
    document.querySelectorAll('.nav-item').forEach(b => b.classList.remove('active'));
    const btn = document.querySelector(`.nav-item[data-section="${name}"]`);
    if (btn) btn.classList.add('active');

    if (name === 'dashboard') loadDashboard();
    if (name === 'taxpayers') loadTaxpayers();
    if (name === 'declarations') loadAllDeclarations();
    if (name === 'users') loadUsers();
}

// ===== API =====
async function api(url, method = 'GET', body = null) {
    const opts = {
        method,
        headers: { 'Authorization': 'Bearer ' + token }
    };
    if (body && !(body instanceof FormData)) {
        opts.headers['Content-Type'] = 'application/json';
        opts.body = JSON.stringify(body);
    } else if (body instanceof FormData) {
        opts.body = body;
    }
    const res = await fetch(url, opts);
    if (res.status === 401) { doLogout(); throw new Error('Сессия истекла'); }
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: 'Ошибка ' + res.status }));
        throw new Error(err.message || 'Ошибка запроса');
    }
    if (res.status === 200 && res.headers.get('content-type')?.includes('application/json')) {
        return res.json();
    }
    return null;
}

// ===== TOAST =====
function toast(msg, type = 'info') {
    const container = document.getElementById('toast-container');
    const el = document.createElement('div');
    el.className = 'toast ' + type;
    el.textContent = msg;
    container.appendChild(el);
    setTimeout(() => el.remove(), 3500);
}

// ===== DASHBOARD =====
async function loadDashboard() {
    try {
        const [summary, byStatus, byType] = await Promise.all([
            api('/api/v1/statistics/summary'),
            api('/api/v1/statistics/by-status'),
            api('/api/v1/statistics/by-type')
        ]);
        document.getElementById('stat-taxpayers').textContent = summary.totalTaxpayers;
        document.getElementById('stat-accruals').textContent = summary.totalAccruals;
        document.getElementById('stat-declarations').textContent = summary.totalDeclarations;
        document.getElementById('stat-overdue').textContent = byStatus.OVERDUE || 0;
        renderStatusChart(byStatus);
        renderTypeChart(byType);
    } catch (e) { toast(e.message, 'error'); }
}

function renderStatusChart(data) {
    const ctx = document.getElementById('chart-status').getContext('2d');
    if (chartStatus) chartStatus.destroy();
    chartStatus = new Chart(ctx, {
        type: 'doughnut',
        data: {
            labels: ['Оплачено', 'Просрочено', 'Начислено', 'Частично'],
            datasets: [{ data: [data.PAID||0, data.OVERDUE||0, data.ACCRUED||0, data.PARTIALLY_PAID||0], backgroundColor: ['#10b981','#ef4444','#3b82f6','#f59e0b'], borderWidth: 0 }]
        },
        options: { responsive: true, plugins: { legend: { position: 'bottom' } } }
    });
}

function renderTypeChart(data) {
    const ctx = document.getElementById('chart-type').getContext('2d');
    if (chartType) chartType.destroy();
    chartType = new Chart(ctx, {
        type: 'bar',
        data: {
            labels: ['Юр. лица', 'Физ. лица', 'ИП'],
            datasets: [{ label: 'Количество', data: [data.LEGAL_ENTITY||0, data.INDIVIDUAL||0, data.INDIVIDUAL_ENTREPRENEUR||0], backgroundColor: ['#3b82f6','#10b981','#f59e0b'], borderRadius: 6 }]
        },
        options: { responsive: true, plugins: { legend: { display: false } }, scales: { y: { beginAtZero: true, ticks: { stepSize: 1 } } } }
    });
}

// ===== TAXPAYERS =====
async function loadTaxpayers() {
    try {
        const name = document.getElementById('filter-name').value.trim();
        const type = document.getElementById('filter-type').value;
        let url = '/api/v1/taxpayers';
        if (name) url = `/api/v1/taxpayers/search/name?name=${encodeURIComponent(name)}`;
        else if (type) url = `/api/v1/taxpayers/search/type?type=${type}`;
        const data = await api(url);
        taxpayersCache = data.responses || [];
        renderTaxpayers(taxpayersCache);
    } catch (e) { toast(e.message, 'error'); }
}

function debounceLoad() {
    clearTimeout(debounceTimer);
    debounceTimer = setTimeout(loadTaxpayers, 300);
}

function renderTaxpayers(list) {
    const tbody = document.getElementById('taxpayers-tbody');
    if (!list.length) { tbody.innerHTML = '<tr><td colspan="6" style="text-align:center;color:#94a3b8;padding:32px;">Нет данных</td></tr>'; return; }
    tbody.innerHTML = list.map(t => `
        <tr>
            <td>${t.id}</td>
            <td><code>${t.inn}</code></td>
            <td><strong>${t.name}</strong></td>
            <td>${typeLabel(t.taxpayerType)}</td>
            <td>${t.registrationDate}</td>
            <td>
                <button class="btn btn-primary btn-sm" onclick="openTaxpayerCard(${t.id})">Открыть</button>
                <button class="btn btn-ghost btn-sm" onclick="editTaxpayer(${t.id})">✏️</button>
            </td>
        </tr>
    `).join('');
}

function typeLabel(t) {
    return { LEGAL_ENTITY: 'Юр. лицо', INDIVIDUAL: 'Физ. лицо', INDIVIDUAL_ENTREPRENEUR: 'ИП' }[t] || t;
}

function sortTable(field) {
    taxpayersCache.sort((a, b) => {
        const va = a[field], vb = b[field];
        if (va < vb) return -1; if (va > vb) return 1; return 0;
    });
    renderTaxpayers(taxpayersCache);
}

// ===== TAXPAYER CARD =====
async function openTaxpayerCard(id) {
    currentTaxpayerId = id;
    try {
        const data = await api(`/api/v1/taxpayers/${id}`);
        document.getElementById('taxpayer-card-header').innerHTML = `
            <h2>${data.name}</h2>
            <div class="taxpayer-info-grid">
                <div class="taxpayer-info-item"><div class="label">ИНН</div><div class="value">${data.inn}</div></div>
                <div class="taxpayer-info-item"><div class="label">КПП</div><div class="value">${data.kpp || '—'}</div></div>
                <div class="taxpayer-info-item"><div class="label">ОГРН</div><div class="value">${data.ogrn || '—'}</div></div>
                <div class="taxpayer-info-item"><div class="label">Тип</div><div class="value">${typeLabel(data.taxpayerType)}</div></div>
                <div class="taxpayer-info-item"><div class="label">Адрес</div><div class="value">${data.address || '—'}</div></div>
                <div class="taxpayer-info-item"><div class="label">Телефон</div><div class="value">${data.phone || '—'}</div></div>
                <div class="taxpayer-info-item"><div class="label">Email</div><div class="value">${data.email || '—'}</div></div>
                <div class="taxpayer-info-item"><div class="label">Дата рег.</div><div class="value">${data.registrationDate}</div></div>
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

    if (tab === 'accruals') loadAccruals();
    if (tab === 'declarations') loadTaxpayerDeclarations();
    if (tab === 'payments') loadPayments();
}

async function loadAccruals() {
    try {
        const list = await api(`/api/v1/accruals/taxpayer/${currentTaxpayerId}`);
        const tbody = document.getElementById('accruals-tbody');
        if (!list.length) { tbody.innerHTML = '<tr><td colspan="7" style="text-align:center;color:#94a3b8;padding:24px;">Нет начислений</td></tr>'; return; }
        tbody.innerHTML = list.map(a => `
            <tr>
                <td>${a.taxTypeName}</td>
                <td>${a.period}</td>
                <td>${formatMoney(a.amount)}</td>
                <td>${formatMoney(a.paidAmount)}</td>
                <td><span class="status-badge status-${a.status}">${statusLabel(a.status)}</span></td>
                <td>${a.dueDate}</td>
                <td><button class="btn btn-danger btn-sm" onclick="deleteAccrual(${a.id})">🗑</button></td>
            </tr>
        `).join('');
    } catch (e) { toast(e.message, 'error'); }
}

async function loadTaxpayerDeclarations() {
    try {
        const list = await api(`/api/v1/declarations/taxpayer/${currentTaxpayerId}`);
        const tbody = document.getElementById('declarations-tbody');
        if (!list.length) { tbody.innerHTML = '<tr><td colspan="7" style="text-align:center;color:#94a3b8;padding:24px;">Нет деклараций</td></tr>'; return; }
        tbody.innerHTML = list.map(d => `
            <tr>
                <td>${d.taxTypeName}</td>
                <td>${d.period}</td>
                <td>${formatMoney(d.declaredAmount)}</td>
                <td><span class="status-badge status-${d.status}">${statusLabel(d.status)}</span></td>
                <td>${d.rejectionReason || '—'}</td>
                <td><button class="btn btn-ghost btn-sm" onclick="openFileUpload(${d.id})">📎 Файлы</button></td>
                <td>
                    ${d.status === 'SUBMITTED' && currentUser.role !== 'TAXPAYER' ? `
                        <button class="btn btn-primary btn-sm" onclick="reviewDecl(${d.id},'APPROVED')">✓</button>
                        <button class="btn btn-danger btn-sm" onclick="reviewDecl(${d.id},'REJECTED')">✗</button>
                    ` : '—'}
                </td>
            </tr>
        `).join('');
    } catch (e) { toast(e.message, 'error'); }
}

async function loadPayments() {
    try {
        const list = await api(`/api/v1/payments/taxpayer/${currentTaxpayerId}`);
        const tbody = document.getElementById('payments-tbody');
        if (!list.length) { tbody.innerHTML = '<tr><td colspan="4" style="text-align:center;color:#94a3b8;padding:24px;">Нет платежей</td></tr>'; return; }
        tbody.innerHTML = list.map(p => `
            <tr>
                <td>${formatMoney(p.amount)}</td>
                <td>${p.paymentDate}</td>
                <td>${p.documentNumber || '—'}</td>
                <td>${p.taxAccrualId || '—'}</td>
            </tr>
        `).join('');
    } catch (e) { toast(e.message, 'error'); }
}

// ===== ALL DECLARATIONS =====
let allDeclarationsCache = [];
async function loadAllDeclarations() {
    try {
        // Загружаем по каждому налогоплательщику и объединяем
        const taxpayers = await api('/api/v1/taxpayers');
        const all = [];
        for (const t of (taxpayers.responses || [])) {
            const decls = await api(`/api/v1/declarations/taxpayer/${t.id}`).catch(() => []);
            decls.forEach(d => { d._taxpayerName = t.name; d._taxpayerId = t.id; });
            all.push(...decls);
        }
        const status = document.getElementById('decl-filter-status').value;
        allDeclarationsCache = status ? all.filter(d => d.status === status) : all;
        renderAllDeclarations(allDeclarationsCache);
    } catch (e) { toast(e.message, 'error'); }
}

function renderAllDeclarations(list) {
    const tbody = document.getElementById('all-declarations-tbody');
    if (!list.length) { tbody.innerHTML = '<tr><td colspan="7" style="text-align:center;color:#94a3b8;padding:24px;">Нет данных</td></tr>'; return; }
    tbody.innerHTML = list.map(d => `
        <tr>
            <td>${d.id}</td>
            <td><button class="btn btn-ghost btn-sm" onclick="openTaxpayerCard(${d._taxpayerId})">${d._taxpayerName}</button></td>
            <td>${d.taxTypeName}</td>
            <td>${d.period}</td>
            <td>${formatMoney(d.declaredAmount)}</td>
            <td><span class="status-badge status-${d.status}">${statusLabel(d.status)}</span></td>
            <td>
                ${d.status === 'SUBMITTED' && currentUser.role !== 'TAXPAYER' ? `
                    <button class="btn btn-primary btn-sm" onclick="reviewDecl(${d.id},'APPROVED')">✓</button>
                    <button class="btn btn-danger btn-sm" onclick="reviewDecl(${d.id},'REJECTED')">✗</button>
                ` : '—'}
            </td>
        </tr>
    `).join('');
}

async function reviewDecl(id, status) {
    const reason = status === 'REJECTED' ? prompt('Причина отказа:') : '';
    if (status === 'REJECTED' && reason === null) return;
    try {
        await api(`/api/v1/declarations/${id}/review?status=${status}&reason=${encodeURIComponent(reason || '')}`, 'PUT');
        toast('Декларация ' + (status === 'APPROVED' ? 'одобрена' : 'отклонена'), 'success');
        loadTaxpayerDeclarations();
        loadAllDeclarations();
    } catch (e) { toast(e.message, 'error'); }
}

// ===== USERS =====
async function loadUsers() {
    try {
        const data = await api('/api/v1/admin/users');
        const tbody = document.getElementById('users-tbody');
        const list = data.responses || [];
        if (!list.length) { tbody.innerHTML = '<tr><td colspan="4" style="text-align:center;color:#94a3b8;padding:24px;">Нет данных</td></tr>'; return; }
        tbody.innerHTML = list.map(u => `
            <tr>
                <td>${u.id}</td>
                <td>${u.email}</td>
                <td>${u.fullName}</td>
                <td><span class="status-badge status-${u.role === 'ADMIN' ? 'REJECTED' : u.role === 'INSPECTOR' ? 'ACCRUED' : 'PAID'}">${u.role}</span></td>
            </tr>
        `).join('');
    } catch (e) { toast(e.message, 'error'); }
}

// ===== MODAL =====
function openModal(title, bodyHtml, saveFn) {
    document.getElementById('modal-title').textContent = title;
    document.getElementById('modal-body').innerHTML = bodyHtml;
    document.getElementById('modal-overlay').classList.add('active');
    modalSaveFn = saveFn;
}

function closeModal() {
    document.getElementById('modal-overlay').classList.remove('active');
    modalSaveFn = null;
}

document.getElementById('modal-save-btn').addEventListener('click', async () => {
    if (modalSaveFn) {
        try { await modalSaveFn(); closeModal(); } catch (e) { toast(e.message, 'error'); }
    }
});

// ===== TAXPAYER MODAL =====
function openTaxpayerModal(editId = null) {
    const isEdit = editId !== null;
    const html = `
        <div class="form-group"><label>ИНН *</label><input id="f-inn" ${isEdit ? 'disabled' : ''} maxlength="12"></div>
        <div class="form-group"><label>КПП</label><input id="f-kpp" maxlength="9"></div>
        <div class="form-group"><label>ОГРН</label><input id="f-ogrn" maxlength="15"></div>
        <div class="form-group"><label>Название *</label><input id="f-name"></div>
        <div class="form-group"><label>Тип *</label>
            <select id="f-type">
                <option value="LEGAL_ENTITY">Юр. лицо</option>
                <option value="INDIVIDUAL">Физ. лицо</option>
                <option value="INDIVIDUAL_ENTREPRENEUR">ИП</option>
            </select>
        </div>
        <div class="form-group"><label>Адрес</label><input id="f-address"></div>
        <div class="form-group"><label>Телефон</label><input id="f-phone"></div>
        <div class="form-group"><label>Email</label><input id="f-email"></div>
        <div class="form-group"><label>Дата регистрации *</label><input id="f-regdate" type="date"></div>
    `;
    openModal(isEdit ? 'Редактировать налогоплательщика' : 'Новый налогоплательщик', html, async () => {
        const body = {
            inn: document.getElementById('f-inn').value,
            kpp: document.getElementById('f-kpp').value || null,
            ogrn: document.getElementById('f-ogrn').value || null,
            name: document.getElementById('f-name').value,
            taxpayerType: document.getElementById('f-type').value,
            address: document.getElementById('f-address').value,
            phone: document.getElementById('f-phone').value,
            email: document.getElementById('f-email').value,
            registrationDate: document.getElementById('f-regdate').value
        };
        if (isEdit) { await api(`/api/v1/taxpayers/${editId}`, 'PUT', body); toast('Обновлено', 'success'); }
        else { await api('/api/v1/taxpayers', 'POST', body); toast('Создано', 'success'); }
        loadTaxpayers();
    });
    if (isEdit) {
        const t = taxpayersCache.find(x => x.id === editId);
        if (t) setTimeout(() => {
            document.getElementById('f-inn').value = t.inn;
            document.getElementById('f-name').value = t.name;
            document.getElementById('f-type').value = t.taxpayerType;
            document.getElementById('f-regdate').value = t.registrationDate;
        }, 50);
    }
}

function editTaxpayer(id) { openTaxpayerModal(id); }

// ===== ACCRUAL MODAL =====
function openAccrualModal() {
    const html = `
        <div class="form-group"><label>Вид налога *</label>
            <select id="a-taxtype">
                <option value="1">НДФЛ</option><option value="2">НДС</option>
                <option value="3">Налог на прибыль</option><option value="4">Транспортный</option>
                <option value="5">Земельный</option><option value="6">УСН</option>
            </select>
        </div>
        <div class="form-group"><label>Период *</label><input id="a-period" placeholder="2026-Q1"></div>
        <div class="form-group"><label>Дата начисления *</label><input id="a-accdate" type="date"></div>
        <div class="form-group"><label>Срок уплаты *</label><input id="a-duedate" type="date"></div>
        <div class="form-group"><label>Сумма *</label><input id="a-amount" type="number" step="0.01"></div>
    `;
    openModal('Новое начисление', html, async () => {
        await api('/api/v1/accruals', 'POST', {
            taxpayerId: currentTaxpayerId,
            taxTypeId: parseInt(document.getElementById('a-taxtype').value),
            period: document.getElementById('a-period').value,
            accrualDate: document.getElementById('a-accdate').value,
            dueDate: document.getElementById('a-duedate').value,
            amount: parseFloat(document.getElementById('a-amount').value)
        });
        toast('Начисление создано', 'success');
        loadAccruals();
    });
}

async function deleteAccrual(id) {
    if (!confirm('Удалить начисление?')) return;
    try { await api(`/api/v1/accruals/${id}`, 'DELETE'); toast('Удалено', 'success'); loadAccruals(); }
    catch (e) { toast(e.message, 'error'); }
}

// ===== DECLARATION MODAL =====
function openDeclarationModal() {
    const html = `
        <div class="form-group"><label>Вид налога *</label>
            <select id="d-taxtype">
                <option value="1">НДФЛ</option><option value="2">НДС</option>
                <option value="3">Налог на прибыль</option><option value="6">УСН</option>
            </select>
        </div>
        <div class="form-group"><label>Период *</label><input id="d-period" placeholder="2026-Q1"></div>
        <div class="form-group"><label>Сумма</label><input id="d-amount" type="number" step="0.01"></div>
    `;
    openModal('Новая декларация', html, async () => {
        await api('/api/v1/declarations', 'POST', {
            taxpayerId: currentTaxpayerId,
            taxTypeId: parseInt(document.getElementById('d-taxtype').value),
            period: document.getElementById('d-period').value,
            declaredAmount: parseFloat(document.getElementById('d-amount').value) || 0
        });
        toast('Декларация создана (черновик)', 'success');
        loadTaxpayerDeclarations();
    });
}

// ===== PAYMENT MODAL =====
function openPaymentModal() {
    const html = `
        <div class="form-group"><label>Сумма *</label><input id="p-amount" type="number" step="0.01"></div>
        <div class="form-group"><label>Дата платежа *</label><input id="p-date" type="date"></div>
        <div class="form-group"><label>Номер документа</label><input id="p-doc" placeholder="Платёжное поручение №..."></div>
    `;
    openModal('Новый платёж', html, async () => {
        await api('/api/v1/payments', 'POST', {
            taxpayerId: currentTaxpayerId,
            taxAccrualId: null,
            amount: parseFloat(document.getElementById('p-amount').value),
            paymentDate: document.getElementById('p-date').value,
            documentNumber: document.getElementById('p-doc').value
        });
        toast('Платёж добавлен', 'success');
        loadPayments();
    });
}

// ===== USER MODAL =====
function openUserModal() {
    const html = `
        <div class="form-group"><label>Email *</label><input id="u-email"></div>
        <div class="form-group"><label>Пароль *</label><input id="u-pass" type="password"></div>
        <div class="form-group"><label>ФИО *</label><input id="u-name"></div>
        <div class="form-group"><label>Роль *</label>
            <select id="u-role">
                <option value="ADMIN">Администратор</option>
                <option value="INSPECTOR">Инспектор</option>
                <option value="TAXPAYER">Налогоплательщик</option>
            </select>
        </div>
    `;
    openModal('Новый пользователь', html, async () => {
        await api('/api/v1/admin/users', 'POST', {
            email: document.getElementById('u-email').value,
            password: document.getElementById('u-pass').value,
            fullName: document.getElementById('u-name').value,
            role: document.getElementById('u-role').value
        });
        toast('Пользователь создан', 'success');
        loadUsers();
    });
}

// ===== FILE UPLOAD =====
function openFileUpload(declarationId) {
    const html = `
        <div class="form-group">
            <label>Загрузить файл декларации</label>
            <input type="file" id="file-input" accept=".pdf,.doc,.docx,.xls,.xlsx,.jpg,.png">
        </div>
        <div id="file-list" style="margin-top:16px;"></div>
    `;
    openModal('Файлы декларации #' + declarationId, html, async () => {
        const fileInput = document.getElementById('file-input');
        if (!fileInput.files.length) { toast('Выберите файл', 'error'); throw new Error('No file'); }
        const formData = new FormData();
        formData.append('file', fileInput.files[0]);
        await fetch(`/api/v1/declarations/${declarationId}/file`, {
            method: 'POST',
            headers: { 'Authorization': 'Bearer ' + token },
            body: formData
        });
        toast('Файл загружен', 'success');
    });
    setTimeout(() => loadFileList(declarationId), 50);
}

async function loadFileList(declarationId) {
    try {
        const files = await api(`/api/v1/declarations/${declarationId}/files`);
        const container = document.getElementById('file-list');
        if (!files.length) { container.innerHTML = '<p style="color:#94a3b8;font-size:13px;">Нет загруженных файлов</p>'; return; }
        container.innerHTML = '<h4 style="margin-bottom:8px;font-size:14px;">Загруженные файлы:</h4>' +
            files.map(f => `<div style="padding:8px;background:#f8fafc;border-radius:6px;margin-bottom:6px;font-size:13px;display:flex;justify-content:space-between;align-items:center;">
                <span>📄 ${f.name}</span>
                <a href="${f.path}" target="_blank" style="color:var(--primary);text-decoration:none;font-weight:600;">Скачать</a>
            </div>`).join('');
    } catch (e) {}
}

// ===== UTILS =====
function formatMoney(n) {
    if (n === null || n === undefined) return '—';
    return new Intl.NumberFormat('ru-RU', { style: 'currency', currency: 'RUB', minimumFractionDigits: 2 }).format(n);
}

function statusLabel(s) {
    return { PAID:'Оплачено', OVERDUE:'Просрочено', ACCRUED:'Начислено', PARTIALLY_PAID:'Частично', DRAFT:'Черновик', SUBMITTED:'На проверке', APPROVED:'Одобрена', REJECTED:'Отклонена' }[s] || s;
}