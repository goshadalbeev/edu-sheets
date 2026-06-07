import { AUTH_BASE_URL, CORE_BASE_URL } from './constants';

function joinUrl(baseUrl, path) {
  return `${baseUrl.replace(/\/$/, '')}/${String(path).replace(/^\//, '')}`;
}

function isEmptyBody(body) {
  return body === undefined || body === null;
}

async function parseResponse(response) {
  const text = await response.text();
  if (!text) return null;
  try {
    return JSON.parse(text);
  } catch {
    return text;
  }
}

function userFriendlyMessage(error) {
  const code = error?.code || error?.error;
  const message = error?.message || '';
  const known = {
    VALIDATION_FAILED: 'Проверьте заполнение формы.',
    VALIDATION_ERROR: 'Проверьте email, пароль и обязательные поля.',
    BAD_REQUEST: 'Запрос отклонён. Проверьте введённые данные.',
    NOT_FOUND: 'Запись не найдена или уже удалена.',
    CONFLICT: 'Операцию нельзя выполнить из-за связей с другими данными.',
    TEMPLATE_NOT_PUBLISHED: 'Для генерации нужна опубликованная версия шаблона.',
    TEMPLATE_INVALID: 'Шаблон содержит ошибки. Проверьте отчёт валидации.',
    OFFERING_EMPTY: 'У дисциплины нет групп или активных студентов.',
    EXPORT_ALREADY_RUNNING: 'Экспорт этой ведомости уже выполняется.',
    GOOGLE_ACCOUNT_NOT_CONNECTED: 'Подключите аккаунт Google в настройках профиля.',
    INTERNAL_ERROR: 'На сервере произошла ошибка.',
  };
  if (known[code]) return known[code];
  if (/credentials|password|unauthorized|bad/i.test(message)) return 'Не удалось войти. Проверьте email и пароль.';
  if (/cors/i.test(message)) return 'Браузер заблокировал запрос CORS. Нужна настройка backend или proxy.';
  return message || 'Не удалось выполнить запрос.';
}

export class ApiError extends Error {
  constructor({ service, method, url, status, body }) {
    super(userFriendlyMessage(body));
    this.name = 'ApiError';
    this.service = service;
    this.method = method;
    this.url = url;
    this.status = status;
    this.code = body?.code || body?.error || null;
    this.backendMessage = body?.message || null;
    this.violations = Array.isArray(body?.violations) ? body.violations : [];
    this.timestamp = body?.timestamp || null;
    this.raw = body;
  }
}

function buildQuery(params = {}) {
  const qs = new URLSearchParams();
  for (const [k, v] of Object.entries(params)) {
    if (v !== null && v !== undefined && v !== '') {
      qs.set(k, String(v));
    }
  }
  const str = qs.toString();
  return str ? `?${str}` : '';
}

