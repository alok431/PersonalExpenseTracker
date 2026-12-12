const state = {
  user: null,
  categories: [],
  transactions: [],
  summary: null,
  month: new Date().toISOString().slice(0, 7),
};

const el = (id) => document.getElementById(id);

function formatINR(num) {
  return "₹" + Number(num || 0).toLocaleString("en-IN", {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  });
}

async function api(url, options = {}) {
  const res = await fetch(url, {
    headers: { "Content-Type": "application/json" },
    ...options,
  });
  if (res.status === 401) {
    showAuthView();
  }
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    throw new Error(data.error || "Request failed");
  }
  return data;
}

function showToast(message) {
  const toast = el("appToast");
  toast.textContent = message;
  toast.classList.remove("hidden");
  clearTimeout(showToast._timer);
  showToast._timer = setTimeout(() => toast.classList.add("hidden"), 3000);
}

function showAuthError(message) {
  const box = el("authError");
  if (!message) {
    box.classList.add("hidden");
    box.textContent = "";
    return;
  }
  box.textContent = message;
  box.classList.remove("hidden");
}

function showAuthView() {
  state.user = null;
  el("appView").classList.add("hidden");
  el("authView").classList.remove("hidden");
}

function showAppView(user) {
  state.user = user;
  el("welcomeText").textContent = `Signed in as ${user.fullName} (${user.email})`;
  el("authView").classList.add("hidden");
  el("appView").classList.remove("hidden");
  el("monthFilter").value = state.month;
  if (!el("txnDate").value) {
    el("txnDate").value = new Date().toISOString().slice(0, 10);
  }
}

/* Auth Tabs & Handlers */
el("tabLogin").addEventListener("click", () => {
  el("tabLogin").classList.add("active");
  el("tabRegister").classList.remove("active");
  el("loginForm").classList.remove("hidden");
  el("registerForm").classList.add("hidden");
  showAuthError("");
});

el("tabRegister").addEventListener("click", () => {
  el("tabRegister").classList.add("active");
  el("tabLogin").classList.remove("active");
  el("registerForm").classList.remove("hidden");
  el("loginForm").classList.add("hidden");
  showAuthError("");
});

el("demoFillBtn").addEventListener("click", () => {
  el("loginEmail").value = "alok@example.com";
  el("loginPassword").value = "demo1234";
});

el("loginForm").addEventListener("submit", async (e) => {
  e.preventDefault();
  showAuthError("");
  try {
    const user = await api("/api/login", {
      method: "POST",
      body: JSON.stringify({
        email: el("loginEmail").value,
        password: el("loginPassword").value,
      }),
    });
    showAppView(user);
    await loadDashboard();
  } catch (err) {
    showAuthError(err.message);
  }
});

el("registerForm").addEventListener("submit", async (e) => {
  e.preventDefault();
  showAuthError("");
  try {
    const user = await api("/api/register", {
      method: "POST",
      body: JSON.stringify({
        fullName: el("regName").value,
        email: el("regEmail").value,
        password: el("regPassword").value,
      }),
    });
    showAppView(user);
    await loadDashboard();
  } catch (err) {
    showAuthError(err.message);
  }
});

el("logoutBtn").addEventListener("click", async () => {
  await api("/api/logout", { method: "POST" }).catch(() => {});
  showAuthView();
});

/* Dashboard Data Loading */
async function loadDashboard() {
  await loadCategories();
  await Promise.all([loadSummary(), loadTransactions()]);
}

async function loadCategories() {
  state.categories = await api("/api/categories");
  populateCategorySelects();
}

function populateCategorySelects() {
  const selectedType = el("txnType").value;
  const txnSelect = el("txnCategory");
  const prevTxnVal = txnSelect.value;

  const filtered = state.categories.filter((c) => c.type === selectedType);
  txnSelect.innerHTML = "";
  filtered.forEach((c) => {
    const opt = document.createElement("option");
    opt.value = c.id;
    opt.textContent = c.name;
    txnSelect.appendChild(opt);
  });
  if (filtered.some((c) => String(c.id) === String(prevTxnVal))) {
    txnSelect.value = prevTxnVal;
  }

  const filterSelect = el("filterCategory");
  const prevFilter = filterSelect.value;
  filterSelect.innerHTML = '<option value="">All Categories</option>';
  state.categories.forEach((c) => {
    const opt = document.createElement("option");
    opt.value = c.id;
    opt.textContent = `${c.name} (${c.type})`;
    filterSelect.appendChild(opt);
  });
  filterSelect.value = prevFilter;
}

