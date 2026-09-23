// Determine API Base URL depending on how the frontend is loaded
const API_BASE = window.location.protocol === 'file:'
    ? 'http://localhost:8080' 
    : '';

// Global application state
const state = {
    token: localStorage.getItem('token') || null,
    user: JSON.parse(localStorage.getItem('user')) || null,
    projects: [],
    activeProjectId: localStorage.getItem('activeProjectId') || null,
    activeProject: null,
    tasks: [],
    members: [],
    activeView: 'projects',
    charts: {
        status: null,
        assignee: null
    }
};

/* -----------------------------------------
   1. API Wrapper Helper
----------------------------------------- */
async function apiFetch(endpoint, options = {}) {
    const url = `${API_BASE}${endpoint}`;
    
    // Set headers
    const headers = {
        'Content-Type': 'application/json',
        ...(options.headers || {})
    };
    
    if (state.token) {
        headers['Authorization'] = `Bearer ${state.token}`;
    }
    
    const config = {
        ...options,
        headers
    };
    
    try {
        const response = await fetch(url, config);
        
        // Handle 204 No Content
        if (response.status === 204) {
            return null;
        }
        
        const data = await response.json();
        
        if (!response.ok) {
            // Check for authentication expiration
            if (response.status === 401) {
                auth.logout();
                ui.showToast('Session expired. Please log in again.', 'error');
                throw new Error('Unauthorized');
            }
            throw new Error(data.message || 'An error occurred');
        }
        
        return data;
    } catch (error) {
        console.error(`API Error on ${endpoint}:`, error);
        throw error;
    }
}

/* -----------------------------------------
   2. Authentication Module
----------------------------------------- */
const auth = {
    showSignup(e) {
        if (e) e.preventDefault();
        document.getElementById('login-card').style.display = 'none';
        document.getElementById('signup-card').style.display = 'flex';
    },

    showLogin(e) {
        if (e) e.preventDefault();
        document.getElementById('signup-card').style.display = 'none';
        document.getElementById('login-card').style.display = 'flex';
    },

    async login() {
        const email = document.getElementById('login-email').value;
        const password = document.getElementById('login-password').value;
        
        try {
            const data = await apiFetch('/api/auth/login', {
                method: 'POST',
                body: JSON.stringify({ email, password })
            });
            
            this.setSession(data.token, {
                userId: data.userId,
                name: data.name,
                email: data.email
            });
            
            ui.showToast(`Welcome back, ${data.name}!`, 'success');
            ui.initializeState();
        } catch (error) {
            ui.showToast(error.message || 'Login failed. Check your credentials.', 'error');
        }
    },

    async signup() {
        const name = document.getElementById('signup-name').value;
        const email = document.getElementById('signup-email').value;
        const password = document.getElementById('signup-password').value;
        
        try {
            await apiFetch('/api/auth/signup', {
                method: 'POST',
                body: JSON.stringify({ name, email, password })
            });
            
            ui.showToast('Registration successful! Logging in...', 'success');
            
            // Auto login after successful signup
            const data = await apiFetch('/api/auth/login', {
                method: 'POST',
                body: JSON.stringify({ email, password })
            });
            
            this.setSession(data.token, {
                userId: data.userId,
                name: data.name,
                email: data.email
            });
            
            ui.initializeState();
        } catch (error) {
            ui.showToast(error.message || 'Signup failed. Email might already exist.', 'error');
        }
    },

    setSession(token, user) {
        state.token = token;
        state.user = user;
        localStorage.setItem('token', token);
        localStorage.setItem('user', JSON.stringify(user));
    },

    logout() {
        state.token = null;
        state.user = null;
        state.projects = [];
        state.activeProjectId = null;
        state.activeProject = null;
        state.tasks = [];
        state.members = [];
        
        localStorage.removeItem('token');
        localStorage.removeItem('user');
        localStorage.removeItem('activeProjectId');
        
        document.getElementById('app-view').style.display = 'none';
        document.getElementById('auth-view').style.display = 'flex';
        document.getElementById('login-form').reset();
        document.getElementById('signup-form').reset();
    }
};

