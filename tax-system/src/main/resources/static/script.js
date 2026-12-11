let token = localStorage.getItem('token');
let currentUser = JSON.parse(localStorage.getItem('user') || 'null');
let currentTaxpayerId = null;
let taxpayersCache = [];
let allDeclarationsCache = [];
let taxTypesCache = [];
let chartStatus = null;
let chartType = null;
let debounceTimer = null;
let modalSaveFn = null;

document.addEventListener('DOMContentLoaded', () => {
    if (token && currentUser) showApp();
});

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

    const navTaxpayers = document.getElementById('nav-taxpayers');
    const navDeclarations = document.getElementById('nav-declarations');
    const navUsers = document.getElementById('nav-users');
    const navDashboard = document.getElementById('nav-dashboard');

    if (currentUser.role === 'TAXPAYER') {
        navTaxpayers.style.display = 'none';
        navDeclarations.style.display = 'none';
        navUsers.style.display = 'none';
        navDashboard.style.display = 'none';

        api('/api/v1/taxpayers').then(data => {
            if (data.responses && data.responses.length > 0) {
                openTaxpayerCard(data.responses[0].id);
            } else {
                showSection('about');
            }
        });
    } else {
        navTaxpayers.style.display = 'flex';
        navDeclarations.style.display = 'flex';
        navDashboard.style.display = 'flex';
        navUsers.style.display = (currentUser.role === 'ADMIN') ? 'flex' : 'none';
        showSection('dashboard');
    }

    loadTaxTypes();
}

function showSection(name) {
    document.querySelectorAll('.page-section').forEach(s => s.style.display = 'none');
    const target = document.getElementById('section-' + name);
    if (target) target.style.display = 'block';

    document.querySelectorAll('.nav-item').forEach(b => b.classList.remove('active'));
    const btn = document.querySelector(`.nav-item[data-section="${name}"]`);
    if (btn) btn.classList.add('active');

    if (name === 'dashboard') loadDashboard();
    if (name === 'taxpayers') loadTaxpayers();
    if (name === 'declarations') loadAllDeclarations();
    if (name === 'users') loadUsers();
    if (name === 'rates') loadRates();
}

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

function toast(msg, type = 'info') {
    const container = document.getElementById('toast-container');
    const el = document.createElement('div');
    el.className = 'toast ' + type;
    el.textContent = msg;
    container.appendChild(el);
    setTimeout(() => el.remove(), 3500);
}

async function loadTaxTypes() {
    try {
        taxTypesCache = await api('/api/v1/tax-types');
    } catch (e) {
        console.error('Не удалось загрузить типы налогов', e);
    }
}

async function loadDashboard() {
    try {
        const [summary, byStatus, byType] = await Promise.all([
            api('/api/v1/statistics/summary'),
            api('/api/v1/statistics/by-status'),
            api('/api/v1/statistics/by-type')
        ]);

        document.getElementById('stat-taxpayers').textContent = summary.totalTaxpayers;
        document.getElementById('stat-total-amount').textContent = formatMoney(summary.totalAmount);
        document.getElementById('stat-total-debt').textContent = formatMoney(summary.totalDebt);
        document.getElementById('stat-declarations').textContent = summary.totalDeclarations;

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
            datasets: [{ data: [data.PAID||0, data.OVERDUE||0, data.ACCRUED||0, data.PARTIALLY_PAID||0], backgroundColor: ['#15803d','#b91c1c','#1d4ed8','#b45309'], borderWidth: 0 }]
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
            datasets: [{ label: 'Количество', data: [data.LEGAL_ENTITY||0, data.INDIVIDUAL||0, data.INDIVIDUAL_ENTREPRENEUR||0], backgroundColor: ['#1d4ed8','#15803d','#b45309'], borderRadius: 4 }]
        },
        options: { responsive: true, plugins: { legend: { display: false } }, scales: { y: { beginAtZero: true, ticks: { stepSize: 1 } } } }
    });
}

async function loadTaxpayers() {
    try {
        const name = document.getElementById('filter-name').value.trim();
        const type = document.getElementById('filter-type').value;

        let url = '/api/v1/taxpayers';
        if (name) {
            url = `/api/v1/taxpayers/search?query=${encodeURIComponent(name)}`;
        } else if (type) {
            url = `/api/v1/taxpayers/search/type?type=${type}`;
        }

        const data = await api(url);
        taxpayersCache = data.responses || [];
        renderTaxpayers(taxpayersCache);

        const addBtn = document.getElementById('btn-add-taxpayer');
        if (addBtn) addBtn.style.display = (currentUser.role === 'TAXPAYER') ? 'none' : 'inline-flex';
    } catch (e) { toast(e.message, 'error'); }
}

