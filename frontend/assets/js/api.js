/* InternConnect REST API Client with JWT Refresh & Honest Error Handling */
window.IC_API = (function () {
  const BASE = window.INTERNCONNECT_CONFIG.API_BASE;
  const TOKEN_KEY = 'ic_access_token';
  const REFRESH_KEY = 'ic_refresh_token';
  const USER_KEY = 'ic_user';
  let backendReachable = null;

  function getAccessToken() {
    return sessionStorage.getItem(TOKEN_KEY) || '';
  }

  function getRefreshToken() {
    return sessionStorage.getItem(REFRESH_KEY) || '';
  }

  function getUser() {
    try {
      const raw = sessionStorage.getItem(USER_KEY);
      return raw ? JSON.parse(raw) : null;
    } catch (_) {
      return null;
    }
  }

  function setAuth(payload) {
    if (payload.accessToken) sessionStorage.setItem(TOKEN_KEY, payload.accessToken);
    if (payload.refreshToken) sessionStorage.setItem(REFRESH_KEY, payload.refreshToken);
    if (payload.user) {
      sessionStorage.setItem(USER_KEY, JSON.stringify(payload.user));
      if (payload.user.preferredLanguage && payload.user.preferredLanguage !== 'fr') {
        localStorage.setItem('ic_lang', payload.user.preferredLanguage);
      } else if (payload.user.preferredLanguage === 'fr' && payload.user.frenchVerified) {
        localStorage.setItem('ic_lang', 'fr');
      }
    }
  }

  function clearAuth() {
    sessionStorage.removeItem(TOKEN_KEY);
    sessionStorage.removeItem(REFRESH_KEY);
    sessionStorage.removeItem(USER_KEY);
  }

  async function tryRefresh() {
    const refreshToken = getRefreshToken();
    if (!refreshToken) return false;
    try {
      const res = await fetch(`${BASE}/auth/refresh`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ refreshToken })
      });
      if (!res.ok) return false;
      const body = await res.json();
      if (body && body.data && body.data.accessToken) {
        setAuth(body.data);
        return true;
      }
      return false;
    } catch (_) {
      return false;
    }
  }

  async function request(path, options = {}, retryOn401 = true) {
    const headers = Object.assign({}, options.headers || {});
    const isFormData = options.body instanceof FormData;
    if (!isFormData && options.body && !headers['Content-Type']) {
      headers['Content-Type'] = 'application/json';
    }
    const token = getAccessToken();
    if (token) {
      headers['Authorization'] = `Bearer ${token}`;
    }

    const fetchOpts = {
      method: options.method || 'GET',
      headers,
      body: isFormData || !options.body ? options.body : JSON.stringify(options.body),
      credentials: 'include'
    };

    let res;
    try {
      res = await fetch(`${BASE}${path}`, fetchOpts);
      backendReachable = true;
    } catch (networkErr) {
      backendReachable = false;
      const err = new Error(window.IC_I18N.t('msg.apiOffline'));
      err.code = 'NETWORK_ERROR';
      err.status = 0;
      throw err;
    }

    if (res.status === 401 && retryOn401 && path !== '/auth/login' && path !== '/auth/refresh') {
      const refreshed = await tryRefresh();
      if (refreshed) {
        return request(path, options, false);
      }
      clearAuth();
    }

    if (options.responseType === 'blob') {
      if (!res.ok) {
        let msg = `Request failed (${res.status})`;
        try {
          const json = await res.json();
          msg = json.message || msg;
        } catch (_) {}
        const err = new Error(msg);
        err.status = res.status;
        throw err;
      }
      return res.blob();
    }

    let json = null;
    const contentType = res.headers.get('content-type') || '';
    if (contentType.includes('application/json')) {
      json = await res.json();
    }

    if (!res.ok) {
      const err = new Error((json && json.message) || `Request failed (${res.status})`);
      err.status = res.status;
      err.code = json && json.errorCode;
      err.fieldErrors = json && json.fieldErrors;
      err.data = json && json.data;
      throw err;
    }

    return json ? (json.data !== undefined ? json.data : json) : null;
  }

  function qs(params) {
    const sp = new URLSearchParams();
    Object.entries(params || {}).forEach(([k, v]) => {
      if (v !== undefined && v !== null && v !== '') sp.append(k, v);
    });
    const str = sp.toString();
    return str ? `?${str}` : '';
  }

  return {
    BASE,
    get: (p, params) => request(`${p}${qs(params)}`),
    post: (p, body) => request(p, { method: 'POST', body }),
    put: (p, body) => request(p, { method: 'PUT', body }),
    patch: (p, body) => request(p, { method: 'PATCH', body }),
    del: (p) => request(p, { method: 'DELETE' }),
    upload: (p, formData) => request(p, { method: 'POST', body: formData }),
    downloadBlob: (p, body) => request(p, { method: body ? 'POST' : 'GET', body, responseType: 'blob' }),
    setAuth,
    clearAuth,
    getUser,
    getAccessToken,
    isAuthenticated: () => !!getAccessToken() && !!getUser(),
    isBackendReachable: () => backendReachable
  };
})();
