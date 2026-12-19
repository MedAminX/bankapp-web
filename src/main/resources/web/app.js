const loginView = document.querySelector('#loginView');
const dashboardView = document.querySelector('#dashboardView');
const sessionBox = document.querySelector('#sessionBox');
const sessionLabel = document.querySelector('#sessionLabel');
const toast = document.querySelector('#toast');
let state = null;
let toastTimer = null;

const money = value => new Intl.NumberFormat('fr-FR', {
  style: 'currency', currency: 'TND', minimumFractionDigits: 2
}).format(Number(value || 0));

const escapeHtml = value => String(value ?? '').replace(/[&<>'"]/g, char => ({
  '&': '&amp;', '<': '&lt;', '>': '&gt;', "'": '&#39;', '"': '&quot;'
}[char]));

function showToast(message, error = false) {
  toast.textContent = message;
  toast.className = `toast${error ? ' error' : ''}`;
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => toast.classList.add('hidden'), 4500);
}

async function api(path, options = {}) {
  const response = await fetch(path, {
    credentials: 'same-origin',
    headers: { 'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8' },
    ...options
  });
  const data = await response.json().catch(() => ({ ok: false, message: 'Réponse serveur illisible.' }));
  if (!response.ok || !data.ok) {
    throw new Error(data.message || 'Une erreur est survenue.');
  }
  return data;
}

async function loadDashboard(showLoginOnError = true) {
  try {
    state = await api('/api/me');
    renderDashboard();
  } catch (error) {
    state = null;
    if (showLoginOnError) renderLogin();
    else throw error;
  }
}

function renderLogin() {
  loginView.classList.remove('hidden');
  dashboardView.classList.add('hidden');
  sessionBox.classList.add('hidden');
}

function roleName(role) {
  return { admin: 'Administrateur', employee: 'Employé', customer: 'Client' }[role] || role;
}

function renderDashboard() {
  loginView.classList.add('hidden');
  dashboardView.classList.remove('hidden');
  sessionBox.classList.remove('hidden');
  sessionLabel.textContent = `${roleName(state.role)} · ${state.userId}`;
  document.querySelector('#roleEyebrow').textContent = roleName(state.role);
  document.querySelector('#dashboardTitle').textContent =
    state.role === 'customer' ? `Bonjour, ${state.userId}` : 'Tableau de bord bancaire';

  const stats = [
    ['Clients', state.stats.customers],
    ['Demandes en attente', state.stats.requests],
    ['Soldes clients', money(state.stats.totalBalance)],
    ['Prêts en cours', money(state.stats.totalLoans)],
    ['Profits banque', money(state.stats.totalProfits)]
  ];
  document.querySelector('#stats').innerHTML = stats.map(([label, value]) => `
    <article class="card stat"><span>${escapeHtml(label)}</span><strong>${escapeHtml(value)}</strong></article>
  `).join('');

  const content = document.querySelector('#roleContent');
  if (state.role === 'admin') content.innerHTML = adminHtml();
  if (state.role === 'employee') content.innerHTML = employeeHtml();
  if (state.role === 'customer') content.innerHTML = customerHtml();
  bindActionForms();
}

function customersTable() {
  if (!state.customers.length) return '<div class="empty">Aucun client pour le moment.</div>';
  return `<div class="table-wrap"><table>
    <thead><tr><th>Client</th><th>Compte</th><th>Solde</th><th>Prêt restant</th><th>État</th></tr></thead>
    <tbody>${state.customers.map(customer => `<tr>
      <td>${escapeHtml(customer.id)}</td>
      <td><code>${escapeHtml(customer.accountNumber)}</code></td>
      <td>${money(customer.balance)}</td>
      <td>${money(customer.remainingLoan)}</td>
      <td><span class="badge${customer.frozen ? ' frozen' : ''}">${customer.frozen ? 'Gelé' : 'Actif'}</span></td>
    </tr>`).join('')}</tbody>
  </table></div>`;
}

function profitsPanel() {
  if (!state.profits) return '';
  const history = state.profits.history.length
    ? `<ul class="list">${state.profits.history.map(item => `<li>${escapeHtml(item)}</li>`).join('')}</ul>`
    : '<div class="empty">Aucun profit enregistré.</div>';
  return `<section class="card panel">
    <h3>Profits de la banque</h3>
    <p>Transferts : <strong>${money(state.profits.transfer)}</strong><br>
       Prêts : <strong>${money(state.profits.loan)}</strong><br>
       Dépôts importants : <strong>${money(state.profits.deposit)}</strong><br>
       Total : <strong>${money(state.profits.total)}</strong></p>
    <h3>Historique</h3>${history}
  </section>`;
}

