/* InternConnect Frontend Configuration */
window.INTERNCONNECT_CONFIG = {
  API_BASE: (function () {
    const meta = document.querySelector('meta[name="ic-api-base"]');
    if (meta && meta.content) return meta.content.replace(/\/+$/, '');
    if (window.location.protocol === 'file:') return 'http://localhost:8080/api/v1';
    // Plain static servers (VS Code Live Server, python http.server) can't proxy, so call the API port directly.
    if (window.location.port === '5500' || window.location.port === '8000') {
      return window.location.protocol + '//' + (window.location.hostname || 'localhost') + ':8080/api/v1';
    }
    // Default: same origin. frontend/dev-server.mjs (or Nginx in production) proxies /api to Spring Boot.
    return window.location.origin + '/api/v1';
  })(),
  SUPPORTED_LANGUAGES: [
    { code: 'en', label: 'English', otpRequired: false },
    { code: 'es', label: 'Español', otpRequired: false },
    { code: 'hi', label: 'हिन्दी', otpRequired: false },
    { code: 'pt', label: 'Português', otpRequired: false },
    { code: 'zh', label: '中文', otpRequired: false },
    { code: 'fr', label: 'Français (OTP)', otpRequired: true }
  ],
  APP_NAME: 'InternConnect'
};