/* -----------------------------------------
   3. Routing Module
----------------------------------------- */
const router = {
    navigateTo(view) {
        if (!state.token) {
            auth.logout();
            return;
        }

        // If trying to access project-specific views without an active project, redirect to projects list
        if (view !== 'projects' && !state.activeProjectId) {
            ui.showToast('Please select or create a project first.', 'info');
            view = 'projects';
        }

        state.activeView = view;
        
        // Toggle active navigation classes
        document.querySelectorAll('.sidebar-nav .nav-item').forEach(item => {
            item.classList.remove('active');
        });
        
        const activeNavItem = document.getElementById(`nav-${view}`);
        if (activeNavItem) activeNavItem.classList.add('active');
        
        // Toggle view visibility
        document.querySelectorAll('.view-section').forEach(section => {
            section.classList.remove('active');
        });
        document.getElementById(`${view}-view`).classList.add('active');

        // Set View Header details
        this.updateHeader(view);

        // Load page-specific data
        this.loadViewData(view);
    },

    updateHeader(view) {
        const viewTitle = document.getElementById('view-title');
        const headerBadge = document.getElementById('header-badge');
        const headerActions = document.getElementById('header-actions');
        
        headerActions.innerHTML = ''; // Reset actions

        if (state.activeProject) {
            headerBadge.textContent = state.activeProject.name;
            headerBadge.className = `header-project-badge ${state.activeProject.currentUserRole.toLowerCase()}`;
        } else {
            headerBadge.textContent = 'No Project Selected';
            headerBadge.className = 'header-project-badge';
        }

        switch (view) {
            case 'projects':
                viewTitle.textContent = 'Projects Directory';
                break;
            case 'dashboard':
                viewTitle.textContent = 'Project Dashboard';
                break;
            case 'board':
                viewTitle.textContent = 'Kanban Board';
                // Add "Create Task" button for Admins or Members
                headerActions.innerHTML = `
                    <button class="primary-btn" onclick="tasks.openCreateModal()">
                        <i class="fa-solid fa-plus"></i>
                        <span>Create Task</span>
                    </button>
                `;
                break;
            case 'members':
                viewTitle.textContent = 'Collaborator Workspace';
                break;
        }
    },

    loadViewData(view) {
        switch (view) {
            case 'projects':
                projects.loadProjects();
                break;
            case 'dashboard':
                dashboard.loadDashboard();
                break;
            case 'board':
                tasks.loadTasks();
                break;
            case 'members':
                projects.loadMembers();
                break;
        }
    }
};

