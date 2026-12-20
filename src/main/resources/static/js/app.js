/**
 * TodoList 网页脚本
 * 负责：注册/登录/退出、个人信息展示与修改、修改密码、Todo 增删改查。
 * 登录凭据：登录成功后把 JWT accessToken 保存在 localStorage，
 * 后续请求通过 Authorization: Bearer <token> 携带；收到 401 时清除登录态并回到登录页。
 */

// localStorage 键名：Token 与本地估算的过期时间戳（毫秒）
const TOKEN_STORAGE_KEY = 'backend2.accessToken';
const EXPIRES_STORAGE_KEY = 'backend2.accessTokenExpiresAt';

// 页面级内存状态：与 localStorage 中的登录态保持同步
const state = {
    token: localStorage.getItem(TOKEN_STORAGE_KEY) || '',
    expiresAt: Number(localStorage.getItem(EXPIRES_STORAGE_KEY) || 0),
    currentUser: null,
    todos: [],
    editingTodoId: null,
    detailTodoId: null
};

/** 统一的接口错误对象 */
class ApiError extends Error {
    constructor(status, code, message, details) {
        super(message);
        this.name = 'ApiError';
        this.status = status;
        this.code = code;
        this.details = details || [];
    }
}

const $ = (id) => document.getElementById(id);

/** 判断是否为未认证错误（由 handleSessionExpired 统一处理，调用方无需重复提示） */
function isUnauthorized(err) {
    return err instanceof ApiError && err.status === 401;
}

/** 显示表单/区域消息 */
function setMessage(element, kind, text) {
    if (!element) {
        return;
    }
    element.className = text ? `message is-${kind}` : 'message';
    element.textContent = text || '';
}

/** 全局轻提示 */
let toastTimer = null;
function showToast(text, kind = 'success') {
    const toast = $('toast');
    if (!toast) {
        return;
    }
    toast.textContent = text;
    toast.className = `toast is-${kind}`;
    toast.hidden = false;
    if (toastTimer) {
        clearTimeout(toastTimer);
    }
    toastTimer = setTimeout(() => {
        toast.hidden = true;
    }, 3200);
}

/** 把后端统一错误结构转成可展示的中文/英文提示 */
function formatErrorMessage(err) {
    if (!(err instanceof ApiError)) {
        return err && err.message ? err.message : '操作失败，请稍后重试';
    }
    const lines = [`${err.message}（${err.code}）`];
    if (err.details.length > 0) {
        err.details.forEach((item) => {
            lines.push(`${item.field}: ${item.message}`);
        });
    }
    return lines.join('；');
}

/** 统一请求封装：JSON、Bearer Token、401 失效处理、错误响应解析 */
async function apiRequest(path, { method = 'GET', body, auth = true } = {}) {
    const headers = { Accept: 'application/json' };
    if (body !== undefined) {
        headers['Content-Type'] = 'application/json';
    }
    if (auth && state.token) {
        headers.Authorization = `Bearer ${state.token}`;
    }

    let response;
    try {
        response = await fetch(path, {
            method,
            headers,
            body: body === undefined ? undefined : JSON.stringify(body)
        });
    } catch (networkError) {
        throw new ApiError(0, 'NETWORK_ERROR', '无法连接服务器，请确认后端已启动');
    }

    if (response.status === 204) {
        return null;
    }

    const rawText = await response.text();
    let data = null;
    if (rawText) {
        try {
            data = JSON.parse(rawText);
        } catch (parseError) {
            data = null;
        }
    }

    if (!response.ok) {
        if (response.status === 401 && auth) {
            handleSessionExpired();
        }
        const code = data && data.code ? data.code : `HTTP_${response.status}`;
        const message = data && data.message ? data.message : `请求失败（状态码 ${response.status}）`;
        const details = data && Array.isArray(data.details) ? data.details : [];
        throw new ApiError(response.status, code, message, details);
    }
    return data;
}

/** 登录态过期或接口返回 401：清空本地 Token 并回到登录界面 */
function handleSessionExpired() {
    const hadSession = Boolean(state.token);
    clearSession();
    showAuthView();
    if (hadSession) {
        setMessage($('loginMessage'), 'error', '登录已失效或已退出，请重新登录');
    }
}