export function createApiClient({ getSession, saveSession, clearSession }) {
  async function upload(service, path, formData) {
    const baseUrl = service === 'auth' ? AUTH_BASE_URL : CORE_BASE_URL;
    const url = joinUrl(baseUrl, path);
    const session = getSession();
    const headers = { Accept: 'application/json' };
    if (session?.accessToken) headers.Authorization = `Bearer ${session.accessToken}`;
    let response;
    try {
      response = await fetch(url, { method: 'POST', headers, body: formData, credentials: 'include' });
    } catch (networkError) {
      throw new ApiError({ service, method: 'POST', url, status: 0, body: { error: 'NETWORK_ERROR', message: networkError.message } });
    }
    const parsed = await parseResponse(response);
    if (response.ok) return parsed;
    throw new ApiError({ service, method: 'POST', url, status: response.status, body: parsed });
  }

  async function request(service, path, { method = 'GET', body, authorized = true, retry = true } = {}) {
    const baseUrl = service === 'auth' ? AUTH_BASE_URL : CORE_BASE_URL;
    const url = joinUrl(baseUrl, path);
    const session = getSession();
    const headers = { Accept: 'application/json' };
    if (!isEmptyBody(body)) headers['Content-Type'] = 'application/json';
    if (authorized && session?.accessToken) headers.Authorization = `Bearer ${session.accessToken}`;
    if (authorized && session?.user?.email) headers['X-User-Email'] = session.user.email;

    let response;
    try {
      response = await fetch(url, {
        method,
        headers,
        body: isEmptyBody(body) ? undefined : JSON.stringify(body),
        credentials: 'include',
      });
    } catch (networkError) {
      throw new ApiError({ service, method, url, status: 0, body: { error: 'NETWORK_ERROR', message: networkError.message } });
    }

    const parsed = await parseResponse(response);
    if (response.ok) return parsed;

    if (response.status === 401 && retry && session) {
      try {
        const refreshed = await request('auth', '/refresh', {
          method: 'POST',
          authorized: false,
          retry: false,
        });
        saveSession(refreshed);
        return request(service, path, { method, body, authorized, retry: false });
      } catch (refreshError) {
        clearSession();
        throw refreshError;
      }
    }

    throw new ApiError({ service, method, url, status: response.status, body: parsed });
  }

  return {
    auth: {
      login: (payload) => request('auth', '/login', { method: 'POST', body: payload, authorized: false, retry: false }),
      register: (payload) => request('auth', '/register', { method: 'POST', body: payload, authorized: false, retry: false }),
      me: () => request('auth', '/me'),
      refresh: () => request('auth', '/refresh', { method: 'POST', authorized: false, retry: false }),
      logout: () => request('auth', '/logout', { method: 'POST', authorized: false, retry: false }),
      google: {
        getUrl: () => request('auth', '/google/url'),
        getStatus: () => request('auth', '/google/status'),
        disconnect: () => request('auth', '/google/connect', { method: 'DELETE' }),
      },
    },
    core: {
      teachers: {
        list: () => request('core', '/teachers'),
        get: (id) => request('core', `/teachers/${id}`),
        create: (payload) => request('core', '/teachers', { method: 'POST', body: payload }),
        update: (id, payload) => request('core', `/teachers/${id}`, { method: 'PUT', body: payload }),
        remove: (id) => request('core', `/teachers/${id}`, { method: 'DELETE' }),
      },
      students: {
        list: () => request('core', '/students'),

        listPaged: (params = {}) => request('core', `/students/paged${buildQuery(params)}`),

        stats: () => request('core', '/students/stats'),

        get: (id) => request('core', `/students/${id}`),
        create: (payload) => request('core', '/students', { method: 'POST', body: payload }),
        update: (id, payload) => request('core', `/students/${id}`, { method: 'PUT', body: payload }),

        setStatus: (id, active) => request('core', `/students/${id}/status`, { method: 'PATCH', body: { active } }),


        bulk: (operation, ids) => request('core', '/students:bulk', { method: 'POST', body: { operation, ids } }),

        remove: (id) => request('core', `/students/${id}`, { method: 'DELETE' }),

        importExcel: (file) => {
          const fd = new FormData();
          fd.append('file', file);
          return upload('core', '/students/import', fd);
        },
      },
      groups: {
        list: () => request('core', '/groups'),

        listPaged: (params = {}) => request('core', `/groups/paged${buildQuery(params)}`),

        stats: () => request('core', '/groups/stats'),

        get: (id) => request('core', `/groups/${id}`),
        create: (payload) => request('core', '/groups', { method: 'POST', body: payload }),
        update: (id, payload) => request('core', `/groups/${id}`, { method: 'PUT', body: payload }),

        batchMembers: (id, payload) => request('core', `/groups/${id}/students:batch`, { method: 'POST', body: payload }),

        listMembers: (id, params = {}) => request('core', `/groups/${id}/members${buildQuery(params)}`),

        remove: (id) => request('core', `/groups/${id}`, { method: 'DELETE' }),
      },
      offerings: {
        list: () => request('core', '/offerings'),
        get: (id) => request('core', `/offerings/${id}`),
        create: (payload) => request('core', '/offerings', { method: 'POST', body: payload }),
        update: (id, payload) => request('core', `/offerings/${id}`, { method: 'PUT', body: payload }),
        attachGroup: (id, groupId) => request('core', `/offerings/${id}/groups`, { method: 'POST', body: { groupId: Number(groupId) } }),
        detachGroup: (id, groupId) => request('core', `/offerings/${id}/groups/${groupId}`, { method: 'DELETE' }),
        remove: (id) => request('core', `/offerings/${id}`, { method: 'DELETE' }),
      },
      templates: {
        list: () => request('core', '/templates'),
        get: (id) => request('core', `/templates/${id}`),
        create: (payload) => request('core', '/templates', { method: 'POST', body: payload }),
        update: (id, payload) => request('core', `/templates/${id}`, { method: 'PUT', body: payload }),
        remove: (id) => request('core', `/templates/${id}`, { method: 'DELETE' }),
        forceDelete: (id) => request('core', `/templates/${id}?force=true`, { method: 'DELETE' }),
        restore: (id) => request('core', `/templates/${id}/restore`, { method: 'POST' }),
        clone: (id, payload) => request('core', `/templates/${id}/clone`, { method: 'POST', body: payload }),
        versions: (templateId) => request('core', `/templates/${templateId}/versions`),
        createVersion: (templateId, payload) => request('core', `/templates/${templateId}/versions`, { method: 'POST', body: payload }),
        createFrom: (templateId, sourceVersionId, payload) =>
          request('core', `/templates/${templateId}/versions/from/${sourceVersionId}`, { method: 'POST', body: payload }),
      },
      templateVersions: {
        listAll: () => request('core', '/template-versions'),
        get: (id) => request('core', `/template-versions/${id}`),
        validate: (id) => request('core', `/template-versions/${id}/validate`, { method: 'POST' }),
        publish: (id) => request('core', `/template-versions/${id}/publish`, { method: 'POST' }),
        updatePublishedContent: (id, payload) => request('core', `/template-versions/${id}/published-content`, { method: 'PATCH', body: payload }),
        archive: (id) => request('core', `/template-versions/${id}`, { method: 'DELETE' }),
        addSheet: (id, payload) => request('core', `/template-versions/${id}/sheets`, { method: 'POST', body: payload }),
        updateSheet: (id, sheetId, payload) => request('core', `/template-versions/${id}/sheets/${sheetId}`, { method: 'PUT', body: payload }),
        removeSheet: (id, sheetId) => request('core', `/template-versions/${id}/sheets/${sheetId}`, { method: 'DELETE' }),
        addColumn: (id, sheetId, payload) => request('core', `/template-versions/${id}/sheets/${sheetId}/columns`, { method: 'POST', body: payload }),
        updateColumn: (id, sheetId, columnId, payload) => request('core', `/template-versions/${id}/sheets/${sheetId}/columns/${columnId}`, { method: 'PUT', body: payload }),
        removeColumn: (id, sheetId, columnId) => request('core', `/template-versions/${id}/sheets/${sheetId}/columns/${columnId}`, { method: 'DELETE' }),
        addColumnGroup: (id, sheetId, payload) => request('core', `/template-versions/${id}/sheets/${sheetId}/groups`, { method: 'POST', body: payload }),
        updateColumnGroup: (id, sheetId, groupId, payload) => request('core', `/template-versions/${id}/sheets/${sheetId}/groups/${groupId}`, { method: 'PUT', body: payload }),
        deleteColumnGroup: (id, sheetId, groupId) => request('core', `/template-versions/${id}/sheets/${sheetId}/groups/${groupId}`, { method: 'DELETE' }),
        addFormula: (id, payload) => request('core', `/template-versions/${id}/formulas`, { method: 'POST', body: payload }),
        removeFormula: (id, formulaId) => request('core', `/template-versions/${id}/formulas/${formulaId}`, { method: 'DELETE' }),
        setValidation: (id, sheetId, columnId, payload) => request('core', `/template-versions/${id}/sheets/${sheetId}/columns/${columnId}/validation`, { method: 'PUT', body: payload }),
        removeValidation: (id, sheetId, columnId) => request('core', `/template-versions/${id}/sheets/${sheetId}/columns/${columnId}/validation`, { method: 'DELETE' }),
        addFormatting: (id, sheetId, columnId, payload) => request('core', `/template-versions/${id}/sheets/${sheetId}/columns/${columnId}/formatting`, { method: 'POST', body: payload }),
        removeFormatting: (id, sheetId, columnId, ruleId) => request('core', `/template-versions/${id}/sheets/${sheetId}/columns/${columnId}/formatting/${ruleId}`, { method: 'DELETE' }),
        addConditionalFormatting: (id, sheetId, columnId, payload) => request('core', `/template-versions/${id}/sheets/${sheetId}/columns/${columnId}/conditional-formatting`, { method: 'POST', body: payload }),
        removeConditionalFormatting: (id, sheetId, columnId, ruleId) => request('core', `/template-versions/${id}/sheets/${sheetId}/columns/${columnId}/conditional-formatting/${ruleId}`, { method: 'DELETE' }),
      },
      statements: {
        list: () => request('core', '/statements'),
        get: (id) => request('core', `/statements/${id}`),
        generate: (payload) => request('core', '/statements/generate', { method: 'POST', body: payload }),
        structure: (id) => request('core', `/statements/${id}/structure`),
        cells: (id) => request('core', `/statements/${id}/cells`),
        renderPlan: (id) => request('core', `/statements/${id}/render-plan`),
        remove: (id) => request('core', `/statements/${id}`, { method: 'DELETE' }),
        syncBack: (id, payload) => request('core', `/statements/${id}/sync-back`, { method: 'POST', body: payload }),
        export: (id, payload) => request('core', `/statements/${id}/export`, { method: 'POST', body: payload }),
        exports: (id) => request('core', `/statements/${id}/exports`),
        syncFromGoogle: (id) => request('core', `/statements/${id}/sync-from-google`, { method: 'POST' }),
      },
      exportJobs: {
        list: () => request('core', '/export-jobs'),
        get: (id) => request('core', `/export-jobs/${id}`),
      },
    },
  };
}
