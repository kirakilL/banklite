/* ============================================================
   BankLite front-end logic — vanilla JavaScript.

   Everything here is browser-native: fetch() for HTTP, the DOM
   API for rendering, and addEventListener for events. `const`
   and `let` are the modern replacements for `var`: they are
   block-scoped, and `const` prevents reassignment.
   ============================================================ */

const API = '/api';

/* In-memory UI state for this page. */
const state = {
    accounts: [],
    customers: [],
    selectedAccountId: null, // null => show bank-wide recent transactions
};

const usd = new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD' });

/* ---------- Small helpers ---------- */

/** Shorthand for document.getElementById. */
function byId(id) {
    return document.getElementById(id);
}

/** Escapes user-entered text before it is placed into innerHTML. */
function escapeHtml(text) {
    const div = document.createElement('div');
    div.textContent = text === null || text === undefined ? '' : String(text);
    return div.innerHTML;
}

/**
 * Wrapper around fetch(): sends/receives JSON and turns non-2xx
 * responses into thrown Errors carrying the API's "error" message —
 * the browser-side mirror of the server's exception handling.
 */
async function api(path, options) {
    const response = await fetch(API + path, options);
    const data = await response.json().catch(() => ({}));
    if (!response.ok) {
        throw new Error(data.error || `Request failed (HTTP ${response.status})`);
    }
    return data;
}

function postJson(path, bodyObject) {
    return api(path, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(bodyObject),
    });
}

let toastTimer = null;

function showToast(message, isError) {
    const toast = byId('toast');
    toast.textContent = message;
    // Strict equality (===) compares value AND type, no coercion.
    toast.className = 'toast ' + (isError === true ? 'toast-error' : 'toast-success');
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => toast.classList.add('hidden'), 4000);
}

/* ---------- Rendering ---------- */

function renderStats(stats) {
    byId('stat-customers').textContent = stats.customerCount;
    byId('stat-accounts').textContent = stats.accountCount;
    byId('stat-total').textContent = usd.format(stats.bankTotal);

    const byType = stats.totalsByType || {};
    const parts = [];
    for (const type in byType) {
        parts.push(`${type.toLowerCase()}: ${usd.format(byType[type])}`);
    }
    byId('stat-by-type').textContent = parts.join(' · ');
}

function accountTypeBadge(type) {
    const cls = type === 'CHECKING' ? 'badge-checking' : 'badge-savings';
    return `<span class="badge ${cls}">${escapeHtml(type)}</span>`;
}

function renderAccounts() {
    const tbody = byId('accounts-tbody');
    if (state.accounts.length === 0) {
        tbody.innerHTML = '<tr><td colspan="4" class="empty">No accounts yet.</td></tr>';
        return;
    }

    let html = '';
    for (const account of state.accounts) {
        const selected = account.id === state.selectedAccountId ? ' row-selected' : '';
        const negative = account.balance < 0 ? ' balance-negative' : '';
        html += `
            <tr class="row-click${selected}" data-account-id="${account.id}">
                <td class="mono">${escapeHtml(account.accountNumber)}</td>
                <td>${escapeHtml(account.ownerName)}</td>
                <td>${accountTypeBadge(account.accountType)}</td>
                <td class="num${negative}">${usd.format(account.balance)}</td>
            </tr>`;
    }
    tbody.innerHTML = html;
}

/**
 * A switch statement mapping each transaction type to its badge style
 * and sign. DEPOSIT / TRANSFER_IN / INTEREST bring money in; the rest
 * take money out.
 */
function txPresentation(type) {
    switch (type) {
        case 'DEPOSIT':
        case 'TRANSFER_IN':
        case 'INTEREST':
            return { badge: 'badge-in', amountClass: 'amount-in', sign: '+' };
        case 'WITHDRAWAL':
        case 'TRANSFER_OUT':
            return { badge: 'badge-out', amountClass: 'amount-out', sign: '−' };
        default:
            return { badge: '', amountClass: '', sign: '' };
    }
}

function renderTransactions(transactions) {
    const tbody = byId('tx-tbody');
    if (transactions.length === 0) {
        tbody.innerHTML = '<tr><td colspan="6" class="empty">No transactions yet.</td></tr>';
        return;
    }

    let html = '';
    for (const tx of transactions) {
        const p = txPresentation(tx.type);
        html += `
            <tr>
                <td class="mono">${escapeHtml(tx.createdAt || '')}</td>
                <td class="mono">${escapeHtml(tx.accountNumber || '')}</td>
                <td><span class="badge ${p.badge}">${escapeHtml(tx.type)}</span></td>
                <td class="num ${p.amountClass}">${p.sign}${usd.format(tx.amount)}</td>
                <td class="num">${usd.format(tx.balanceAfter)}</td>
                <td>${escapeHtml(tx.description || '')}</td>
            </tr>`;
    }
    tbody.innerHTML = html;
}

function renderCustomers() {
    const tbody = byId('customers-tbody');
    if (state.customers.length === 0) {
        tbody.innerHTML = '<tr><td colspan="4" class="empty">No customers yet.</td></tr>';
        return;
    }

    let html = '';
    for (const customer of state.customers) {
        html += `
            <tr>
                <td>${escapeHtml(customer.fullName)}</td>
                <td>${escapeHtml(customer.email)}</td>
                <td class="num">${customer.accountCount}</td>
                <td class="num">${usd.format(customer.totalBalance)}</td>
            </tr>`;
    }
    tbody.innerHTML = html;
}

function renderActivity(entries) {
    const list = byId('activity-list');
    if (entries.length === 0) {
        list.innerHTML = '<li>No activity yet this session.</li>';
        return;
    }
    list.innerHTML = entries.map((entry) => `<li>${escapeHtml(entry)}</li>`).join('');
}