async function loadSummary() {
  const summary = await api(`/api/summary?month=${encodeURIComponent(state.month)}`);
  state.summary = summary;

  el("kpiIncome").textContent = formatINR(summary.totalIncome);
  el("kpiExpense").textContent = formatINR(summary.totalExpense);

  const balEl = el("kpiBalance");
  balEl.textContent = formatINR(summary.netBalance);
  balEl.className = `kpi-value ${summary.netBalance >= 0 ? "text-green" : "text-red"}`;

  const overallPct = summary.totalBudget > 0
    ? ((summary.totalExpense / summary.totalBudget) * 100).toFixed(1)
    : "0.0";
  el("kpiBudgetUsed").textContent = `${overallPct}%`;

  renderBudgets(summary.budgets || []);
}

function renderBudgets(budgets) {
  const container = el("budgetList");
  const alertBanner = el("budgetAlertBanner");
  container.innerHTML = "";

  const overBudgetNames = [];

  if (budgets.length === 0) {
    container.innerHTML = '<p class="empty-state">No expense categories yet.</p>';
    alertBanner.classList.add("hidden");
    return;
  }

  budgets.forEach((b) => {
    const pct = b.monthlyBudget > 0 ? (b.spentAmount / b.monthlyBudget) * 100 : 0;
    const widthPct = Math.min(pct, 100);
    let fillClass = "";
    if (pct > 100) {
      fillClass = "over";
      overBudgetNames.push(`${b.categoryName} (${pct.toFixed(0)}%)`);
    } else if (pct >= 80) {
      fillClass = "warn";
    }

    const item = document.createElement("div");
    item.className = "budget-item";

    const top = document.createElement("div");
    top.className = "budget-top";

    const title = document.createElement("span");
    title.className = "budget-title";
    title.textContent = b.categoryName;

    const meta = document.createElement("div");
    meta.className = "budget-meta";

    const amounts = document.createElement("span");
    amounts.textContent = b.monthlyBudget > 0
      ? `${formatINR(b.spentAmount)} / ${formatINR(b.monthlyBudget)} (${pct.toFixed(0)}%)`
      : `${formatINR(b.spentAmount)} (No limit)`;

    const editBtn = document.createElement("button");
    editBtn.type = "button";
    editBtn.className = "btn btn-outline btn-sm";
    editBtn.textContent = "Edit Limit";
    editBtn.addEventListener("click", () => promptBudgetEdit(b));

    meta.append(amounts, editBtn);
    top.append(title, meta);

    const track = document.createElement("div");
    track.className = "progress-track";
    const fill = document.createElement("div");
    fill.className = `progress-fill ${fillClass}`.trim();
    fill.style.width = `${widthPct}%`;
    track.appendChild(fill);

    item.append(top, track);
    container.appendChild(item);
  });

  if (overBudgetNames.length > 0) {
    alertBanner.textContent = `Budget Alert: Exceeded monthly limit in ${overBudgetNames.join(", ")}.`;
    alertBanner.classList.remove("hidden");
  } else {
    alertBanner.classList.add("hidden");
  }
}

async function promptBudgetEdit(budgetItem) {
  const input = window.prompt(
    `Set monthly budget (₹) for "${budgetItem.categoryName}":`,
    String(budgetItem.monthlyBudget)
  );
  if (input === null) return;
  const amount = Number(input);
  if (Number.isNaN(amount) || amount < 0) {
    alert("Please enter a valid non-negative number.");
    return;
  }
  try {
    await api("/api/categories/budget", {
      method: "PUT",
      body: JSON.stringify({ categoryId: budgetItem.categoryId, monthlyBudget: amount }),
    });
    showToast(`Updated budget for ${budgetItem.categoryName}`);
    await loadSummary();
  } catch (err) {
    alert(err.message);
  }
}

async function loadTransactions() {
  const params = new URLSearchParams({ month: state.month });
  const catId = el("filterCategory").value;
  const search = el("filterSearch").value.trim();
  if (catId) params.set("categoryId", catId);
  if (search) params.set("search", search);

  state.transactions = await api(`/api/transactions?${params.toString()}`);
  renderTransactions();
}

