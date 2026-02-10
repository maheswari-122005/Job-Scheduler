// API Base URL
const API_BASE = '/api';

// --- Toast Notification System ---
function showToast(message, type = 'info') {
    const container = document.getElementById('toastContainer');
    if (!container) return;

    const toast = document.createElement('div');
    toast.className = `toast ${type}`;
    toast.innerHTML = `
        <i class="fas ${type === 'success' ? 'fa-check-circle' : type === 'error' ? 'fa-exclamation-circle' : 'fa-info-circle'}"></i>
        <div class="toast-message">${message}</div>
    `;

    container.appendChild(toast);

    // Trigger animation
    setTimeout(() => toast.classList.add('show'), 10);

    // Auto remove
    setTimeout(() => {
        toast.classList.remove('show');
        setTimeout(() => toast.remove(), 300);
    }, 4000);
}

// --- API Utilities ---
async function fetchJson(url, options = {}) {
    try {
        const response = await fetch(url, options);
        if (!response.ok) {
            // Try to parse error message
            let errMsg = `HTTP error! status: ${response.status}`;
            try {
                const errData = await response.json();
                if (errData.message) errMsg = errData.message;
            } catch (e) { }
            throw new Error(errMsg);
        }
        return await response.json();
    } catch (e) {
        console.error('Fetch error:', e);
        showToast(e.message || 'An error occurred', 'error');
        return null;
    }
}

// --- Formatters ---
function formatDate(isoString) {
    if (!isoString) return '<span style="color: var(--slate-400)">-</span>';
    const date = new Date(isoString);
    return date.toLocaleString();
}

function formatDuration(start, end) {
    if (!start || !end) return '-';
    const diff = new Date(end) - new Date(start);
    return `${diff}ms`;
}

function createStatusBadge(status) {
    const statusMap = {
        'SUCCESS': 'badge-success',
        'FAILED': 'badge-failed',
        'RUNNING': 'badge-running',
        'PENDING': 'badge-pending'
    };
    const cls = statusMap[status] || 'badge-pending';
    return `<span class="badge ${cls}">${status}</span>`;
}

// --- Page Logic: Dashboard ---
async function loadDashboard() {
    const instances = await fetchJson(`${API_BASE}/job-instances`);
    if (!instances) return;

    // Stats
    const total = instances.length;
    const running = instances.filter(i => i.status === 'RUNNING').length;
    const failed = instances.filter(i => i.status === 'FAILED').length;
    const success = instances.filter(i => i.status === 'SUCCESS').length;

    // Update with animation
    animateValue('totalJobs', total);
    animateValue('runningJobs', running);
    animateValue('failedJobs', failed);
    animateValue('successJobs', success);

    // Table
    const sorted = instances.sort((a, b) => new Date(b.createdAt) - new Date(a.createdAt)).slice(0, 10);
    const tbody = document.querySelector('#jobsTable tbody');
    if (!tbody) return;

    if (sorted.length === 0) {
        tbody.innerHTML = '<tr><td colspan="7" style="text-align:center; padding: 2rem; color: var(--slate-400);">No jobs found.</td></tr>';
        return;
    }

    tbody.innerHTML = sorted.map(job => `
        <tr>
            <td>#${job.id}</td>
            <td><strong>${job.jobDefinition?.name || 'Unknown'}</strong></td>
            <td>${createStatusBadge(job.status)}</td>
            <td>${formatDate(job.scheduledAt)}</td>
            <td>${formatDate(job.startedAt)}</td>
            <td>${formatDuration(job.startedAt, job.finishedAt)}</td>
            <td>
                <button class="btn btn-sm btn-secondary" onclick="viewLogs(${job.id})">
                    <i class="fas fa-list-alt"></i> Logs
                </button>
            </td>
        </tr>
    `).join('');
}

function animateValue(id, value) {
    const obj = document.getElementById(id);
    if (!obj) return;
    // Simple direct update for now, can add counting animation if needed
    obj.textContent = value;
}

// --- Page Logic: Definitions ---
async function loadDefinitions() {
    const definitions = await fetchJson(`${API_BASE}/job-definitions`);
    if (!definitions) return;

    const tbody = document.querySelector('#definitionsTable tbody');
    if (!tbody) return;

    if (definitions.length === 0) {
        tbody.innerHTML = '<tr><td colspan="5" style="text-align:center; padding: 2rem;">No definitions found.</td></tr>';
        return;
    }

    tbody.innerHTML = definitions.map(def => `
        <tr>
            <td>${def.id}</td>
            <td><strong>${def.name}</strong></td>
            <td><span class="badge badge-pending" style="background: var(--slate-100); color: var(--slate-700)">${def.jobType?.code || '-'}</span></td>
            <td>
                ${def.enabled
            ? '<span class="badge badge-success">Active</span>'
            : '<span class="badge badge-failed">Disabled</span>'}
            </td>
            <td>
                <button class="btn btn-sm btn-primary" onclick="triggerJob(${def.id})">
                    <i class="fas fa-play"></i> Run
                </button>
            </td>
        </tr>
    `).join('');
}