/** Fills every account <select> and the customer <select>. */
function renderSelects() {
    const accountOptions = state.accounts
        .map((a) => `<option value="${a.id}">${escapeHtml(a.accountNumber)} — ${escapeHtml(a.ownerName)} (${usd.format(a.balance)})</option>`)
        .join('');

    for (const selectId of ['money-account', 'transfer-from', 'transfer-to']) {
        const select = byId(selectId);
        const previous = select.value;
        select.innerHTML = accountOptions;
        if (previous !== '') {
            select.value = previous; // keep the user's selection across refreshes
        }
    }

    byId('open-customer').innerHTML = state.customers
        .map((c) => `<option value="${c.id}">${escapeHtml(c.fullName)}</option>`)
        .join('');
}

/* ---------- Data loading ---------- */

async function refreshTransactionsPanel() {
    if (state.selectedAccountId === null) {
        byId('tx-title').textContent = 'Recent Transactions';
        byId('btn-show-recent').classList.add('hidden');
        renderTransactions(await api('/transactions/recent'));
    } else {
        const account = state.accounts.find((a) => a.id === state.selectedAccountId);
        const label = account ? account.accountNumber : `#${state.selectedAccountId}`;
        byId('tx-title').textContent = `History — ${label}`;
        byId('btn-show-recent').classList.remove('hidden');
        renderTransactions(await api(`/accounts/${state.selectedAccountId}/transactions`));
    }
}

/** Reloads everything on the page from the API. */
async function loadAll() {
    try {
        const [stats, accounts, customers, activity] = await Promise.all([
            api('/stats'),
            api('/accounts'),
            api('/customers'),
            api('/activity'),
        ]);
        state.accounts = accounts;
        state.customers = customers;

        renderStats(stats);
        renderAccounts();
        renderCustomers();
        renderActivity(activity);
        renderSelects();
        await refreshTransactionsPanel();
    } catch (error) {
        showToast(error.message, true);
    }
}

/* ---------- Actions ---------- */

async function moveMoney(direction) {
    const accountId = byId('money-account').value;
    const amount = parseFloat(byId('money-amount').value);
    if (accountId === '' || Number.isNaN(amount)) {
        showToast('Pick an account and enter an amount.', true);
        return;
    }
    try {
        const account = await postJson(`/accounts/${accountId}/${direction}`, { amount });
        showToast(`${direction === 'deposit' ? 'Deposited' : 'Withdrew'} ${usd.format(amount)} — new balance ${usd.format(account.balance)}`);
        byId('money-amount').value = '';
        await loadAll();
    } catch (error) {
        showToast(error.message, true); // e.g. InsufficientFundsException message
    }
}

function wireEvents() {
    // Row click -> show that account's history (event delegation on the tbody).
    byId('accounts-tbody').addEventListener('click', (event) => {
        const row = event.target.closest('tr[data-account-id]');
        if (row === null) {
            return;
        }
        state.selectedAccountId = parseInt(row.dataset.accountId, 10);
        renderAccounts();
        refreshTransactionsPanel().catch((e) => showToast(e.message, true));
    });

    byId('btn-show-recent').addEventListener('click', () => {
        state.selectedAccountId = null;
        renderAccounts();
        refreshTransactionsPanel().catch((e) => showToast(e.message, true));
    });

    byId('btn-deposit').addEventListener('click', () => moveMoney('deposit'));
    byId('btn-withdraw').addEventListener('click', () => moveMoney('withdraw'));

    byId('form-transfer').addEventListener('submit', async (event) => {
        event.preventDefault(); // stop the browser's default form navigation
        try {
            const result = await postJson('/transfer', {
                fromAccountId: parseInt(byId('transfer-from').value, 10),
                toAccountId: parseInt(byId('transfer-to').value, 10),
                amount: parseFloat(byId('transfer-amount').value),
            });
            showToast(`Transferred ${usd.format(result.amount)} from ${result.fromAccount} to ${result.toAccount}`);
            byId('transfer-amount').value = '';
            await loadAll();
        } catch (error) {
            showToast(error.message, true);
        }
    });

    byId('form-open-account').addEventListener('submit', async (event) => {
        event.preventDefault();
        try {
            const account = await postJson('/accounts', {
                customerId: parseInt(byId('open-customer').value, 10),
                accountType: byId('open-type').value,
                openingDeposit: parseFloat(byId('open-deposit').value) || 0,
            });
            showToast(`Opened ${account.accountType} account ${account.accountNumber}`);
            byId('open-deposit').value = '0';
            await loadAll();
        } catch (error) {
            showToast(error.message, true);
        }
    });

    byId('form-customer').addEventListener('submit', async (event) => {
        event.preventDefault();
        try {
            const customer = await postJson('/customers', {
                firstName: byId('cust-first').value,
                lastName: byId('cust-last').value,
                email: byId('cust-email').value,
            });
            showToast(`Welcome, ${customer.firstName} ${customer.lastName}!`);
            event.target.reset();
            await loadAll();
        } catch (error) {
            showToast(error.message, true);
        }
    });

    byId('btn-interest').addEventListener('click', async () => {
        try {
            const result = await postJson('/interest', {});
            showToast(`Credited ${usd.format(result.totalInterest)} of interest to ${result.accountsCredited} account(s)`);
            await loadAll();
        } catch (error) {
            showToast(error.message, true);
        }
    });
}

/* ---------- Boot ---------- */

document.addEventListener('DOMContentLoaded', () => {
    wireEvents();
    loadAll();
});