function renderTransactions() {
  const tbody = el("txnTableBody");
  const emptyMsg = el("emptyTxnMsg");
  tbody.innerHTML = "";

  if (state.transactions.length === 0) {
    emptyMsg.classList.remove("hidden");
    return;
  }
  emptyMsg.classList.add("hidden");

  state.transactions.forEach((t) => {
    const tr = document.createElement("tr");

    const tdDate = document.createElement("td");
    tdDate.textContent = t.txnDate;

    const tdDesc = document.createElement("td");
    tdDesc.textContent = t.description;

    const tdCat = document.createElement("td");
    tdCat.textContent = t.categoryName;

    const tdType = document.createElement("td");
    const badge = document.createElement("span");
    badge.className = `badge ${t.type === "INCOME" ? "badge-income" : "badge-expense"}`;
    badge.textContent = t.type;
    tdType.appendChild(badge);

    const tdAmount = document.createElement("td");
    tdAmount.className = `right ${t.type === "INCOME" ? "text-green" : "text-red"}`;
    tdAmount.textContent = `${t.type === "INCOME" ? "+" : "-"}${formatINR(t.amount)}`;

    const tdActions = document.createElement("td");
    tdActions.className = "right";

    const editBtn = document.createElement("button");
    editBtn.type = "button";
    editBtn.className = "btn btn-outline btn-sm";
    editBtn.textContent = "Edit";
    editBtn.style.marginRight = "0.4rem";
    editBtn.addEventListener("click", () => startEditTransaction(t));

    const delBtn = document.createElement("button");
    delBtn.type = "button";
    delBtn.className = "btn btn-outline btn-sm text-red";
    delBtn.textContent = "Delete";
    delBtn.addEventListener("click", () => deleteTransaction(t.id));

    tdActions.append(editBtn, delBtn);
    tr.append(tdDate, tdDesc, tdCat, tdType, tdAmount, tdActions);
    tbody.appendChild(tr);
  });
}

function startEditTransaction(t) {
  el("txnId").value = t.id;
  el("txnType").value = t.type;
  populateCategorySelects();
  el("txnCategory").value = t.categoryId;
  el("txnAmount").value = t.amount;
  el("txnDate").value = t.txnDate;
  el("txnDesc").value = t.description;
  el("txnFormTitle").textContent = "Edit Transaction";
  el("txnSubmitBtn").textContent = "Update Transaction";
  el("cancelEditBtn").classList.remove("hidden");
  window.scrollTo({ top: 0, behavior: "smooth" });
}

function resetTransactionForm() {
  el("txnId").value = "";
  el("txnAmount").value = "";
  el("txnDesc").value = "";
  el("txnDate").value = new Date().toISOString().slice(0, 10);
  el("txnFormTitle").textContent = "Add Transaction";
  el("txnSubmitBtn").textContent = "Save Transaction";
  el("cancelEditBtn").classList.add("hidden");
}

el("cancelEditBtn").addEventListener("click", resetTransactionForm);

el("txnType").addEventListener("change", populateCategorySelects);

el("txnForm").addEventListener("submit", async (e) => {
  e.preventDefault();
  const id = el("txnId").value;
  const payload = {
    categoryId: Number(el("txnCategory").value),
    amount: Number(el("txnAmount").value),
    txnDate: el("txnDate").value,
    description: el("txnDesc").value.trim(),
  };

  try {
    if (id) {
      payload.id = Number(id);
      await api("/api/transactions", { method: "PUT", body: JSON.stringify(payload) });
      showToast("Transaction updated");
    } else {
      await api("/api/transactions", { method: "POST", body: JSON.stringify(payload) });
      showToast("Transaction added");
    }
    resetTransactionForm();
    await Promise.all([loadSummary(), loadTransactions()]);
  } catch (err) {
    alert(err.message);
  }
});

async function deleteTransaction(id) {
  if (!window.confirm("Delete this transaction?")) return;
  try {
    await api(`/api/transactions?id=${id}`, { method: "DELETE" });
    showToast("Transaction deleted");
    await Promise.all([loadSummary(), loadTransactions()]);
  } catch (err) {
    alert(err.message);
  }
}

el("catType").addEventListener("change", () => {
  const isExpense = el("catType").value === "EXPENSE";
  el("catBudgetWrap").classList.toggle("hidden", !isExpense);
});

el("categoryForm").addEventListener("submit", async (e) => {
  e.preventDefault();
  const type = el("catType").value;
  const payload = {
    name: el("catName").value.trim(),
    type,
    monthlyBudget: type === "EXPENSE" ? Number(el("catBudget").value || 0) : 0,
  };
  try {
    await api("/api/categories", { method: "POST", body: JSON.stringify(payload) });
    el("catName").value = "";
    showToast(`Category "${payload.name}" added`);
    await Promise.all([loadCategories(), loadSummary()]);
  } catch (err) {
    alert(err.message);
  }
});

el("monthFilter").addEventListener("change", async (e) => {
  if (!e.target.value) return;
  state.month = e.target.value;
  await Promise.all([loadSummary(), loadTransactions()]);
});

el("filterCategory").addEventListener("change", loadTransactions);
el("filterSearch").addEventListener("input", () => {
  clearTimeout(el("filterSearch")._timer);
  el("filterSearch")._timer = setTimeout(loadTransactions, 200);
});

el("exportCsvBtn").addEventListener("click", () => {
  window.location.href = `/api/export?month=${encodeURIComponent(state.month)}`;
});

/* Initial Session Check */
(async function init() {
  try {
    const user = await api("/api/me");
    showAppView(user);
    await loadDashboard();
  } catch {
    showAuthView();
  }
})();