// --- Page Logic: Types ---
async function loadJobTypes() {
    const types = await fetchJson(`${API_BASE}/job-types`);
    if (!types) return;

    // Table
    const tbody = document.querySelector('#typesTable tbody');
    if (tbody) {
        if (types.length === 0) {
            tbody.innerHTML = '<tr><td colspan="4" style="text-align:center;">No job types found.</td></tr>';
        } else {
            tbody.innerHTML = types.map(type => `
                <tr>
                    <td>${type.id}</td>
                    <td><code>${type.code}</code></td>
                    <td>${type.description}</td>
                    <td>${type.enabled ? '<i class="fas fa-check-circle" style="color:var(--success-text)"></i>' : '<i class="fas fa-times-circle" style="color:var(--slate-400)"></i>'}</td>
                </tr>
            `).join('');
        }
    }

    // Dropdown in Modal
    const select = document.getElementById('defType');
    if (select) {
        select.innerHTML = '<option value="" disabled selected>Select a job type...</option>' +
            types.map(type => `
                <option value="${type.id}">${type.code} - ${type.description}</option>
            `).join('');
    }
}

// --- Actions ---
async function triggerJob(defId) {
    if (!confirm('Are you sure you want to trigger this job?')) return;

    // Show temporary interaction feedback
    showToast('Triggering job...', 'info');

    const result = await fetchJson(`${API_BASE}/jobs/trigger`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ jobDefinitionId: defId, payload: {} })
    });

    if (result) {
        showToast('Job triggered successfully! Instance ID: ' + result.jobInstanceId, 'success');
        if (window.location.pathname.includes('index.html')) loadDashboard();
    }
}



// --- Initialization ---
document.addEventListener('DOMContentLoaded', () => {
    const path = window.location.pathname;

    // Common Interactions
    setupModals();

    // Route Logic
    if (path.endsWith('index.html') || path === '/' || path.endsWith('/')) {
        loadDashboard();
        document.getElementById('refreshBtn')?.addEventListener('click', () => {
            loadDashboard();
            showToast('Dashboard refreshed', 'info');
        });
        // Auto refresh every 30s
        setInterval(loadDashboard, 30000);
    } else if (path.endsWith('schedules.html')) {
        loadSchedules();
        loadJobDefinitionsForSchedule(); // For dropdown
        setupForm('createScheduleForm', handleCreateSchedule);
    } else if (path.endsWith('definitions.html')) {
        loadDefinitions();
        loadJobTypes(); // For dropdown
        setupForm('createDefForm', handleCreateDefinition);
    } else if (path.endsWith('types.html')) {
        loadJobTypes();
        setupForm('createTypeForm', handleCreateType);
    }
});

// --- Page Logic: Schedules ---
async function loadSchedules() {
    const schedules = await fetchJson(`${API_BASE}/job-schedules`);
    if (!schedules) return;

    const tbody = document.querySelector('#schedulesTable tbody');
    if (!tbody) return;

    if (schedules.length === 0) {
        tbody.innerHTML = '<tr><td colspan="6" style="text-align:center; padding: 2rem;">No schedules found.</td></tr>';
        return;
    }

    tbody.innerHTML = schedules.map(sch => `
        <tr>
            <td>${sch.id}</td>
            <td><strong>${sch.jobDefinition?.name || 'Unknown'}</strong></td>
            <td>${sch.cronExpression || formatDate(sch.runAt)}</td>
            <td>${sch.timezone}</td>
            <td>${sch.enabled
            ? '<span class="badge badge-success">Active</span>'
            : '<span class="badge badge-failed">Disabled</span>'}
            </td>
            <td>${formatDate(sch.lastTriggeredAt)}</td>
        </tr>
    `).join('');
}