function requestsPanel(employeeControls = false) {
  if (!state.requests.length) {
    return `<section class="card panel"><h3>Demandes clients</h3><div class="empty">Aucune demande en attente.</div></section>`;
  }
  const rows = state.requests.map(request => `<tr>
    <td>${escapeHtml(request.customerId)}</td>
    <td>${request.type === 'TRANSFERT' ? 'Transfert' : 'Fermeture de compte'}</td>
    <td>${request.type === 'TRANSFERT' ? money(request.amount) : '—'}</td>
    <td>${escapeHtml(request.destination || '—')}</td>
    ${employeeControls ? `<td><div class="actions">
      <button class="button success small request-decision" data-index="${request.index}" data-decision="accept">Accepter</button>
      <button class="button danger small request-decision" data-index="${request.index}" data-decision="reject">Refuser</button>
    </div></td>` : ''}
  </tr>`).join('');
  return `<section class="card panel"><h3>Demandes clients</h3>
    <div class="table-wrap"><table>
      <thead><tr><th>Client</th><th>Type</th><th>Montant</th><th>Destination</th>${employeeControls ? '<th>Décision</th>' : ''}</tr></thead>
      <tbody>${rows}</tbody>
    </table></div>
  </section>`;
}

function historyPanel(customer) {
  if (!customer) return '';
  if (!customer.history.length) {
    return `<section class="card panel"><h3>Historique du compte</h3><div class="empty">Aucune transaction.</div></section>`;
  }
  return `<section class="card panel"><h3>Historique du compte</h3>
    <div class="table-wrap"><table>
      <thead><tr><th>Date</th><th>Opération</th><th>Montant</th></tr></thead>
      <tbody>${customer.history.map(item => `<tr>
        <td>${escapeHtml(item.date)}</td><td>${escapeHtml(item.type)}</td><td>${money(item.amount)}</td>
      </tr>`).join('')}</tbody>
    </table></div>
  </section>`;
}

function adminHtml() {
  return `<div class="grid">
      <section class="card panel"><h3>Clients</h3>${customersTable()}</section>
      ${profitsPanel()}
    </div>
    ${requestsPanel(false)}`;
}

function employeeHtml() {
  return `<div class="grid">
    <section class="card panel">
      <h3>Créer un client</h3>
      <form class="action-form form-grid" data-action="createCustomer">
        <label>ID client<input name="customerId" required></label>
        <label>Numéro de compte<input name="accountNumber" required></label>
        <label class="wide">Mot de passe initial<input name="customerPassword" type="password" required minlength="4"></label>
        <button class="button primary" type="submit">Créer le client</button>
      </form>
    </section>

    <section class="card panel">
      <h3>Dépôt / retrait / prêt</h3>
      <form class="action-form form-grid" id="accountOperationForm">
        <label>Numéro de compte<input name="accountNumber" required></label>
        <label>Montant (TND)<input name="amount" type="number" min="0.01" step="0.01" required></label>
        <label class="wide">Opération
          <select name="operation">
            <option value="deposit">Dépôt</option>
            <option value="withdraw">Retrait</option>
            <option value="loan">Accorder un prêt</option>
          </select>
        </label>
        <button class="button primary" type="submit">Exécuter</button>
      </form>
      <p class="hint">Règles conservées : frais de 2 % dès 10 000 TND de dépôt ; prêt seulement après un premier dépôt et avec un solde de 0 TND.</p>
    </section>

    <section class="card panel">
      <h3>Transfert entre comptes</h3>
      <form class="action-form form-grid" data-action="transfer">
        <label>Compte source<input name="fromAccount" required></label>
        <label>Compte destination<input name="toAccount" required></label>
        <label class="wide">Montant (TND)<input name="amount" type="number" min="0.01" step="0.01" required></label>
        <button class="button primary" type="submit">Transférer avec frais de 1 %</button>
      </form>
    </section>

    <section class="card panel">
      <h3>Fermer un compte</h3>
      <form class="action-form" data-action="closeCustomer" data-confirm="Fermer définitivement ce compte ?">
        <label>Numéro de compte<input name="accountNumber" required></label>
        <button class="button danger" type="submit">Fermer le compte</button>
      </form>
      <p class="hint">Possible seulement avec un solde de 0 TND et aucun prêt restant.</p>
    </section>
  </div>

  <section class="card panel" style="margin-bottom:1.2rem"><h3>Clients et comptes</h3>${customersTable()}</section>
  <div class="grid">${requestsPanel(true)}${profitsPanel()}</div>`;
}