/* -----------------------------------------
   4. Projects Module
----------------------------------------- */
const projects = {
    async loadProjects() {
        try {
            const data = await apiFetch('/api/projects');
            state.projects = data;
            this.renderProjectSelect();
            
            if (state.activeView === 'projects') {
                this.renderProjectsGrid();
            }
        } catch (error) {
            ui.showToast('Failed to load projects.', 'error');
        }
    },

    renderProjectSelect() {
        const select = document.getElementById('project-select');
        select.innerHTML = '<option value="">No Active Project</option>';
        
        state.projects.forEach(p => {
            const option = document.createElement('option');
            option.value = p.id;
            option.textContent = p.name;
            if (String(p.id) === String(state.activeProjectId)) {
                option.selected = true;
            }
            select.appendChild(option);
        });
    },

    renderProjectsGrid() {
        const grid = document.getElementById('projects-grid');
        grid.innerHTML = '';
        
        if (state.projects.length === 0) {
            grid.innerHTML = `
                <div class="empty-state">
                    <i class="fa-solid fa-folder-open"></i>
                    <h3>No Projects Found</h3>
                    <p>Get started by creating your first collaborative team project workspace.</p>
                    <button class="primary-btn" onclick="ui.showModal('project-modal')">
                        <i class="fa-solid fa-plus"></i>
                        <span>Create Project</span>
                    </button>
                </div>
            `;
            return;
        }
        
        state.projects.forEach(p => {
            const card = document.createElement('div');
            card.className = 'project-card animate-slide-up';
            card.onclick = () => this.selectProject(p.id, true);
            
            const roleClass = p.currentUserRole.toLowerCase();
            const dateStr = new Date(p.createdAt).toLocaleDateString(undefined, {
                year: 'numeric', month: 'short', day: 'numeric'
            });

            card.innerHTML = `
                <div class="project-card-header">
                    <h3 class="project-card-title">${ui.escapeHTML(p.name)}</h3>
                    <span class="project-role-tag ${roleClass}">${p.currentUserRole}</span>
                </div>
                <p class="project-card-desc">${ui.escapeHTML(p.description || 'No description provided.')}</p>
                <div class="project-card-meta">
                    <div class="project-card-creator">
                        <i class="fa-regular fa-user"></i>
                        <span>${ui.escapeHTML(p.creatorName)}</span>
                    </div>
                    <span>Created ${dateStr}</span>
                </div>
            `;
            grid.appendChild(card);
        });
    },

    async selectProject(projectId, navigateToDashboard = false) {
        if (!projectId) {
            state.activeProjectId = null;
            state.activeProject = null;
            localStorage.removeItem('activeProjectId');
            this.renderProjectSelect();
            router.navigateTo('projects');
            return;
        }

        try {
            const p = await apiFetch(`/api/projects/${projectId}`);
            state.activeProjectId = p.id;
            state.activeProject = p;
            localStorage.setItem('activeProjectId', p.id);
            
            this.renderProjectSelect();
            
            // Pre-fetch members to resolve assignees in board/dashboard dropdowns
            await this.fetchMembersData();

            if (navigateToDashboard) {
                router.navigateTo('dashboard');
            } else {
                router.navigateTo(state.activeView);
            }
        } catch (error) {
            ui.showToast('Failed to activate project workspace.', 'error');
            this.selectProject(null);
        }
    },

    async createProject() {
        const name = document.getElementById('project-name').value;
        const description = document.getElementById('project-desc').value;
        
        try {
            const newProject = await apiFetch('/api/projects', {
                method: 'POST',
                body: JSON.stringify({ name, description })
            });
            
            ui.hideModal('project-modal');
            ui.showToast(`Project "${name}" created successfully!`, 'success');
            
            // Set active and load
            await this.loadProjects();
            await this.selectProject(newProject.id, true);
        } catch (error) {
            ui.showToast(error.message || 'Failed to create project.', 'error');
        }
    },

    async fetchMembersData() {
        if (!state.activeProjectId) return;
        try {
            state.members = await apiFetch(`/api/projects/${state.activeProjectId}/members`);
        } catch (error) {
            console.error('Error fetching members:', error);
        }
    },

    async loadMembers() {
        await this.fetchMembersData();
        this.renderMembersTable();
        
        // Configure "Invite Member" layout visibility based on role
        const addSection = document.getElementById('add-member-section');
        if (state.activeProject && state.activeProject.currentUserRole === 'ADMIN') {
            addSection.style.display = 'flex';
        } else {
            addSection.style.display = 'none';
        }
    },

    renderMembersTable() {
        const tbody = document.getElementById('members-table-body');
        tbody.innerHTML = '';
        
        const isAdmin = state.activeProject && state.activeProject.currentUserRole === 'ADMIN';

        state.members.forEach(m => {
            const tr = document.createElement('tr');
            const initials = m.name.split(' ').map(n => n[0]).join('').substring(0, 2).toUpperCase();
            
            // Determine action column content
            let actionBtn = '';
            // Only admins can delete members, and cannot delete themselves or project creator from here
            if (isAdmin && m.userId !== state.user.userId && m.userId !== state.activeProject.creatorId) {
                actionBtn = `<button class="remove-member-btn" onclick="projects.removeMember(${m.userId})">Remove</button>`;
            } else if (m.userId === state.activeProject.creatorId) {
                actionBtn = `<span style="font-size:12px; color:var(--text-muted);">Creator</span>`;
            } else {
                actionBtn = `<span style="font-size:12px; color:var(--text-muted);">-</span>`;
            }

            tr.innerHTML = `
                <td>
                    <div class="member-identity">
                        <div class="mini-avatar">${initials}</div>
                        <span style="font-weight:600;">${ui.escapeHTML(m.name)} ${m.userId === state.user.userId ? '(You)' : ''}</span>
                    </div>
                </td>
                <td style="color:var(--text-secondary);">${ui.escapeHTML(m.email)}</td>
                <td>
                    <span class="project-role-tag ${m.role.toLowerCase()}">${m.role}</span>
                </td>
                <td>${actionBtn}</td>
            `;
            tbody.appendChild(tr);
        });
    },

    async addMember() {
        const email = document.getElementById('member-email').value;
        const role = document.getElementById('member-role').value;
        
        try {
            await apiFetch(`/api/projects/${state.activeProjectId}/members`, {
                method: 'POST',
                body: JSON.stringify({ email, role })
            });
            
            ui.showToast(`User ${email} added to project.`, 'success');
            document.getElementById('add-member-form').reset();
            this.loadMembers();
        } catch (error) {
            ui.showToast(error.message || 'Failed to add member. Make sure the user is registered.', 'error');
        }
    },

    async removeMember(userId) {
        if (!confirm('Are you sure you want to remove this member from the project? This will unassign all their tasks.')) {
            return;
        }

        try {
            await apiFetch(`/api/projects/${state.activeProjectId}/members/${userId}`, {
                method: 'DELETE'
            });
            
            ui.showToast('Member removed from project.', 'success');
            this.loadMembers();
        } catch (error) {
            ui.showToast(error.message || 'Failed to remove member.', 'error');
        }
    }
};