// --- Action: View Logs ---
async function viewLogs(jobId) {
    const modal = document.getElementById('logModal');
    const content = document.getElementById('logContent');
    if (!modal || !content) return;

    modal.style.display = 'flex';
    setTimeout(() => modal.classList.add('show'), 10);
    content.innerHTML = '<p>Loading logs...</p>';

    const logs = await fetchJson(`${API_BASE}/job-instances/${jobId}/logs`);

    if (!logs || logs.length === 0) {
        content.innerHTML = '<p style="color: var(--slate-400);">No logs found for this execution.</p>';
        return;
    }

    content.innerHTML = logs.map(log => `
        <div class="log-entry ${log.logLevel.toLowerCase()}">
            <span class="log-time">[${formatDate(log.createdAt)}]</span>
            <span class="log-level ${log.logLevel}">${log.logLevel}</span>
            <span class="log-message">${log.message}</span>
        </div>
    `).join('');
}

// --- Modal & Form System ---
function setupModals() {
    const modals = document.querySelectorAll('.modal');
    modals.forEach(modal => {
        const closeBtn = modal.querySelector('.close');
        const cancelBtn = modal.querySelector('.close-modal-btn');

        const closeModal = () => {
            modal.classList.remove('show');
            setTimeout(() => modal.style.display = 'none', 300);
        };

        if (closeBtn) closeBtn.onclick = closeModal;
        if (cancelBtn) cancelBtn.onclick = closeModal;

        window.onclick = (e) => {
            if (e.target == modal) closeModal();
        };
    });

    // Open buttons
    const btns = {
        'createDefBtn': 'createDefModal',
        'createTypeBtn': 'createTypeModal',
        'createScheduleBtn': 'createScheduleModal'
    };

    for (const [btnId, modalId] of Object.entries(btns)) {
        const btn = document.getElementById(btnId);
        if (btn) {
            btn.onclick = () => {
                const modal = document.getElementById(modalId);
                modal.style.display = 'flex';
                setTimeout(() => modal.classList.add('show'), 10);
            };
        }
    }
}

function setupForm(formId, submitHandler) {
    const form = document.getElementById(formId);
    if (!form) return;

    form.onsubmit = async (e) => {
        e.preventDefault();
        const formData = new FormData(form);
        const data = Object.fromEntries(formData.entries());
        data.enabled = !!data.enabled; // Checkbox handling

        await submitHandler(data, form);
    };
}

async function handleCreateDefinition(data, form) {
    // Validate JSON
    try {
        data.params = JSON.parse(data.params);
    } catch (e) {
        showToast('Invalid JSON in parameters', 'error');
        return;
    }

    const result = await fetchJson(`${API_BASE}/job-definitions`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(data)
    });

    if (result) {
        showToast('Job Definition created successfully', 'success');
        document.getElementById('createDefModal').click(); // Close modal (hacky but works with window.onclick)
        // Or better:
        const modal = document.getElementById('createDefModal');
        modal.classList.remove('show');
        setTimeout(() => modal.style.display = 'none', 300);

        form.reset();
        loadDefinitions();
    }
}

async function handleCreateType(data, form) {
    const result = await fetchJson(`${API_BASE}/job-types`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
            code: data.code,
            description: data.description,
            enabled: data.enabled,
            config: {}
        })
    });

    if (result) {
        showToast('Job Type created successfully', 'success');
        const modal = document.getElementById('createTypeModal');
        modal.classList.remove('show');
        setTimeout(() => modal.style.display = 'none', 300);

        form.reset();
        loadJobTypes();
    }
}

// --- Schedule Creation ---
async function loadJobDefinitionsForSchedule() {
    const definitions = await fetchJson(`${API_BASE}/job-definitions`);
    if (!definitions) return;

    const select = document.getElementById('scheduleJobDef');
    if (select) {
        select.innerHTML = '<option value="" disabled selected>Select a job definition...</option>' +
            definitions.map(def => `
                <option value="${def.id}">${def.name} (${def.jobType?.code || 'Unknown Type'})</option>
            `).join('');
    }
}

async function handleCreateSchedule(data, form) {
    // datetime-local value is already in the format "YYYY-MM-DDTHH:mm" which is compatible with LocalDateTime
    // Do NOT convert to ISO format as that adds timezone suffix which LocalDateTime doesn't parse
    const runAtValue = data.runAt || null;

    const result = await fetchJson(`${API_BASE}/job-schedules`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
            jobDefinitionId: parseInt(data.jobDefinitionId),
            runAt: runAtValue,
            timezone: data.timezone,
            enabled: data.enabled
        })
    });

    if (result) {
        showToast('Schedule created successfully', 'success');
        const modal = document.getElementById('createScheduleModal');
        modal.classList.remove('show');
        setTimeout(() => modal.style.display = 'none', 300);

        form.reset();
        loadSchedules();
    }
}