/** 登录成功：保存 Token 与过期时间到内存和 localStorage（刷新页面后仍可恢复登录态） */
function saveSession(loginData) {
    state.token = loginData.accessToken;
    const seconds = Number(loginData.expiresIn) || 0;
    state.expiresAt = Date.now() + seconds * 1000;
    localStorage.setItem(TOKEN_STORAGE_KEY, state.token);
    localStorage.setItem(EXPIRES_STORAGE_KEY, String(state.expiresAt));
    state.currentUser = loginData.user || null;
}

/** 清除登录态：内存状态 + localStorage 一起清，避免残留凭据 */
function clearSession() {
    state.token = '';
    state.expiresAt = 0;
    state.currentUser = null;
    state.todos = [];
    state.editingTodoId = null;
    state.detailTodoId = null;
    localStorage.removeItem(TOKEN_STORAGE_KEY);
    localStorage.removeItem(EXPIRES_STORAGE_KEY);
}

/** 本地过期判断（仅用于页面初始化体验，最终以后端 401 为准） */
function isSessionExpired() {
    return state.expiresAt > 0 && Date.now() >= state.expiresAt;
}

/** 把后端 ISO 时间字符串格式化为中文本地时间；空值/非法值降级显示 */
function formatTime(value) {
    if (!value) {
        return '-';
    }
    const date = new Date(value);
    if (Number.isNaN(date.getTime())) {
        return String(value);
    }
    return date.toLocaleString('zh-CN', { hour12: false });
}

/* ========== 视图切换 ========== */

/** 清空已登录区域的 DOM，避免退出、登录失效或切换账号后残留上一位用户的数据 */
function resetAppDom() {
    closeEditDialog();
    closeTodoDetail();
    $('todoList').innerHTML = '';
    $('todoDetailBody').innerHTML = '';
    $('todoCount').textContent = '共 0 条';
    $('todoEmpty').hidden = true;
    ['profileUsername', 'profileEmail', 'profileNickname', 'profileStatus',
        'profileCreatedAt', 'profileUpdatedAt'].forEach((id) => {
        $(id).textContent = '-';
    });
    $('currentUserLabel').textContent = '';
    $('profileForm').reset();
    $('passwordForm').reset();
    $('todoCreateForm').reset();
    $('editForm').reset();
    setMessage($('profileMessage'), '', '');
    setMessage($('passwordMessage'), '', '');
    setMessage($('todoMessage'), '', '');
    setMessage($('editMessage'), '', '');
}

/** 切到未登录视图，并清空已登录区域的所有 DOM（防上一位用户数据残留） */
function showAuthView() {
    $('authSection').hidden = false;
    $('appSection').hidden = true;
    $('logoutBtn').hidden = true;
    $('currentUserLabel').hidden = true;
    resetAppDom();
}

/** 切到已登录视图：隐藏登录/注册，显示资料、密码与 Todo 区域 */
function showAppView() {
    $('authSection').hidden = true;
    $('appSection').hidden = false;
    $('logoutBtn').hidden = false;
    $('currentUserLabel').hidden = false;
    renderCurrentUserLabel();
}

/** 登录/注册页签切换，同时清空两边的提示消息 */
function switchAuthTab(mode) {
    const isLogin = mode === 'login';
    $('loginForm').hidden = !isLogin;
    $('registerForm').hidden = isLogin;
    $('tabLogin').classList.toggle('is-active', isLogin);
    $('tabRegister').classList.toggle('is-active', !isLogin);
    $('tabLogin').setAttribute('aria-selected', String(isLogin));
    $('tabRegister').setAttribute('aria-selected', String(!isLogin));
    setMessage($('loginMessage'), '', '');
    setMessage($('registerMessage'), '', '');
}

/* ========== 用户资料 ========== */

/** 顶栏用户名徽章：优先显示昵称，附带 @username */
function renderCurrentUserLabel() {
    const label = $('currentUserLabel');
    if (!state.currentUser) {
        label.textContent = '已登录';
        return;
    }
    const name = state.currentUser.nickname || state.currentUser.username;
    label.textContent = `${name}（@${state.currentUser.username}）`;
}