function customerHtml() {
  const customer = state.customers[0];
  if (!customer) return '<div class="empty">Compte client introuvable.</div>';
  const notifications = customer.notifications.length
    ? `<ul class="list">${customer.notifications.map(item => `<li>${escapeHtml(item)}</li>`).join('')}</ul>`
    : '<div class="empty">Aucune notification.</div>';

  return `<div class="grid">
    <section class="card panel">
      <h3>Mon compte</h3>
      <p>Numéro : <code>${escapeHtml(customer.accountNumber)}</code><br>
         Solde : <strong>${money(customer.balance)}</strong><br>
         Prêt restant : <strong>${money(customer.remainingLoan)}</strong><br>
         État : <span class="badge${customer.frozen ? ' frozen' : ''}">${customer.frozen ? 'Gelé' : 'Actif'}</span></p>
      <h3>Notifications</h3>${notifications}
    </section>

    <section class="card panel">
      <h3>Demander un transfert</h3>
      <form class="action-form form-grid" data-action="requestTransfer">
        <label>Compte destination<input name="destination" required></label>
        <label>Montant (TND)<input name="amount" type="number" min="0.01" step="0.01" required></label>
        <button class="button primary" type="submit">Envoyer la demande</button>
      </form>
      <p class="hint">L'employé doit accepter la demande. Des frais de 1 % seront appliqués.</p>
    </section>

    <section class="card panel">
      <h3>Rembourser le prêt</h3>
      <form class="action-form" data-action="repayLoan">
        <label>Montant (TND)<input name="amount" type="number" min="0.01" step="0.01" required></label>
        <button class="button primary" type="submit">Rembourser</button>
      </form>
    </section>

    <section class="card panel">
      <h3>Sécurité et fermeture</h3>
      <form class="action-form form-grid" data-action="changePassword">
        <label>Ancien mot de passe<input name="oldPassword" type="password" required></label>
        <label>Nouveau mot de passe<input name="newPassword" type="password" required minlength="4"></label>
        <button class="button primary" type="submit">Changer le mot de passe</button>
      </form>
      <form class="action-form" data-action="requestClose" style="margin-top:1rem"
            data-confirm="Envoyer une demande de fermeture du compte ?">
        <button class="button danger" type="submit">Demander la fermeture</button>
      </form>
    </section>
  </div>
  <div class="grid">${requestsPanel(false)}${historyPanel(customer)}</div>`;
}

function bindActionForms() {
  document.querySelectorAll('.action-form').forEach(form => {
    form.addEventListener('submit', async event => {
      event.preventDefault();
      if (form.dataset.confirm && !window.confirm(form.dataset.confirm)) return;

      const data = new FormData(form);
      const action = form.id === 'accountOperationForm'
        ? data.get('operation')
        : form.dataset.action;
      data.delete('operation');
      data.set('action', action);

      const button = form.querySelector('button[type="submit"]');
      button.disabled = true;
      try {
        const result = await api('/api/action', {
          method: 'POST',
          body: new URLSearchParams(data)
        });
        showToast(result.message);
        await loadDashboard(false);
      } catch (error) {
        showToast(error.message, true);
      } finally {
        button.disabled = false;
      }
    });
  });

  document.querySelectorAll('.request-decision').forEach(button => {
    button.addEventListener('click', async () => {
      button.disabled = true;
      try {
        const result = await api('/api/action', {
          method: 'POST',
          body: new URLSearchParams({
            action: 'processRequest',
            index: button.dataset.index,
            decision: button.dataset.decision
          })
        });
        showToast(result.message);
        await loadDashboard(false);
      } catch (error) {
        showToast(error.message, true);
        button.disabled = false;
      }
    });
  });
}

document.querySelector('#loginForm').addEventListener('submit', async event => {
  event.preventDefault();
  const form = event.currentTarget;
  const button = form.querySelector('button[type="submit"]');
  button.disabled = true;
  try {
    const result = await api('/api/login', {
      method: 'POST',
      body: new URLSearchParams(new FormData(form))
    });
    showToast(result.message);
    form.reset();
    form.querySelector('[name="role"]').value = 'employee';
    await loadDashboard(false);
  } catch (error) {
    showToast(error.message, true);
  } finally {
    button.disabled = false;
  }
});

document.querySelector('#logoutBtn').addEventListener('click', async () => {
  try {
    await api('/api/logout', { method: 'POST', body: new URLSearchParams() });
  } finally {
    state = null;
    renderLogin();
  }
});

document.querySelector('#refreshBtn').addEventListener('click', async () => {
  try {
    await loadDashboard(false);
    showToast('Données actualisées.');
  } catch (error) {
    showToast(error.message, true);
    renderLogin();
  }
});

loadDashboard();