/* -----------------------------------------
   5. Tasks Module (Kanban Board)
----------------------------------------- */
const tasks = {
    async loadTasks() {
        try {
            const data = await apiFetch(`/api/projects/${state.activeProjectId}/tasks`);
            state.tasks = data;
            this.renderKanbanBoard();
        } catch (error) {
            ui.showToast('Failed to load project tasks.', 'error');
        }
    },

    renderKanbanBoard() {
        const cols = {
            'TO_DO': {
                cards: document.getElementById('cards-todo'),
                count: document.getElementById('count-todo'),
                items: []
            },
            'IN_PROGRESS': {
                cards: document.getElementById('cards-inprogress'),
                count: document.getElementById('count-inprogress'),
                items: []
            },
            'DONE': {
                cards: document.getElementById('cards-done'),
                count: document.getElementById('count-done'),
                items: []
            }
        };

        // Reset columns
        Object.values(cols).forEach(col => col.cards.innerHTML = '');

        // Distribute tasks
        state.tasks.forEach(task => {
            if (cols[task.status]) {
                cols[task.status].items.push(task);
            }
        });

        // Populate and update counts
        const isAdmin = state.activeProject && state.activeProject.currentUserRole === 'ADMIN';
        const today = new Date();
        today.setHours(0,0,0,0);

        Object.entries(cols).forEach(([status, col]) => {
            col.count.textContent = col.items.length;

            if (col.items.length === 0) {
                col.cards.innerHTML = `
                    <div style="text-align:center; padding: 24px; color:var(--text-muted); font-size:13px; border:1px dashed var(--border-glass); border-radius: var(--border-radius-md);">
                        No tasks in column
                    </div>
                `;
                return;
            }

            col.items.forEach(task => {
                const card = document.createElement('div');
                card.className = 'task-card';
                card.draggable = true;
                card.ondragstart = (e) => ui.handleDragStart(e, task.id);
                
                const initials = task.assigneeName 
                    ? task.assigneeName.split(' ').map(n => n[0]).join('').substring(0, 2).toUpperCase()
                    : '?';
                
                // Overdue evaluation
                const dueDate = new Date(task.dueDate);
                dueDate.setHours(0,0,0,0);
                const isOverdue = dueDate < today && task.status !== 'DONE';
                const formattedDate = new Date(task.dueDate).toLocaleDateString(undefined, {
                    month: 'short', day: 'numeric'
                });

                // Check access controls
                const canModify = isAdmin || (task.assigneeId === state.user.userId);
                
                let actionControls = '';
                if (isAdmin) {
                    actionControls = `
                        <div class="task-card-actions">
                            <button class="task-action-btn" onclick="tasks.openEditModal(${task.id})" title="Edit Task">
                                <i class="fa-solid fa-pen"></i>
                            </button>
                            <button class="task-action-btn delete" onclick="tasks.deleteTask(${task.id})" title="Delete Task">
                                <i class="fa-solid fa-trash-can"></i>
                            </button>
                        </div>
                    `;
                } else if (canModify) {
                    actionControls = `
                        <div class="task-card-actions">
                            <button class="task-action-btn" onclick="tasks.openEditModal(${task.id})" title="Edit Task">
                                <i class="fa-solid fa-pen"></i>
                            </button>
                        </div>
                    `;
                }

                card.innerHTML = `
                    <div class="task-card-header">
                        <span class="priority-badge ${task.priority.toLowerCase()}">${task.priority}</span>
                        ${actionControls}
                    </div>
                    <div class="task-card-title">${ui.escapeHTML(task.title)}</div>
                    <p class="task-card-desc">${ui.escapeHTML(task.description || 'No description.')}</p>
                    <div class="task-card-footer">
                        <span class="task-card-due ${isOverdue ? 'overdue' : ''}">
                            <i class="fa-regular fa-clock"></i>
                            <span>${formattedDate}${isOverdue ? ' (Overdue)' : ''}</span>
                        </span>
                        <div class="task-card-assignee">
                            <div class="mini-avatar" title="${ui.escapeHTML(task.assigneeName || 'Unassigned')}">${initials}</div>
                        </div>
                    </div>
                `;
                col.cards.appendChild(card);
            });
        });
    },

    async deleteTask(taskId) {
        if (!confirm('Are you sure you want to permanently delete this task?')) return;

        try {
            await apiFetch(`/api/projects/${state.activeProjectId}/tasks/${taskId}`, {
                method: 'DELETE'
            });
            ui.showToast('Task deleted successfully.', 'success');
            this.loadTasks();
        } catch (error) {
            ui.showToast(error.message || 'Failed to delete task.', 'error');
        }
    },

    openCreateModal() {
        const form = document.getElementById('task-form');
        form.reset();
        document.getElementById('task-id').value = '';
        document.getElementById('task-modal-title').textContent = 'Create New Task';
        document.getElementById('task-submit-btn').textContent = 'Create Task';
        
        // Populate Assignees Dropdown
        const select = document.getElementById('task-assignee');
        select.innerHTML = '<option value="">Unassigned</option>';
        state.members.forEach(m => {
            const opt = document.createElement('option');
            opt.value = m.userId;
            opt.textContent = `${m.name} (${m.role})`;
            select.appendChild(opt);
        });

        // Set default date to 3 days from now
        const defaultDate = new Date();
        defaultDate.setDate(defaultDate.getDate() + 3);
        document.getElementById('task-due').value = defaultDate.toISOString().substring(0, 10);

        ui.showModal('task-modal');
    },

    openEditModal(taskId) {
        const task = state.tasks.find(t => t.id === taskId);
        if (!task) return;

        document.getElementById('task-id').value = task.id;
        document.getElementById('task-modal-title').textContent = 'Edit Task Details';
        document.getElementById('task-submit-btn').textContent = 'Save Changes';

        document.getElementById('task-title').value = task.title;
        document.getElementById('task-desc').value = task.description || '';
        document.getElementById('task-due').value = task.dueDate;
        document.getElementById('task-priority').value = task.priority;

        // Populate Assignees Dropdown
        const select = document.getElementById('task-assignee');
        select.innerHTML = '<option value="">Unassigned</option>';
        state.members.forEach(m => {
            const opt = document.createElement('option');
            opt.value = m.userId;
            opt.textContent = `${m.name} (${m.role})`;
            if (m.userId === task.assigneeId) {
                opt.selected = true;
            }
            select.appendChild(opt);
        });

        ui.showModal('task-modal');
    },

    async saveTask() {
        const taskId = document.getElementById('task-id').value;
        const title = document.getElementById('task-title').value;
        const description = document.getElementById('task-desc').value;
        const dueDate = document.getElementById('task-due').value;
        const priority = document.getElementById('task-priority').value;
        const assigneeIdVal = document.getElementById('task-assignee').value;
        const assigneeId = assigneeIdVal ? parseInt(assigneeIdVal) : null;
        
        const payload = {
            title,
            description,
            dueDate,
            priority,
            assigneeId
        };

        const isEdit = !!taskId;
        const url = isEdit 
            ? `/api/projects/${state.activeProjectId}/tasks/${taskId}` 
            : `/api/projects/${state.activeProjectId}/tasks`;
        const method = isEdit ? 'PUT' : 'POST';

        try {
            await apiFetch(url, {
                method,
                body: JSON.stringify(payload)
            });
            
            ui.hideModal('task-modal');
            ui.showToast(isEdit ? 'Task details updated.' : 'Task created successfully.', 'success');
            this.loadTasks();
        } catch (error) {
            ui.showToast(error.message || 'Failed to save task settings.', 'error');
        }
    },

    async updateTaskStatus(taskId, status) {
        try {
            await apiFetch(`/api/projects/${state.activeProjectId}/tasks/${taskId}/status?status=${status}`, {
                method: 'PUT'
            });
            ui.showToast(`Task moved to ${status.replace('_', ' ')}.`, 'success');
            this.loadTasks();
        } catch (error) {
            ui.showToast(error.message || 'Access denied or failed to update task status.', 'error');
            this.loadTasks(); // Reset visual drag
        }
    }
};