/** 渲染资料卡片，并把当前值回填到“修改基本信息”表单 */
function renderProfile() {
    const user = state.currentUser;
    if (!user) {
        return;
    }
    $('profileUsername').textContent = user.username || '-';
    $('profileEmail').textContent = user.email || '-';
    $('profileNickname').textContent = user.nickname || '（未设置）';
    $('profileStatus').textContent = user.status || '-';
    $('profileCreatedAt').textContent = formatTime(user.createdAt);
    $('profileUpdatedAt').textContent = formatTime(user.updatedAt);
    $('profileEmailInput').value = user.email || '';
    $('profileNicknameInput').value = user.nickname || '';
    renderCurrentUserLabel();
}

/** 拉取当前用户资料（GET /api/users/me）并渲染 */
async function loadProfile() {
    const user = await apiRequest('/api/users/me');
    state.currentUser = user;
    renderProfile();
}

/* ========== Todo 列表 ========== */

/** 向详情列表追加一行；用 textContent 赋值，天然避免 XSS */
function appendDetailRow(dl, label, value) {
    const row = document.createElement('div');
    const dt = document.createElement('dt');
    dt.textContent = label;
    const dd = document.createElement('dd');
    dd.textContent = value;
    row.append(dt, dd);
    dl.append(row);
}

/** 渲染单条 Todo 的详情面板 */
function renderTodoDetail(todo) {
    const body = $('todoDetailBody');
    body.innerHTML = '';
    appendDetailRow(body, 'ID', String(todo.id));
    appendDetailRow(body, '标题', todo.title);
    appendDetailRow(body, '内容', todo.content ? todo.content : '（无内容）');
    appendDetailRow(body, '完成状态', todo.completed ? '已完成' : '未完成');
    appendDetailRow(body, '创建时间', formatTime(todo.createdAt));
    appendDetailRow(body, '更新时间', formatTime(todo.updatedAt));
    $('todoDetail').hidden = false;
}

/** 关闭详情面板并清除“正在查看哪条”的记录 */
function closeTodoDetail() {
    const detail = $('todoDetail');
    if (detail) {
        detail.hidden = true;
    }
    state.detailTodoId = null;
}

/**
 * 构造单条 Todo 的 DOM 节点。
 * 全部用 createElement + textContent，不拼 innerHTML，防止标题/内容中的脚本被执行；
 * 操作按钮带 data-action，由列表容器统一做事件委托。
 */
function createTodoItem(todo) {
    const item = document.createElement('article');
    item.className = `todo-item${todo.completed ? ' is-completed' : ''}`;
    item.dataset.id = String(todo.id);

    const top = document.createElement('div');
    top.className = 'todo-item-top';

    const title = document.createElement('h3');
    title.className = 'todo-title';
    title.textContent = todo.title;

    const badge = document.createElement('span');
    badge.className = `status-badge ${todo.completed ? 'is-done' : 'is-open'}`;
    badge.textContent = todo.completed ? '已完成' : '未完成';

    top.append(title, badge);

    const content = document.createElement('p');
    content.className = 'todo-content';
    content.textContent = todo.content ? todo.content : '（无内容）';

    const meta = document.createElement('div');
    meta.className = 'todo-meta';
    const idSpan = document.createElement('span');
    idSpan.textContent = `ID：${todo.id}`;
    const createdSpan = document.createElement('span');
    createdSpan.textContent = `创建：${formatTime(todo.createdAt)}`;
    const updatedSpan = document.createElement('span');
    updatedSpan.textContent = `更新：${formatTime(todo.updatedAt)}`;
    meta.append(idSpan, createdSpan, updatedSpan);

    const actions = document.createElement('div');
    actions.className = 'todo-actions';
    const buttonDefs = [
        { action: 'detail', text: '查看详情', className: 'btn btn-small btn-ghost' },
        { action: 'toggle', text: todo.completed ? '标记未完成' : '标记完成', className: 'btn btn-small btn-ghost' },
        { action: 'edit', text: '编辑', className: 'btn btn-small btn-ghost' },
        { action: 'delete', text: '删除', className: 'btn btn-small btn-danger' }
    ];
    buttonDefs.forEach((def) => {
        const button = document.createElement('button');
        button.type = 'button';
        button.className = def.className;
        button.dataset.action = def.action;
        button.textContent = def.text;
        actions.append(button);
    });

    item.append(top, content, meta, actions);
    return item;
}

