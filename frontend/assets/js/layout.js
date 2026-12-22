/* InternConnect Shared Layout, Modals, Toasts, Escaping & Language Switcher */
window.IC_UI = (function () {
  function rootPrefix() {
    return window.location.pathname.includes('/pages/') ? '../' : '';
  }

  function escapeHtml(str) {
    return String(str ?? '')
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#39;');
  }

  function initials(name) {
    return String(name || 'IC')
      .trim()
      .split(/\s+/)
      .slice(0, 2)
      .map((p) => p[0] ? p[0].toUpperCase() : '')
      .join('') || 'IC';
  }

  function formatStipend(amount, type) {
    if (type === 'UNPAID' || amount === 0) return 'Unpaid';
    if (amount === null || amount === undefined) return 'Competitive';
    const num = Number(amount);
    if (Number.isNaN(num)) return escapeHtml(amount);
    return `₹${num.toLocaleString('en-IN')}/mo`;
  }

  function formatDate(dateStr) {
    if (!dateStr) return 'Flexible';
    const d = new Date(dateStr);
    if (Number.isNaN(d.getTime())) return escapeHtml(dateStr);
    return d.toLocaleDateString('en-IN', { day: 'numeric', month: 'short', year: 'numeric' });
  }

  function statusBadgeClass(status) {
    const s = String(status || '').toUpperCase();
    if (['SELECTED', 'ACTIVE', 'APPROVED', 'VERIFIED', 'SUCCESS', 'CAPTURED', 'PUBLISHED'].includes(s)) return 'badge-green';
    if (['SHORTLISTED', 'INTERVIEW', 'UNDER_REVIEW', 'APPLIED', 'TRIAL'].includes(s)) return 'badge-blue';
    if (['PENDING', 'PENDING_APPROVAL', 'DRAFT'].includes(s)) return 'badge-amber';
    if (['REJECTED', 'FAILED', 'SUSPENDED', 'WITHDRAWN', 'EXPIRED', 'FLAGGED'].includes(s)) return 'badge-red';
    return 'badge-neutral';
  }

  function prettyEnum(val) {
    return String(val || '').replace(/_/g, ' ').toLowerCase().replace(/\b\w/g, (c) => c.toUpperCase());
  }

  function ensureToastContainer() {
    let c = document.getElementById('ic-toast-container');
    if (!c) {
      c = document.createElement('div');
      c.id = 'ic-toast-container';
      c.className = 'toast-container';
      c.setAttribute('aria-live', 'polite');
      document.body.appendChild(c);
    }
    return c;
  }

  function toast(message, type = 'info') {
    const container = ensureToastContainer();
    const el = document.createElement('div');
    el.className = `toast toast-${type}`;
    el.innerHTML = `<span style="flex:1">${escapeHtml(message)}</span><button type="button" style="background:none;border:0;color:#9ca3af;padding:0" aria-label="Close">${IC_ICONS.svg('x', 15)}</button>`;
    el.querySelector('button').addEventListener('click', () => el.remove());
    container.appendChild(el);
    setTimeout(() => el.remove(), 4800);
  }

  function openModal({ title, bodyHtml, footerHtml = '', size = '', onClose }) {
    const backdrop = document.createElement('div');
    backdrop.className = 'modal-backdrop';
    backdrop.setAttribute('role', 'dialog');
    backdrop.setAttribute('aria-modal', 'true');
    backdrop.innerHTML = `
      <div class="modal-panel ${size === 'lg' ? 'modal-lg' : ''}">
        <div class="modal-header">
          <h3>${escapeHtml(title)}</h3>
          <button type="button" class="nav-icon-btn" data-close aria-label="Close modal">${IC_ICONS.svg('x', 18)}</button>
        </div>
        <div class="modal-body">${bodyHtml}</div>
        ${footerHtml ? `<div class="modal-footer">${footerHtml}</div>` : ''}
      </div>
    `;
    const close = () => {
      backdrop.remove();
      document.removeEventListener('keydown', onKey);
      if (onClose) onClose();
    };
    const onKey = (e) => {
      if (e.key === 'Escape') close();
    };
    backdrop.querySelector('[data-close]').addEventListener('click', close);
    backdrop.addEventListener('click', (e) => {
      if (e.target === backdrop) close();
    });
    document.addEventListener('keydown', onKey);
    document.body.appendChild(backdrop);
    return { el: backdrop, close };
  }

  function showFrenchOtpModal(selectEl, prevLang) {
    if (!IC_API.isAuthenticated()) {
      selectEl.value = prevLang;
      toast('Please sign in first to verify email OTP and switch to French.', 'warning');
      return;
    }
    const modal = openModal({
      title: IC_I18N.t('msg.frenchOtpTitle'),
      bodyHtml: `
        <p class="text-sm text-secondary mb-3">${escapeHtml(IC_I18N.t('msg.frenchOtpDesc'))}</p>
        <div id="fr-otp-msg"></div>
        <div class="flex gap-2 mb-3">
          <button type="button" class="btn btn-outline btn-sm" id="fr-send-otp-btn">Send Email OTP</button>
        </div>
        <div class="form-group">
          <label class="form-label" for="fr-otp-input">6-digit OTP</label>
          <input id="fr-otp-input" class="form-control" maxlength="6" placeholder="Enter OTP code" autocomplete="one-time-code" />
        </div>
      `,
      footerHtml: `
        <button type="button" class="btn btn-secondary btn-sm" id="fr-otp-cancel">${escapeHtml(IC_I18N.t('action.cancel'))}</button>
        <button type="button" class="btn btn-primary btn-sm" id="fr-otp-verify">${escapeHtml(IC_I18N.t('action.verifyOtp'))}</button>
      `,
      onClose: () => {
        if (IC_I18N.getLang() !== 'fr') selectEl.value = prevLang;
      }
    });
    const msg = modal.el.querySelector('#fr-otp-msg');
    modal.el.querySelector('#fr-otp-cancel').addEventListener('click', modal.close);
    modal.el.querySelector('#fr-send-otp-btn').addEventListener('click', async () => {
      try {
        await IC_API.post('/language/french/request-otp', {});
        msg.innerHTML = `<div class="alert alert-success mb-3">OTP sent to your registered email address.</div>`;
      } catch (err) {
        msg.innerHTML = `<div class="alert alert-danger mb-3">${escapeHtml(err.message)}</div>`;
      }
    });
    modal.el.querySelector('#fr-otp-verify').addEventListener('click', async () => {
      const code = modal.el.querySelector('#fr-otp-input').value.trim();
      if (!/^\d{6}$/.test(code)) {
        msg.innerHTML = `<div class="alert alert-warning mb-3">Enter a valid 6-digit OTP.</div>`;
        return;
      }
      try {
        await IC_API.post('/language/french/verify-otp', { otp: code });
        IC_I18N.setLang('fr');
        selectEl.value = 'fr';
        toast('Language switched to French.', 'success');
        modal.close();
      } catch (err) {
        msg.innerHTML = `<div class="alert alert-danger mb-3">${escapeHtml(err.message)}</div>`;
      }
    });
  }

  function renderInternshipCard(item, { savedIds = new Set(), compact = false } = {}) {
    const p = rootPrefix();
    const isSaved = savedIds.has(item.id) || item.saved;
    const detailUrl = `${p}pages/internship-detail.html?id=${encodeURIComponent(item.id)}`;
    const modeLabel = prettyEnum(item.workMode || 'ON_SITE');
    const typeLabel = prettyEnum(item.employmentType || 'FULL_TIME');
    const skills = Array.isArray(item.skills) ? item.skills.slice(0, compact ? 3 : 5) : [];

    return `
      <article class="internship-card" data-internship-id="${escapeHtml(item.id)}">
        <div class="ic-card-top">
          <div style="min-width:0">
            <h3 class="ic-card-title"><a href="${detailUrl}">${escapeHtml(item.title)}</a></h3>
            <div class="ic-card-company">
              <span>${escapeHtml(item.companyName || 'Company')}</span>
              ${item.companyVerified ? `<span class="badge badge-green">Verified</span>` : ''}
            </div>
          </div>
          <div class="company-logo-box" aria-hidden="true">
            ${item.companyLogoUrl ? `<img src="${escapeHtml(item.companyLogoUrl)}" alt="" />` : escapeHtml(initials(item.companyName))}
          </div>
        </div>
        <div class="ic-card-meta">
          <span class="ic-meta-item">${IC_ICONS.svg(item.workMode === 'REMOTE' ? 'home' : 'mapPin', 14)} ${escapeHtml(item.workMode === 'REMOTE' ? 'Work from home' : (item.location || 'India'))}</span>
          <span class="ic-meta-item">${IC_ICONS.svg('rupee', 14)} ${escapeHtml(formatStipend(item.stipendAmount, item.stipendType))}</span>
          <span class="ic-meta-item">${IC_ICONS.svg('clock', 14)} ${escapeHtml(item.durationMonths ? `${item.durationMonths} mo` : (item.durationLabel || 'Flexible'))}</span>
          ${!compact && item.startDate ? `<span class="ic-meta-item">${IC_ICONS.svg('calendar', 14)} Starts ${escapeHtml(formatDate(item.startDate))}</span>` : ''}
        </div>
        <div class="ic-card-tags">
          <span class="badge badge-blue">${escapeHtml(modeLabel)}</span>
          <span class="badge badge-neutral">${escapeHtml(typeLabel)}</span>
          ${item.category ? `<span class="badge badge-neutral">${escapeHtml(item.category)}</span>` : ''}
          ${skills.map((s) => `<span class="badge badge-neutral">${escapeHtml(s)}</span>`).join('')}
        </div>
        <div class="ic-card-footer">
          <span class="text-xs text-muted">${item.applicationDeadline ? `Apply by ${escapeHtml(formatDate(item.applicationDeadline))}` : (item.postedAgo || '')}</span>
          <div class="flex items-center gap-2">
            <button type="button" class="btn btn-ghost btn-sm" data-save-btn="${escapeHtml(item.id)}" aria-label="Save internship">
              ${IC_ICONS.svg(isSaved ? 'bookmarkFilled' : 'bookmark', 14)}
              <span>${escapeHtml(isSaved ? IC_I18N.t('action.saved') : IC_I18N.t('action.save'))}</span>
            </button>
            <a href="${detailUrl}" class="btn btn-outline btn-sm">${escapeHtml(IC_I18N.t('action.viewDetails'))}</a>
          </div>
        </div>
      </article>
    `;
  }

  function renderHeader(activeKey = '') {
    const p = rootPrefix();
    const user = IC_API.getUser();
    const lang = IC_I18N.getLang();
    const dashUrl = user
      ? (user.role === 'ADMIN' ? `${p}pages/admin.html` : user.role === 'RECRUITER' ? `${p}pages/recruiter-dashboard.html` : `${p}pages/student-dashboard.html`)
      : `${p}pages/auth.html`;

    const navItems = [
      { key: 'internships', label: IC_I18N.t('nav.internships'), href: `${p}pages/internships.html?type=INTERNSHIP` },
      { key: 'jobs', label: IC_I18N.t('nav.jobs'), href: `${p}pages/internships.html?type=JOB` },
      { key: 'public-space', label: IC_I18N.t('nav.publicSpace'), href: `${p}pages/public-space.html` },
      { key: 'resume', label: IC_I18N.t('nav.resumeBuilder'), href: `${p}pages/resume-builder.html` },
      { key: 'plans', label: IC_I18N.t('nav.plans'), href: `${p}pages/subscriptions.html` }
    ];

    const langOptions = window.INTERNCONNECT_CONFIG.SUPPORTED_LANGUAGES
      .map((l) => `<option value="${l.code}" ${l.code === lang ? 'selected' : ''}>${escapeHtml(l.label)}</option>`)
      .join('');

    const header = document.createElement('header');
    header.className = 'site-header';
    header.innerHTML = `
      <div class="container nav-inner">
        <a href="${p}index.html" class="brand" aria-label="InternConnect home">
          ${IC_ICONS.svg('brandMark', 30, 'brand-mark')}
          <span class="brand-name">Intern<span>Connect</span></span>
        </a>
        <nav aria-label="Main navigation">
          <ul class="nav-links">
            ${navItems.map((n) => `<li><a class="nav-link ${activeKey === n.key ? 'active' : ''}" href="${n.href}">${escapeHtml(n.label)}</a></li>`).join('')}
          </ul>
        </nav>
        <div class="nav-actions">
          <label class="sr-only" for="ic-lang-select">Language</label>
          <select id="ic-lang-select" class="lang-select" aria-label="Select language">${langOptions}</select>
          ${user ? `
            <a href="${p}pages/notifications.html" class="nav-icon-btn" aria-label="Notifications" title="Notifications">
              ${IC_ICONS.svg('bell', 18)}
              <span class="notif-dot hidden" id="ic-notif-badge">0</span>
            </a>
            <div class="nav-dropdown" id="ic-user-dropdown">
              <button type="button" class="btn btn-secondary btn-sm" id="ic-user-menu-btn" aria-haspopup="true" aria-expanded="false">
                <span class="avatar" style="width:22px;height:22px;font-size:10px">${escapeHtml(initials(user.fullName || user.email))}</span>
                <span>${escapeHtml((user.fullName || user.email).split(' ')[0])}</span>
                ${IC_ICONS.svg('chevronDown', 14)}
              </button>
              <div class="nav-dropdown-menu" role="menu">
                <a class="dropdown-item" href="${dashUrl}">${IC_ICONS.svg('briefcase', 15)} ${escapeHtml(IC_I18N.t('nav.dashboard'))}</a>
                <a class="dropdown-item" href="${p}pages/security.html">${IC_ICONS.svg('shield', 15)} ${escapeHtml(IC_I18N.t('nav.security'))}</a>
                <a class="dropdown-item" href="${p}pages/subscriptions.html">${IC_ICONS.svg('creditCard', 15)} ${escapeHtml(IC_I18N.t('nav.plans'))}</a>
                ${user.role === 'ADMIN' ? `<a class="dropdown-item" href="${p}pages/admin.html">${IC_ICONS.svg('barChart', 15)} ${escapeHtml(IC_I18N.t('nav.admin'))}</a>` : ''}
                <div class="dropdown-divider"></div>
                <button type="button" class="dropdown-item" id="ic-logout-btn">${IC_ICONS.svg('logOut', 15)} ${escapeHtml(IC_I18N.t('nav.logout'))}</button>
              </div>
            </div>
          ` : `
            <div class="desktop-auth-actions flex items-center gap-2">
              <a href="${p}pages/auth.html?mode=login" class="btn btn-outline btn-sm" data-i18n="nav.login">${escapeHtml(IC_I18N.t('nav.login'))}</a>
              <a href="${p}pages/auth.html?mode=register" class="btn btn-primary btn-sm" data-i18n="nav.register">${escapeHtml(IC_I18N.t('nav.register'))}</a>
            </div>
          `}
          <button type="button" class="mobile-menu-btn" id="ic-mobile-menu-btn" aria-label="Open menu">${IC_ICONS.svg('menu', 20)}</button>
        </div>
      </div>
    `;

    const existing = document.getElementById('ic-header');
    if (existing) existing.replaceWith(header);
    else document.body.prepend(header);

    // Mobile Drawer
    const backdrop = document.createElement('div');
    backdrop.className = 'mobile-drawer-backdrop';
    const drawer = document.createElement('aside');
    drawer.className = 'mobile-drawer';
    drawer.setAttribute('aria-label', 'Mobile navigation');
    drawer.innerHTML = `
      <div class="mobile-drawer-header">
        <span class="brand-name">Intern<span>Connect</span></span>
        <button type="button" class="nav-icon-btn" id="ic-drawer-close" aria-label="Close menu">${IC_ICONS.svg('x', 18)}</button>
      </div>
      ${navItems.map((n) => `<a class="nav-link ${activeKey === n.key ? 'active' : ''}" href="${n.href}">${escapeHtml(n.label)}</a>`).join('')}
      <div class="dropdown-divider"></div>
      ${user
        ? `<a class="nav-link" href="${dashUrl}">${escapeHtml(IC_I18N.t('nav.dashboard'))}</a>
           <a class="nav-link" href="${p}pages/notifications.html">${escapeHtml(IC_I18N.t('nav.notifications'))}</a>
           <a class="nav-link" href="${p}pages/security.html">${escapeHtml(IC_I18N.t('nav.security'))}</a>
           <button type="button" class="btn btn-secondary btn-sm mt-2" id="ic-mobile-logout">${escapeHtml(IC_I18N.t('nav.logout'))}</button>`
        : `<a class="btn btn-outline w-full" href="${p}pages/auth.html?mode=login">${escapeHtml(IC_I18N.t('nav.login'))}</a>
           <a class="btn btn-primary w-full" href="${p}pages/auth.html?mode=register">${escapeHtml(IC_I18N.t('nav.register'))}</a>`}
    `;
    document.body.appendChild(backdrop);
    document.body.appendChild(drawer);

    const closeDrawer = () => {
      backdrop.classList.remove('open');
      drawer.classList.remove('open');
    };
    header.querySelector('#ic-mobile-menu-btn').addEventListener('click', () => {
      backdrop.classList.add('open');
      drawer.classList.add('open');
    });
    drawer.querySelector('#ic-drawer-close').addEventListener('click', closeDrawer);
    backdrop.addEventListener('click', closeDrawer);

    // Language switch
    const langSelect = header.querySelector('#ic-lang-select');
    let currentLang = lang;
    langSelect.addEventListener('change', async () => {
      const next = langSelect.value;
      if (next === 'fr') {
        showFrenchOtpModal(langSelect, currentLang);
        return;
      }
      IC_I18N.setLang(next);
      currentLang = next;
      if (IC_API.isAuthenticated()) {
        try {
          await IC_API.put('/language/preference', { language: next });
        } catch (err) {
          toast(`Saved locally; server sync pending: ${err.message}`, 'warning');
        }
      }
    });

    // User dropdown
    const dd = header.querySelector('#ic-user-dropdown');
    if (dd) {
      const btn = dd.querySelector('#ic-user-menu-btn');
      btn.addEventListener('click', (e) => {
        e.stopPropagation();
        const open = dd.classList.toggle('open');
        btn.setAttribute('aria-expanded', String(open));
      });
      document.addEventListener('click', () => {
        dd.classList.remove('open');
        btn.setAttribute('aria-expanded', 'false');
      });
    }

    // Logout
    const doLogout = async () => {
      try {
        await IC_API.post('/auth/logout', {});
      } catch (_) {}
      IC_API.clearAuth();
      window.location.href = `${p}index.html`;
    };
    header.querySelector('#ic-logout-btn')?.addEventListener('click', doLogout);
    drawer.querySelector('#ic-mobile-logout')?.addEventListener('click', doLogout);

    // Unread notifications badge
    if (user) {
      IC_API.get('/notifications/unread-count')
        .then((res) => {
          const count = typeof res === 'number' ? res : (res && res.count) || 0;
          const badge = header.querySelector('#ic-notif-badge');
          if (badge && count > 0) {
            badge.textContent = count > 99 ? '99+' : String(count);
            badge.classList.remove('hidden');
          }
        })
        .catch(() => {});
    }
  }

  function showOfflineBanner(message) {
    if (document.getElementById('ic-offline-banner')) return;
    const header = document.querySelector('.site-header');
    if (!header) return;
    const banner = document.createElement('div');
    banner.id = 'ic-offline-banner';
    banner.className = 'api-banner';
    banner.innerHTML = `
      <div class="container">
        <span class="flex items-center gap-2">${IC_ICONS.svg('alertCircle', 14)} <span>${escapeHtml(message || IC_I18N.t('msg.apiOffline'))}</span></span>
        <span class="text-xs font-medium">API: <code>${escapeHtml(IC_API.BASE)}</code></span>
      </div>
    `;
    header.insertAdjacentElement('afterend', banner);
  }

  function renderFooter() {
    const p = rootPrefix();
    const footer = document.createElement('footer');
    footer.className = 'site-footer';
    footer.innerHTML = `
      <div class="container">
        <div class="footer-grid">
          <div>
            <a href="${p}index.html" class="brand">
              ${IC_ICONS.svg('brandMark', 28, 'brand-mark')}
              <span class="brand-name" style="color:#ffffff">Intern<span>Connect</span></span>
            </a>
            <p class="footer-brand-desc">An internship marketplace and student career platform connecting learners with verified hiring teams.</p>
          </div>
          <div class="footer-col">
            <h4>Internships</h4>
            <ul>
              <li><a href="${p}pages/internships.html?workMode=REMOTE">Work from home</a></li>
              <li><a href="${p}pages/internships.html?category=Web%20Development">Web Development</a></li>
              <li><a href="${p}pages/internships.html?category=Data%20Science">Data Science</a></li>
              <li><a href="${p}pages/internships.html?employmentType=PART_TIME">Part-time</a></li>
            </ul>
          </div>
          <div class="footer-col">
            <h4>For Students</h4>
            <ul>
              <li><a href="${p}pages/student-dashboard.html">Student Dashboard</a></li>
              <li><a href="${p}pages/resume-builder.html">Resume Builder</a></li>
              <li><a href="${p}pages/public-space.html">Public Space</a></li>
              <li><a href="${p}pages/subscriptions.html">Plans &amp; Billing</a></li>
            </ul>
          </div>
          <div class="footer-col">
            <h4>For Recruiters</h4>
            <ul>
              <li><a href="${p}pages/auth.html?mode=register&role=RECRUITER">Post an Internship</a></li>
              <li><a href="${p}pages/recruiter-dashboard.html">Recruiter Dashboard</a></li>
              <li><a href="${p}pages/internships.html?type=JOB">Fresher Jobs</a></li>
            </ul>
          </div>
          <div class="footer-col">
            <h4>Platform</h4>
            <ul>
              <li><a href="${p}pages/security.html">Account Security</a></li>
              <li><a href="${p}pages/notifications.html">Notifications</a></li>
              <li><a href="${p}pages/admin.html">Admin Console</a></li>
            </ul>
          </div>
        </div>
        <div class="footer-bottom">
          <span>&copy; ${new Date().getFullYear()} InternConnect. Original platform branding &amp; design system.</span>
          <span>6 Languages &middot; Server-verified payments &middot; IST security window</span>
        </div>
      </div>
    `;
    const existing = document.getElementById('ic-footer');
    if (existing) existing.replaceWith(footer);
    else document.body.appendChild(footer);
  }

  function bindSaveButtons(root = document) {
    root.querySelectorAll('[data-save-btn]').forEach((btn) => {
      if (btn.dataset.bound) return;
      btn.dataset.bound = '1';
      btn.addEventListener('click', async () => {
        if (!IC_API.isAuthenticated()) {
          toast('Sign in as a student to save internships.', 'info');
          window.location.href = `${rootPrefix()}pages/auth.html?mode=login&next=${encodeURIComponent(window.location.href)}`;
          return;
        }
        const id = btn.getAttribute('data-save-btn');
        const label = btn.querySelector('span');
        const isCurrentlySaved = label && label.textContent === IC_I18N.t('action.saved');
        try {
          if (isCurrentlySaved) {
            await IC_API.del(`/saved-internships/${encodeURIComponent(id)}`);
            btn.innerHTML = `${IC_ICONS.svg('bookmark', 14)}<span>${escapeHtml(IC_I18N.t('action.save'))}</span>`;
            toast('Removed from saved internships.', 'info');
          } else {
            await IC_API.post(`/saved-internships/${encodeURIComponent(id)}`, {});
            btn.innerHTML = `${IC_ICONS.svg('bookmarkFilled', 14)}<span>${escapeHtml(IC_I18N.t('action.saved'))}</span>`;
            toast('Saved to your dashboard.', 'success');
          }
        } catch (err) {
          toast(err.message, 'error');
        }
      });
    });
  }

  function init(activeKey = '') {
    document.documentElement.lang = IC_I18N.getLang();
    renderHeader(activeKey);
    renderFooter();
    IC_I18N.applyTranslations();
  }

  return {
    init,
    escapeHtml,
    initials,
    formatStipend,
    formatDate,
    statusBadgeClass,
    prettyEnum,
    toast,
    openModal,
    showOfflineBanner,
    renderInternshipCard,
    bindSaveButtons,
    rootPrefix
  };
})();