/* -----------------------------------------
   6. Dashboard Module (Charts & Metrics)
----------------------------------------- */
const dashboard = {
    async loadDashboard() {
        try {
            const data = await apiFetch(`/api/projects/${state.activeProjectId}/dashboard`);
            this.updateKpis(data);
            this.renderCharts(data);
        } catch (error) {
            ui.showToast('Failed to load dashboard metrics.', 'error');
        }
    },

    updateKpis(data) {
        document.getElementById('stat-total').textContent = data.totalTasks;
        document.getElementById('stat-todo').textContent = data.tasksByStatus['TO_DO'] || 0;
        document.getElementById('stat-progress').textContent = data.tasksByStatus['IN_PROGRESS'] || 0;
        document.getElementById('stat-done').textContent = data.tasksByStatus['DONE'] || 0;
        document.getElementById('stat-overdue').textContent = data.overdueTasks;
    },

    renderCharts(data) {
        const isDark = document.documentElement.getAttribute('data-theme') === 'dark';
        const textColor = isDark ? '#9ca3af' : '#475569';
        const gridColor = isDark ? 'rgba(255,255,255,0.06)' : 'rgba(0,0,0,0.06)';

        // 1. Status Doughnut Chart
        const statusCtx = document.getElementById('statusChart').getContext('2d');
        if (state.charts.status) {
            state.charts.status.destroy();
        }

        const statusLabels = ['To Do', 'In Progress', 'Completed'];
        const statusValues = [
            data.tasksByStatus['TO_DO'] || 0,
            data.tasksByStatus['IN_PROGRESS'] || 0,
            data.tasksByStatus['DONE'] || 0
        ];

        // If no tasks, show dummy gray data so chart doesn't crash or look blank
        const hasTasks = statusValues.some(v => v > 0);
        
        state.charts.status = new Chart(statusCtx, {
            type: 'doughnut',
            data: {
                labels: statusLabels,
                datasets: [{
                    data: hasTasks ? statusValues : [1, 1, 1],
                    backgroundColor: hasTasks 
                        ? ['#f59e0b', '#3b82f6', '#10b981'] 
                        : [gridColor, gridColor, gridColor],
                    borderWidth: 1,
                    borderColor: isDark ? '#111726' : '#ffffff'
                }]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                plugins: {
                    legend: {
                        position: 'bottom',
                        labels: { color: textColor, font: { family: 'Outfit' } }
                    },
                    tooltip: {
                        enabled: hasTasks
                    }
                },
                cutout: '65%'
            }
        });

        // 2. Assignee Bar Chart
        const assigneeCtx = document.getElementById('assigneeChart').getContext('2d');
        if (state.charts.assignee) {
            state.charts.assignee.destroy();
        }

        // Map counts by assignee IDs or emails
        const assignees = Object.keys(data.tasksByAssignee || {});
        const taskCounts = Object.values(data.tasksByAssignee || {});
        
        const hasAssigneeData = assignees.length > 0;

        state.charts.assignee = new Chart(assigneeCtx, {
            type: 'bar',
            data: {
                labels: hasAssigneeData ? assignees : ['No Assignees'],
                datasets: [{
                    label: 'Number of Tasks',
                    data: hasAssigneeData ? taskCounts : [0],
                    backgroundColor: '#3b82f6',
                    borderRadius: 6,
                    maxBarThickness: 32
                }]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                plugins: {
                    legend: { display: false }
                },
                scales: {
                    x: {
                        grid: { display: false },
                        ticks: { color: textColor, font: { family: 'Outfit' } }
                    },
                    y: {
                        grid: { color: gridColor },
                        ticks: { 
                            color: textColor, 
                            font: { family: 'Outfit' },
                            stepSize: 1,
                            precision: 0
                        }
                    }
                }
            }
        });
    }
};