/** 重绘整个列表；若正在查看的 Todo 已不在列表中，顺手关闭详情 */
function renderTodos() {
    const list = $('todoList');
    list.innerHTML = '';
    $('todoCount').textContent = `共 ${state.todos.length} 条`;
    $('todoEmpty').hidden = state.todos.length > 0;
    state.todos.forEach((todo) => {
        list.append(createTodoItem(todo));
    });
    if (state.detailTodoId !== null && !state.todos.some((t) => t.id === state.detailTodoId)) {
        closeTodoDetail();
    }
}

/** 拉取当前用户的 Todo 列表（GET /api/todos）并重绘 */
async function loadTodos() {
    const todos = await apiRequest('/api/todos');
    state.todos = Array.isArray(todos) ? todos : [];
    renderTodos();
}

/* ========== Todo 操作 ========== */

/** 查看详情：404 说明该条已被删除，静默刷新列表保持页面一致 */
async function openTodoDetail(todoId) {
    try {
        const todo = await apiRequest(`/api/todos/${todoId}`);
        state.detailTodoId = todo.id;
        renderTodoDetail(todo);
    } catch (err) {
        if (isUnauthorized(err)) {
            return;
        }
        setMessage($('todoMessage'), 'error', formatErrorMessage(err));
        if (err instanceof ApiError && err.status === 404) {
            await refreshTodosQuietly();
        }
    }
}

/** 打开编辑弹窗：用内存中的当前值回填表单；showModal 不可用时降级为 open 属性 */
function openEditDialog(todoId) {
    const todo = state.todos.find((item) => item.id === todoId);
    if (!todo) {
        return;
    }
    state.editingTodoId = todoId;
    $('editTitle').value = todo.title;
    $('editContent').value = todo.content || '';
    $('editCompleted').checked = Boolean(todo.completed);
    setMessage($('editMessage'), '', '');
    const dialog = $('editDialog');
    if (typeof dialog.showModal === 'function') {
        dialog.showModal();
    } else {
        dialog.setAttribute('open', '');
    }
}

/** 关闭编辑弹窗并清除 editingTodoId（退出/401 清理时也会调用） */
function closeEditDialog() {
    const dialog = $('editDialog');
    if (dialog.open) {
        dialog.close();
    } else {
        dialog.removeAttribute('open');
    }
    state.editingTodoId = null;
}

/** 切换完成状态：PATCH 只提交 completed 一个字段（部分更新语义） */
async function toggleTodo(todoId) {
    const todo = state.todos.find((item) => item.id === todoId);
    if (!todo) {
        return;
    }
    try {
        await apiRequest(`/api/todos/${todoId}`, {
            method: 'PATCH',
            body: { completed: !todo.completed }
        });
        showToast(todo.completed ? '已标记为未完成' : '已标记为完成');
        await loadTodos();
    } catch (err) {
        if (isUnauthorized(err)) {
            return;
        }
        setMessage($('todoMessage'), 'error', formatErrorMessage(err));
        if (err instanceof ApiError && err.status === 404) {
            await refreshTodosQuietly();
        }
    }
}

/** 删除 Todo：先 confirm 二次确认，成功后刷新列表并关闭对应详情 */
async function deleteTodo(todoId) {
    const todo = state.todos.find((item) => item.id === todoId);
    if (!todo) {
        return;
    }
    if (!window.confirm(`确定删除待办「${todo.title}」吗？`)) {
        return;
    }
    try {
        await apiRequest(`/api/todos/${todoId}`, { method: 'DELETE' });
        if (state.detailTodoId === todoId) {
            closeTodoDetail();
        }
        setMessage($('todoMessage'), 'success', `已删除待办：${todo.title}`);
        await loadTodos();
    } catch (err) {
        if (isUnauthorized(err)) {
            return;
        }
        setMessage($('todoMessage'), 'error', formatErrorMessage(err));
        if (err instanceof ApiError && err.status === 404) {
            await refreshTodosQuietly();
        }
    }
}

/** 静默刷新列表：用于 404 后的自愈，失败也不重复弹错误（401 由统一逻辑处理） */
async function refreshTodosQuietly() {
    try {
        await loadTodos();
    } catch (err) {
        if (!isUnauthorized(err)) {
            setMessage($('todoMessage'), 'error', formatErrorMessage(err));
        }
    }
}

/* ========== 事件绑定 ========== */