function debounceLoad() {
    clearTimeout(debounceTimer);
    debounceTimer = setTimeout(loadTaxpayers, 300);
}

function renderTaxpayers(list) {
    const tbody = document.getElementById('taxpayers-tbody');
    if (!list.length) { tbody.innerHTML = '<tr><td colspan="6" style="text-align:center;color:#94a3b8;padding:32px;">Нет данных</td></tr>'; return; }
    tbody.innerHTML = list.map((t, index) => `
        <tr>
            <td>${index + 1}</td>
            <td><code>${t.inn}</code></td>
            <td><strong>${t.name}</strong></td>
            <td>${typeLabel(t.taxpayerType)}</td>
            <td>${t.registrationDate}</td>
            <td>
                <button class="btn btn-primary btn-sm" onclick="openTaxpayerCard(${t.id})">Открыть</button>
                ${(currentUser.role === 'ADMIN' || currentUser.role === 'INSPECTOR') ? `<button class="btn btn-ghost btn-sm" onclick="editTaxpayer(${t.id})">✏️</button>` : ''}
                ${currentUser.role === 'ADMIN' ? `<button class="btn btn-danger btn-sm" onclick="deleteTaxpayer(${t.id})">🗑</button>` : ''}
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

async function openTaxpayerCard(id) {
    currentTaxpayerId = id;
    try {
        const data = await api(`/api/v1/taxpayers/${id}`);

        const backBtn = document.getElementById('btn-back-taxpayers');
        if (backBtn) backBtn.style.display = (currentUser.role === 'TAXPAYER') ? 'none' : 'inline-flex';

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

    const isTaxpayer = currentUser.role === 'TAXPAYER';

    const addAccrualBtn = document.getElementById('btn-add-accrual');
    if (addAccrualBtn) addAccrualBtn.style.display = isTaxpayer ? 'none' : 'inline-flex';

    const addDeclBtn = document.getElementById('btn-add-declaration');
    if (addDeclBtn) addDeclBtn.style.display = isTaxpayer ? 'inline-flex' : 'none';

    if (tab === 'accruals') loadAccruals();
    if (tab === 'declarations') loadTaxpayerDeclarations();
    if (tab === 'payments') loadPayments();
}

async function loadAccruals() {
    try {
        const list = await api(`/api/v1/accruals/taxpayer/${currentTaxpayerId}`);
        const tbody = document.getElementById('accruals-tbody');
        if (!list.length) { tbody.innerHTML = '<tr><td colspan="7" style="text-align:center;color:#94a3b8;padding:24px;">Нет начислений</td></tr>'; return; }

        const showActions = (currentUser.role === 'ADMIN' || currentUser.role === 'INSPECTOR');
        const actionHeader = document.getElementById('th-accrual-actions');
        if (actionHeader) actionHeader.style.display = showActions ? 'table-cell' : 'none';

        tbody.innerHTML = list.map(a => `
            <tr>
                <td>${a.taxTypeName}</td>
                <td>${a.period}</td>
                <td>${formatMoney(a.amount)}</td>
                <td>${formatMoney(a.paidAmount)}</td>
                <td><span class="status-badge status-${a.status}">${statusLabel(a.status)}</span></td>
                <td>${a.dueDate}</td>
                <td style="display: ${showActions ? 'table-cell' : 'none'}">
                    ${showActions ? `<button class="btn btn-danger btn-sm" onclick="deleteAccrual(${a.id})">🗑</button>` : ''}
                    ${currentUser.role === 'TAXPAYER' && a.status !== 'PAID' ? `<button class="btn btn-primary btn-sm" onclick="openPaymentModalWithAccrual(${a.id}, ${a.amount - a.paidAmount})">Оплатить</button>` : ''}
                </td>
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
                    ${d.status === 'DRAFT' && currentUser.role === 'TAXPAYER' ? `
                        <button class="btn btn-primary btn-sm" onclick="submitDeclaration(${d.id})">Отправить</button>
                    ` : ''}
                    ${d.status === 'SUBMITTED' && currentUser.role !== 'TAXPAYER' ? `
                        <button class="btn btn-primary btn-sm" onclick="reviewDecl(${d.id},'APPROVED')">✓</button>
                        <button class="btn btn-danger btn-sm" onclick="reviewDecl(${d.id},'REJECTED')">✗</button>
                    ` : ''}
                    ${d.status !== 'DRAFT' && d.status !== 'SUBMITTED' ? '—' : ''}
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

async function loadAllDeclarations() {
    try {
        const all = await api('/api/v1/declarations');
        const taxpayersData = await api('/api/v1/taxpayers');
        const taxpayerMap = {};
        (taxpayersData.responses || []).forEach(t => { taxpayerMap[t.id] = t.name; });

        all.forEach(d => {
            d._taxpayerName = taxpayerMap[d.taxpayerId] || 'Неизвестный';
            d._taxpayerId = d.taxpayerId;
        });

        const status = document.getElementById('decl-filter-status').value;
        allDeclarationsCache = status ? all.filter(d => d.status === status) : all;
        renderAllDeclarations(allDeclarationsCache);
    } catch (e) { toast(e.message, 'error'); }
}

function renderAllDeclarations(list) {
    const tbody = document.getElementById('all-declarations-tbody');
    if (!list.length) { tbody.innerHTML = '<tr><td colspan="8" style="text-align:center;color:#94a3b8;padding:24px;">Нет данных</td></tr>'; return; }
    tbody.innerHTML = list.map(d => `
        <tr>
            <td>${d.id}</td>
            <td><button class="btn btn-ghost btn-sm" onclick="openTaxpayerCard(${d._taxpayerId})">${d._taxpayerName}</button></td>
            <td>${d.taxTypeName}</td>
            <td>${d.period}</td>
            <td>${formatMoney(d.declaredAmount)}</td>
            <td><span class="status-badge status-${d.status}">${statusLabel(d.status)}</span></td>
            <td><button class="btn btn-ghost btn-sm" onclick="openFileUpload(${d.id})">📎 Файлы</button></td>
            <td>
                ${d.status === 'SUBMITTED' && currentUser.role !== 'TAXPAYER' ? `
                    <button class="btn btn-primary btn-sm" onclick="reviewDecl(${d.id},'APPROVED')">✓</button>
                    <button class="btn btn-danger btn-sm" onclick="reviewDecl(${d.id},'REJECTED')">✗</button>
                ` : '—'}
            </td>
        </tr>
    `).join('');
}

async function submitDeclaration(id) {
    try {
        await api(`/api/v1/declarations/${id}/submit`, 'PUT');
        toast('Декларация отправлена на проверку', 'success');
        loadTaxpayerDeclarations();
    } catch (e) {
        toast(e.message, 'error');
    }
}

async function reviewDecl(id, status) {
    let reason = null;
    if (status === 'REJECTED') {
        reason = prompt('Причина отказа:');
        if (reason === null) return;
        if (!reason.trim()) { toast('Причина не может быть пустой', 'error'); return; }
    }
    try {
        const url = `/api/v1/declarations/${id}/review?status=${status}` + (reason ? `&reason=${encodeURIComponent(reason)}` : '');
        await api(url, 'PUT');
        toast('Декларация ' + (status === 'APPROVED' ? 'одобрена' : 'отклонена'), 'success');
        loadTaxpayerDeclarations();
        loadAllDeclarations();
    } catch (e) { toast(e.message, 'error'); }
}

async function loadUsers() {
    try {
        const data = await api('/api/v1/admin/users');
        const tbody = document.getElementById('users-tbody');
        const list = data.responses || [];
        if (!list.length) { tbody.innerHTML = '<tr><td colspan="5" style="text-align:center;color:#94a3b8;padding:24px;">Нет данных</td></tr>'; return; }

        tbody.innerHTML = list.map(u => `
            <tr>
                <td>${u.id}</td>
                <td>${u.email || '—'}</td>
                <td>${u.fullName || '—'}</td>
                <td><span class="status-badge status-${u.role === 'ADMIN' ? 'REJECTED' : u.role === 'INSPECTOR' ? 'ACCRUED' : 'PAID'}">${u.role}</span></td>
                <td>
                    <button class="btn btn-ghost btn-sm" onclick="openUserProfile(${u.id})">👁️</button>
                    <button class="btn btn-danger btn-sm" onclick="deleteUser(${u.id})">Удалить</button>
                </td>
            </tr>
        `).join('');
    } catch (e) { toast(e.message, 'error'); }
}

async function openUserProfile(id) {
    try {
        const user = await api(`/api/v1/admin/users/${id}`);

        const html = `
            <div style="text-align:center; margin-bottom: 20px;">
                <div style="width: 80px; height: 80px; background: #e2e8f0; border-radius: 50%; display: inline-flex; align-items: center; justify-content: center; font-size: 32px; font-weight: bold; color: #1e293b; margin-bottom: 10px;">
                    ${user.fullName ? user.fullName[0].toUpperCase() : '?'}
                </div>
                <h3 style="margin: 0; color: #1e293b;">${user.fullName || 'Без имени'}</h3>
                <p style="color: #64748b; margin: 5px 0;">${user.email}</p>
                <span class="status-badge status-${user.role === 'ADMIN' ? 'REJECTED' : user.role === 'INSPECTOR' ? 'ACCRUED' : 'PAID'}">${user.role}</span>
            </div>
            <div style="border-top: 1px solid #e2e8f0; padding-top: 15px; display: flex; flex-direction: column; gap: 10px;">
                <div style="display: flex; justify-content: space-between;"><span style="color: #64748b;">ID:</span><strong>${user.id}</strong></div>
                <div style="display: flex; justify-content: space-between;"><span style="color: #64748b;">Роль:</span><strong>${user.role === 'ADMIN' ? 'Администратор' : user.role === 'INSPECTOR' ? 'Инспектор' : 'Налогоплательщик'}</strong></div>
                <div style="display: flex; justify-content: space-between;"><span style="color: #64748b;">Статус:</span><strong>${user.isActive ? 'Активен' : 'Заблокирован'}</strong></div>
            </div>
        `;
        openModal('Профиль пользователя', html, null);
    } catch (e) {
        toast(e.message, 'error');
    }
}

async function deleteUser(id) {
    if (!confirm('Вы уверены, что хотите удалить этого пользователя? Все его записи останутся в системе, но потеряют привязку к нему.')) return;
    try {
        await api(`/api/v1/admin/users/${id}`, 'DELETE');
        toast('Пользователь успешно удален', 'success');
        loadUsers();
    } catch (e) {
        toast(e.message, 'error');
    }
}

async function deleteTaxpayer(id) {
    if (!confirm('Вы уверены, что хотите удалить налогоплательщика? Все его начисления, декларации и платежи будут удалены.')) return;
    try {
        await api(`/api/v1/taxpayers/${id}`, 'DELETE');
        toast('Налогоплательщик удален', 'success');
        loadTaxpayers();
    } catch (e) {
        toast(e.message, 'error');
    }
}

async function loadRates() {
    try {
        const list = await api('/api/v1/tax-rates');
        const tbody = document.getElementById('rates-tbody');
        if (!list.length) { tbody.innerHTML = '<tr><td colspan="4" style="text-align:center;color:#94a3b8;padding:24px;">Нет данных</td></tr>'; return; }
        tbody.innerHTML = list.map(r => `
            <tr>
                <td>${r.taxTypeName}</td>
                <td>${r.rate}%</td>
                <td>${r.validFrom}</td>
                <td>${r.validTo || 'Бессрочно'}</td>
            </tr>
        `).join('');
    } catch (e) { toast(e.message, 'error'); }
}

function openModal(title, bodyHtml, saveFn) {
    document.getElementById('modal-title').textContent = title;
    document.getElementById('modal-body').innerHTML = bodyHtml;
    document.getElementById('modal-overlay').classList.add('active');
    modalSaveFn = saveFn;
    document.getElementById('modal-save-btn').style.display = saveFn ? 'inline-flex' : 'none';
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

function openTaxpayerModal(editId = null) {
    const isEdit = editId !== null;
    const html = `
        <div class="form-group"><label>ИНН <span class="req">*</span></label><input id="f-inn" ${isEdit ? 'disabled' : ''} maxlength="12" required pattern="\\d+"></div>
        <div class="form-group"><label>КПП</label><input id="f-kpp" maxlength="9" pattern="\\d*"></div>
        <div class="form-group"><label>ОГРН</label><input id="f-ogrn" maxlength="15" pattern="\\d*"></div>
        <div class="form-group"><label>Название <span class="req">*</span></label><input id="f-name" required></div>
        <div class="form-group"><label>Тип <span class="req">*</span></label>
            <select id="f-type">
                <option value="LEGAL_ENTITY">Юр. лицо</option>
                <option value="INDIVIDUAL">Физ. лицо</option>
                <option value="INDIVIDUAL_ENTREPRENEUR">ИП</option>
            </select>
        </div>
        <div class="form-group"><label>Адрес</label><input id="f-address"></div>
        <div class="form-group"><label>Телефон</label><input id="f-phone"></div>
        <div class="form-group"><label>Email</label><input id="f-email" type="email"></div>
        <div class="form-group"><label>Дата регистрации <span class="req">*</span></label><input id="f-regdate" type="date" required></div>
    `;
    openModal(isEdit ? 'Редактировать налогоплательщика' : 'Новый налогоплательщик', html, async () => {
        const inn = document.getElementById('f-inn').value.trim();
        const name = document.getElementById('f-name').value.trim();
        const regdate = document.getElementById('f-regdate').value;

        if (!inn || !name || !regdate) {
            throw new Error('Заполните обязательные поля (ИНН, Название, Дата)');
        }
        if (!/^\d+$/.test(inn)) {
            throw new Error('ИНН должен содержать только цифры');
        }

        const body = {
            inn: inn,
            kpp: document.getElementById('f-kpp').value.trim() || null,
            ogrn: document.getElementById('f-ogrn').value.trim() || null,
            name: name,
            taxpayerType: document.getElementById('f-type').value,
            address: document.getElementById('f-address').value.trim() || null,
            phone: document.getElementById('f-phone').value.trim() || null,
            email: document.getElementById('f-email').value.trim() || null,
            registrationDate: regdate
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
            document.getElementById('f-kpp').value = t.kpp || '';
            document.getElementById('f-ogrn').value = t.ogrn || '';
            document.getElementById('f-address').value = t.address || '';
            document.getElementById('f-phone').value = t.phone || '';
            document.getElementById('f-email').value = t.email || '';
        }, 50);
    }
}

function editTaxpayer(id) { openTaxpayerModal(id); }

function openAccrualModal() {
    const options = taxTypesCache.map(t => `<option value="${t.id}">${t.name}</option>`).join('');
    const html = `
        <div class="form-group"><label>Вид налога <span class="req">*</span></label>
            <select id="a-taxtype" required>${options}</select>
        </div>
        <div class="form-group"><label>Период <span class="req">*</span></label><input id="a-period" placeholder="2026-Q1" required></div>
        <div class="form-group"><label>Дата начисления <span class="req">*</span></label><input id="a-accdate" type="date" required></div>
        <div class="form-group"><label>Срок уплаты <span class="req">*</span></label><input id="a-duedate" type="date" required></div>
        <div class="form-group"><label>Сумма <span class="req">*</span></label><input id="a-amount" type="number" step="0.01" required min="0.01"></div>
    `;
    openModal('Новое начисление', html, async () => {
        const period = document.getElementById('a-period').value.trim();
        const accDate = new Date(document.getElementById('a-accdate').value);
        const dueDate = new Date(document.getElementById('a-duedate').value);
        const amount = parseFloat(document.getElementById('a-amount').value);

        if (!period || isNaN(accDate.getTime()) || isNaN(dueDate.getTime()) || isNaN(amount) || amount <= 0) {
            throw new Error('Заполните все обязательные поля корректно');
        }
        if (dueDate < accDate) {
            throw new Error('Срок уплаты не может быть раньше даты начисления');
        }

        await api('/api/v1/accruals', 'POST', {
            taxpayerId: currentTaxpayerId,
            taxTypeId: parseInt(document.getElementById('a-taxtype').value),
            period: period,
            accrualDate: document.getElementById('a-accdate').value,
            dueDate: document.getElementById('a-duedate').value,
            amount: amount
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

function openDeclarationModal() {
    const options = taxTypesCache.map(t => `<option value="${t.id}">${t.name}</option>`).join('');
    const html = `
        <div class="form-group"><label>Вид налога <span class="req">*</span></label>
            <select id="d-taxtype" required>${options}</select>
        </div>
        <div class="form-group"><label>Период <span class="req">*</span></label><input id="d-period" placeholder="2026-Q1" required></div>
        <div class="form-group"><label>Сумма <span class="req">*</span></label><input id="d-amount" type="number" step="0.01" min="0.01" required></div>
    `;
    openModal('Новая декларация', html, async () => {
        const period = document.getElementById('d-period').value.trim();
        const amountStr = document.getElementById('d-amount').value;
        const amount = parseFloat(amountStr);

        if (!period) {
            throw new Error('Введите период');
        }
        if (isNaN(amount) || amount <= 0) {
            throw new Error('Введите сумму больше нуля');
        }

        await api('/api/v1/declarations', 'POST', {
            taxpayerId: currentTaxpayerId,
            taxTypeId: parseInt(document.getElementById('d-taxtype').value),
            period: period,
            declaredAmount: amount
        });
        toast('Декларация создана (черновик)', 'success');
        loadTaxpayerDeclarations();
    });
}

function openPaymentModalWithAccrual(accrualId, remainingAmount) {
    const html = `
        <div class="form-group"><label>Сумма <span class="req">*</span></label><input id="p-amount" type="number" step="0.01" required min="0.01" value="${remainingAmount}"></div>
        <div class="form-group"><label>Дата платежа <span class="req">*</span></label><input id="p-date" type="date" required value="${new Date().toISOString().split('T')[0]}"></div>
        <div class="form-group"><label>Номер документа <span class="req">*</span></label><input id="p-doc" placeholder="Платёжное поручение №..." required></div>
    `;
    openModal('Оплата начисления', html, async () => {
        const amount = parseFloat(document.getElementById('p-amount').value);
        const date = document.getElementById('p-date').value;
        const docNumber = document.getElementById('p-doc').value.trim();

        if (isNaN(amount) || amount <= 0) throw new Error('Введите корректную сумму');
        if (!date) throw new Error('Введите дату');
        if (!docNumber) throw new Error('Введите номер документа');

        await api('/api/v1/payments', 'POST', {
            taxpayerId: currentTaxpayerId,
            taxAccrualId: accrualId,
            amount: amount,
            paymentDate: date,
            documentNumber: docNumber
        });
        toast('Платёж добавлен', 'success');
        loadAccruals();
    });
}

function openPaymentModal() {
    const html = `
        <div class="form-group"><label>Сумма <span class="req">*</span></label><input id="p-amount" type="number" step="0.01" required min="0.01"></div>
        <div class="form-group"><label>Дата платежа <span class="req">*</span></label><input id="p-date" type="date" required value="${new Date().toISOString().split('T')[0]}"></div>
        <div class="form-group"><label>Номер документа <span class="req">*</span></label><input id="p-doc" placeholder="Платёжное поручение №..." required></div>
    `;
    openModal('Новый платёж', html, async () => {
        const amount = parseFloat(document.getElementById('p-amount').value);
        const date = document.getElementById('p-date').value;
        const docNumber = document.getElementById('p-doc').value.trim();

        if (isNaN(amount) || amount <= 0) throw new Error('Введите корректную сумму');
        if (!date) throw new Error('Введите дату');
        if (!docNumber) throw new Error('Введите номер документа');

        await api('/api/v1/payments', 'POST', {
            taxpayerId: currentTaxpayerId,
            taxAccrualId: null,
            amount: amount,
            paymentDate: date,
            documentNumber: docNumber
        });
        toast('Платёж добавлен', 'success');
        loadPayments();
    });
}

function openUserModal() {
    const html = `
        <div class="form-group"><label>Email <span class="req">*</span></label><input id="u-email" type="email" required></div>
        <div class="form-group"><label>Пароль <span class="req">*</span></label><input id="u-pass" type="password" required minlength="6"></div>
        <div class="form-group"><label>ФИО <span class="req">*</span></label><input id="u-name" required></div>
        <div class="form-group"><label>Роль <span class="req">*</span></label>
            <select id="u-role" required>
                <option value="ADMIN">Администратор</option>
                <option value="INSPECTOR">Инспектор</option>
                <option value="TAXPAYER">Налогоплательщик</option>
            </select>
        </div>
    `;
    openModal('Новый пользователь', html, async () => {
        const email = document.getElementById('u-email').value.trim();
        const pass = document.getElementById('u-pass').value;
        const name = document.getElementById('u-name').value.trim();

        if (!email || !pass || !name) {
            throw new Error('Заполните все обязательные поля');
        }
        if (!/^\S+@\S+\.\S+$/.test(email)) {
            throw new Error('Введите корректный email');
        }
        if (pass.length < 6) {
            throw new Error('Пароль должен быть не менее 6 символов');
        }

        await api('/api/v1/admin/users', 'POST', {
            email: email,
            password: pass,
            fullName: name,
            role: document.getElementById('u-role').value
        });
        toast('Пользователь создан', 'success');
        loadUsers();
    });
}

function openFileUpload(declarationId) {
    const isTaxpayer = currentUser.role === 'TAXPAYER';
    const html = `
        ${isTaxpayer ? `
        <div class="form-group">
            <label>Загрузить файл декларации</label>
            <input type="file" id="file-input" accept=".pdf,.doc,.docx,.xls,.xlsx,.jpg,.png">
        </div>` : ''}
        <div id="file-list" style="margin-top:16px;"></div>
    `;
    openModal('Файлы декларации #' + declarationId, html, isTaxpayer ? async () => {
        const fileInput = document.getElementById('file-input');
        if (!fileInput || !fileInput.files.length) { toast('Выберите файл', 'error'); throw new Error('No file'); }

        const formData = new FormData();
        formData.append('file', fileInput.files[0]);

        const res = await fetch(`/api/v1/declarations/${declarationId}/file`, {
            method: 'POST',
            headers: { 'Authorization': 'Bearer ' + token },
            body: formData
        });
        if (!res.ok) throw new Error('Ошибка загрузки файла');

        toast('Файл загружен', 'success');
        loadFileList(declarationId);
    } : null);
    setTimeout(() => loadFileList(declarationId), 100);
}

async function loadFileList(declarationId) {
    try {
        const files = await api(`/api/v1/declarations/${declarationId}/files`);
        const container = document.getElementById('file-list');
        if (!files.length) { container.innerHTML = '<p style="color:#94a3b8;font-size:13px;">Нет загруженных файлов</p>'; return; }

        container.innerHTML = '<h4 style="margin-bottom:8px;font-size:14px;">Загруженные файлы:</h4>' +
            files.map(f => {
                const canDelete = currentUser.role === 'TAXPAYER';
                return `<div style="padding:8px;background:#f8fafc;border-radius:6px;margin-bottom:6px;font-size:13px;display:flex;justify-content:space-between;align-items:center;">
                    <span>📄 ${f.name}</span>
                    <div style="display:flex; gap:6px;">
                        <button class="btn btn-primary btn-sm" onclick="downloadFile(${declarationId}, '${f.fileName}', '${f.name}')">Скачать</button>
                        ${canDelete ? `<button class="btn btn-danger btn-sm" onclick="deleteFile(${declarationId}, '${f.fileName}')">🗑</button>` : ''}
                    </div>
                </div>`;
            }).join('');
    } catch (e) {
        console.error(e);
    }
}

async function deleteFile(declarationId, fileName) {
    if (!confirm('Удалить этот файл?')) return;
    try {
        await api(`/api/v1/declarations/${declarationId}/file/${fileName}`, 'DELETE');
        toast('Файл удален', 'success');
        loadFileList(declarationId);
    } catch (e) {
        toast(e.message, 'error');
    }
}

async function downloadFile(declarationId, fileName, originalName) {
    try {
        const res = await fetch(`/api/v1/declarations/${declarationId}/file/${fileName}`, {
            headers: { 'Authorization': 'Bearer ' + token }
        });
        if (!res.ok) throw new Error('Ошибка скачивания');

        const blob = await res.blob();
        const url = URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = originalName;
        a.click();
        URL.revokeObjectURL(url);
    } catch (e) {
        toast(e.message, 'error');
    }
}

function formatMoney(n) {
    if (n === null || n === undefined) return '—';
    return new Intl.NumberFormat('ru-RU', { style: 'currency', currency: 'RUB', minimumFractionDigits: 2 }).format(n);
}

function statusLabel(s) {
    return { PAID:'Оплачено', OVERDUE:'Просрочено', ACCRUED:'Начислено', PARTIALLY_PAID:'Частично', DRAFT:'Черновик', SUBMITTED:'На проверке', APPROVED:'Одобрена', REJECTED:'Отклонена' }[s] || s;
}