/* -----------------------------------------
   7. UI View controls, Modals & Toast Utility
----------------------------------------- */
const ui = {
    initializeState() {
        if (state.token) {
            // Setup User Side Profile
            document.getElementById('user-display-name').textContent = state.user.name;
            document.getElementById('user-display-email').textContent = state.user.email;
            document.getElementById('user-avatar').textContent = state.user.name
                .split(' ')
                .map(n => n[0])
                .join('')
                .substring(0, 2)
                .toUpperCase();

            document.getElementById('auth-view').style.display = 'none';
            document.getElementById('app-view').style.display = 'flex';
            
            // Set light/dark theme according to preferences
            const savedTheme = localStorage.getItem('theme') || 'dark';
            this.setTheme(savedTheme);

            // Fetch projects list
            projects.loadProjects().then(() => {
                if (state.activeProjectId) {
                    projects.selectProject(state.activeProjectId);
                } else {
                    router.navigateTo('projects');
                }
            });
        } else {
            auth.logout();
        }
    },

    toggleTheme() {
        const activeTheme = document.documentElement.getAttribute('data-theme');
        const nextTheme = activeTheme === 'dark' ? 'light' : 'dark';
        this.setTheme(nextTheme);
    },

    setTheme(theme) {
        document.documentElement.setAttribute('data-theme', theme);
        localStorage.setItem('theme', theme);
        
        // Update Theme Button Icon
        const icon = document.querySelector('.theme-toggle i');
        if (icon) {
            icon.className = theme === 'dark' ? 'fa-solid fa-sun' : 'fa-solid fa-moon';
        }

        // Redraw active charts to match new text/grid colors
        if (state.activeProjectId && state.activeView === 'dashboard') {
            dashboard.loadDashboard();
        }
    },

    showModal(modalId) {
        document.getElementById(modalId).classList.add('active');
    },

    hideModal(modalId) {
        document.getElementById(modalId).classList.remove('active');
        const form = document.querySelector(`#${modalId} form`);
        if (form) form.reset();
    },

    showToast(message, type = 'info') {
        const container = document.getElementById('toast-container');
        const toast = document.createElement('div');
        toast.className = `toast ${type}`;
        
        let iconClass = 'fa-solid fa-circle-info';
        if (type === 'success') iconClass = 'fa-solid fa-circle-check';
        if (type === 'error') iconClass = 'fa-solid fa-triangle-exclamation';

        toast.innerHTML = `
            <i class="${iconClass}"></i>
            <div class="toast-message">${this.escapeHTML(message)}</div>
            <i class="fa-solid fa-xmark toast-close" onclick="this.parentElement.remove()"></i>
        `;

        container.appendChild(toast);
        
        // Slide out and remove after 4 seconds
        setTimeout(() => {
            toast.style.transform = 'translateX(120%)';
            toast.style.opacity = '0';
            setTimeout(() => {
                toast.remove();
            }, 300);
        }, 4000);
    },

    // HTML sanitizer
    escapeHTML(str) {
        if (!str) return '';
        return str.replace(/[&<>'"]/g, 
            tag => ({
                '&': '&amp;',
                '<': '&lt;',
                '>': '&gt;',
                "'": '&#39;',
                '"': '&quot;'
            }[tag] || tag)
        );
    },

    /* Drag & Drop Event Handling */
    draggedTaskId: null,
    
    handleDragStart(e, taskId) {
        this.draggedTaskId = taskId;
        e.dataTransfer.setData('text/plain', taskId);
        e.target.classList.add('dragging');
        
        // Ensure dragging class is cleaned up
        e.target.addEventListener('dragend', (evt) => {
            evt.target.classList.remove('dragging');
            document.querySelectorAll('.kanban-column').forEach(col => {
                col.classList.remove('drag-over');
            });
        }, { once: true });
    },

    allowDrop(e) {
        e.preventDefault();
        const col = e.currentTarget;
        col.classList.add('drag-over');
    },

    dragLeave(e) {
        e.currentTarget.classList.remove('drag-over');
    },

    handleDrop(e, status) {
        e.preventDefault();
        e.currentTarget.classList.remove('drag-over');
        
        const taskId = e.dataTransfer.getData('text/plain') || this.draggedTaskId;
        if (!taskId) return;

        tasks.updateTaskStatus(parseInt(taskId), status);
        this.draggedTaskId = null;
    }
};

// Start application when DOM Content is loaded
window.addEventListener('DOMContentLoaded', () => {
    ui.initializeState();
});