/** 防止表单重复提交：提交进行中忽略再次触发并禁用提交按钮 */
function bindFormSubmit(formId, handler) {
    const form = $(formId);
    form.addEventListener('submit', async (event) => {
        event.preventDefault();
        if (form.dataset.submitting === 'true') {
            return;
        }
        form.dataset.submitting = 'true';
        const submitButtons = Array.from(form.querySelectorAll('button[type="submit"]'));
        submitButtons.forEach((button) => {
            button.disabled = true;
        });
        try {
            await handler(event, form);
        } finally {
            form.dataset.submitting = 'false';
            submitButtons.forEach((button) => {
                button.disabled = false;
            });
        }
    });
}

/** 集中绑定所有交互事件；表单统一走 bindFormSubmit 获得防重复提交能力 */
function bindEvents() {
    // 登录 / 注册切换
    $('tabLogin').addEventListener('click', () => switchAuthTab('login'));
    $('tabRegister').addEventListener('click', () => switchAuthTab('register'));

    // 登录
    bindFormSubmit('loginForm', async (event, form) => {
        setMessage($('loginMessage'), '', '');
        const username = $('loginUsername').value.trim();
        const password = $('loginPassword').value;
        try {
            const loginData = await apiRequest('/api/auth/login', {
                method: 'POST',
                body: { username, password },
                auth: false
            });
            saveSession(loginData);
            form.reset();
            setMessage($('profileMessage'), '', '');
            setMessage($('passwordMessage'), '', '');
            setMessage($('todoMessage'), '', '');
            showAppView();
            renderProfile();
            showToast('登录成功');
            try {
                await loadTodos();
            } catch (err) {
                if (!isUnauthorized(err)) {
                    setMessage($('todoMessage'), 'error', formatErrorMessage(err));
                }
            }
        } catch (err) {
            setMessage($('loginMessage'), 'error', formatErrorMessage(err));
        }
    });

    // 注册
    bindFormSubmit('registerForm', async (event, form) => {
        setMessage($('registerMessage'), '', '');
        const username = $('regUsername').value.trim();
        const email = $('regEmail').value.trim();
        const password = $('regPassword').value;
        const nicknameValue = $('regNickname').value.trim();
        try {
            await apiRequest('/api/auth/register', {
                method: 'POST',
                body: {
                    username,
                    email,
                    password,
                    nickname: nicknameValue ? nicknameValue : null
                },
                auth: false
            });
            form.reset();
            switchAuthTab('login');
            $('loginUsername').value = username;
            $('loginPassword').focus();
            setMessage($('loginMessage'), 'success', '注册成功，请使用新账号登录');
        } catch (err) {
            setMessage($('registerMessage'), 'error', formatErrorMessage(err));
        }
    });

    // 退出登录
    $('logoutBtn').addEventListener('click', async () => {
        try {
            await apiRequest('/api/auth/logout', { method: 'POST' });
        } catch (err) {
            // 即使退出接口调用失败，也清除本地登录态
        } finally {
            clearSession();
            showAuthView();
            switchAuthTab('login');
            setMessage($('loginMessage'), 'success', '已退出登录');
        }
    });

    // 刷新个人资料
    $('refreshProfileBtn').addEventListener('click', async () => {
        setMessage($('profileMessage'), '', '');
        try {
            await loadProfile();
            showToast('资料已刷新');
        } catch (err) {
            if (isUnauthorized(err)) {
                return;
            }
            setMessage($('profileMessage'), 'error', formatErrorMessage(err));
        }
    });

    // 修改基本信息
    bindFormSubmit('profileForm', async () => {
        setMessage($('profileMessage'), '', '');
        const email = $('profileEmailInput').value.trim();
        const nickname = $('profileNicknameInput').value.trim();
        if (!email && !nickname) {
            setMessage($('profileMessage'), 'error', '邮箱和昵称至少填写一项');
            return;
        }
        const payload = {};
        if (email) {
            payload.email = email;
        }
        // 昵称允许清空：始终提交当前输入值
        payload.nickname = nickname;
        try {
            const updated = await apiRequest('/api/users/me', { method: 'PATCH', body: payload });
            state.currentUser = updated;
            renderProfile();
            setMessage($('profileMessage'), 'success', '资料已更新');
            showToast('资料已更新');
        } catch (err) {
            if (isUnauthorized(err)) {
                return;
            }
            setMessage($('profileMessage'), 'error', formatErrorMessage(err));
        }
    });

    // 修改密码
    bindFormSubmit('passwordForm', async (event, form) => {
        setMessage($('passwordMessage'), '', '');
        const currentPassword = $('currentPassword').value;
        const newPassword = $('newPassword').value;
        try {
            await apiRequest('/api/users/me/password', {
                method: 'PUT',
                body: { currentPassword, newPassword }
            });
            form.reset();
            setMessage($('passwordMessage'), 'success', '密码修改成功，旧密码已失效，下次登录请使用新密码');
            showToast('密码修改成功');
        } catch (err) {
            if (isUnauthorized(err)) {
                return;
            }
            setMessage($('passwordMessage'), 'error', formatErrorMessage(err));
        }
    });

    // 创建 Todo
    bindFormSubmit('todoCreateForm', async (event, form) => {
        setMessage($('todoMessage'), '', '');
        const title = $('todoTitle').value;
        const contentValue = $('todoContent').value;
        try {
            await apiRequest('/api/todos', {
                method: 'POST',
                body: { title, content: contentValue ? contentValue : null }
            });
            form.reset();
            setMessage($('todoMessage'), 'success', '创建待办成功');
            showToast('创建待办成功');
            await loadTodos();
        } catch (err) {
            if (isUnauthorized(err)) {
                return;
            }
            setMessage($('todoMessage'), 'error', formatErrorMessage(err));
        }
    });

    // 刷新 Todo 列表
    $('refreshTodosBtn').addEventListener('click', async () => {
        setMessage($('todoMessage'), '', '');
        try {
            await loadTodos();
            showToast('列表已刷新');
        } catch (err) {
            if (isUnauthorized(err)) {
                return;
            }
            setMessage($('todoMessage'), 'error', formatErrorMessage(err));
        }
    });

    // Todo 列表操作按钮（事件委托）
    $('todoList').addEventListener('click', (event) => {
        const button = event.target.closest('button[data-action]');
        if (!button) {
            return;
        }
        const item = button.closest('.todo-item');
        if (!item) {
            return;
        }
        const todoId = Number(item.dataset.id);
        const action = button.dataset.action;
        if (action === 'detail') {
            openTodoDetail(todoId);
        } else if (action === 'toggle') {
            toggleTodo(todoId);
        } else if (action === 'edit') {
            openEditDialog(todoId);
        } else if (action === 'delete') {
            deleteTodo(todoId);
        }
    });

    // 关闭详情
    $('closeDetailBtn').addEventListener('click', closeTodoDetail);

    // 编辑待办
    bindFormSubmit('editForm', async () => {
        if (state.editingTodoId === null) {
            return;
        }
        setMessage($('editMessage'), '', '');
        try {
            await apiRequest(`/api/todos/${state.editingTodoId}`, {
                method: 'PATCH',
                body: {
                    title: $('editTitle').value,
                    content: $('editContent').value,
                    completed: $('editCompleted').checked
                }
            });
            const editedId = state.editingTodoId;
            closeEditDialog();
            if (state.detailTodoId === editedId) {
                await openTodoDetail(editedId);
            }
            setMessage($('todoMessage'), 'success', '待办已更新');
            showToast('待办已更新');
            await loadTodos();
        } catch (err) {
            if (isUnauthorized(err)) {
                return;
            }
            setMessage($('editMessage'), 'error', formatErrorMessage(err));
        }
    });

    $('editCancelBtn').addEventListener('click', closeEditDialog);
}

/* ========== 初始化 ========== */

/** 页面刷新后恢复登录态：拉资料与列表；401 由 apiRequest 统一跳回登录页 */
async function initializeSession() {
    try {
        await loadProfile();
        await loadTodos();
    } catch (err) {
        if (isUnauthorized(err)) {
            return;
        }
        setMessage($('todoMessage'), 'error', formatErrorMessage(err));
    }
}

// 入口：有未过期 Token 则直接进入应用，否则展示登录页
document.addEventListener('DOMContentLoaded', () => {
    bindEvents();
    if (state.token && !isSessionExpired()) {
        showAppView();
        initializeSession();
        return;
    }
    if (state.token && isSessionExpired()) {
        clearSession();
        showAuthView();
        setMessage($('loginMessage'), 'info', '登录已过期，请重新登录');
        return;
    }
    showAuthView();
});
