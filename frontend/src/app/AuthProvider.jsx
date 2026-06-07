import React from 'react';
import { createApiClient } from '../shared/api';

const SESSION_HINT_KEY = 'teacher-statement-ui.has-session';
const hasSessionHint = () => localStorage.getItem(SESSION_HINT_KEY) === '1';
const setSessionHint = () => { try { localStorage.setItem(SESSION_HINT_KEY, '1'); } catch {} };
const clearSessionHint = () => { try { localStorage.removeItem(SESSION_HINT_KEY); } catch {} };

const AuthContext = React.createContext(null);

const MOCK_AUTH = import.meta.env.VITE_MOCK_AUTH === 'true';

const DEFAULT_SESSION = {
  accessToken: 'local-session-token',
  expiresAt: Date.now() + 1000 * 60 * 60 * 24 * 7,
  user: {
    id: 1,
    email: 'teacher@example.edu',
    firstName: 'Иван',
    lastName: 'Петров',
    role: 'TEACHER',
  },
};

function mapAuthResponse(response) {
  return {
    accessToken:  response.accessToken,
    expiresAt:    Date.now() + (response.expiresIn ?? 3_600_000),
    user: {
      id:        response.userId,
      email:     response.email,
      firstName: response.firstName,
      lastName:  response.lastName,
      role:      response.role,
    },
  };
}

export function AuthProvider({ children }) {
  const sessionRef = React.useRef(MOCK_AUTH ? DEFAULT_SESSION : null);
  const [session, setSession]   = React.useState(MOCK_AUTH ? DEFAULT_SESSION : null);
  const [booting, setBooting]   = React.useState(!MOCK_AUTH);
  const [toasts, setToasts]     = React.useState([]);

  const persistSession = React.useCallback((next) => {
    if (!next?.accessToken) return;
    const mapped = ('userId' in next) ? mapAuthResponse(next) : next;
    sessionRef.current = mapped;
    setSessionHint();
    setSession(mapped);
  }, []);

  const clearSession = React.useCallback(() => {
    sessionRef.current = null;
    clearSessionHint();
    setSession(null);
  }, []);

  const api = React.useMemo(() => createApiClient({
    getSession: () => sessionRef.current,
    saveSession: persistSession,
    clearSession,
  }), [persistSession, clearSession]);

  React.useEffect(() => {
    if (MOCK_AUTH) { return; }

    if (!hasSessionHint()) {
      setBooting(false);
      return;
    }

    api.auth.refresh()
      .then(persistSession)
      .catch(() => {
        clearSessionHint();
      })
      .finally(() => setBooting(false));
  }, [api, persistSession]);

  const addToast = React.useCallback((toast) => {
    const id = `${Date.now()}-${Math.random()}`;
    setToasts((items) => [...items, { id, tone: 'info', ...toast }]);
    window.setTimeout(
      () => setToasts((items) => items.filter((item) => item.id !== id)),
      toast.duration || 4500,
    );
  }, []);

  const removeToast = React.useCallback((id) => {
    setToasts((items) => items.filter((item) => item.id !== id));
  }, []);

  const login = React.useCallback(async (payload) => {
    if (MOCK_AUTH) {
      const next = {
        ...DEFAULT_SESSION,
        user: { ...DEFAULT_SESSION.user, email: payload?.email || DEFAULT_SESSION.user.email },
      };
      persistSession(next);
      return next;
    }
    const response = await api.auth.login(payload);
    persistSession(response);
    return response;
  }, [api, persistSession]);

  const register = React.useCallback(async (payload) => {
    if (MOCK_AUTH) {
      const next = {
        ...DEFAULT_SESSION,
        user: {
          ...DEFAULT_SESSION.user,
          email:     payload?.email     || DEFAULT_SESSION.user.email,
          firstName: payload?.firstName || DEFAULT_SESSION.user.firstName,
          lastName:  payload?.lastName  || DEFAULT_SESSION.user.lastName,
        },
      };
      persistSession(next);
      return next;
    }
    const response = await api.auth.register(payload);
    persistSession(response);
    return response;
  }, [api, persistSession]);

  const logout = React.useCallback(async () => {
    if (!MOCK_AUTH) {
      try {
        await api.auth.logout();
      } catch {
      }
    }
    clearSession();
    addToast({ tone: 'success', title: 'Вы вышли из приложения' });
  }, [api, addToast, clearSession]);

  const value = React.useMemo(() => ({
    api,
    booting,
    session,
    user: session?.user || null,
    isAuthenticated: Boolean(session?.accessToken),
    login,
    register,
    logout,
    addToast,
    removeToast,
    toasts,
  }), [api, booting, session, login, register, logout, addToast, removeToast, toasts]);

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const context = React.useContext(AuthContext);
  if (!context) throw new Error('useAuth must be used within AuthProvider');
  return context;
}
