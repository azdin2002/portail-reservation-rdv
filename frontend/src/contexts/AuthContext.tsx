import React, {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
} from 'react';
import {
  adminLogin,
  adminLogout,
  getAdminMe,
  isApiError,
  subscribeUnauthorized,
} from '../services/api';
import { LoginRequest, LoginResponse } from '../types/api';

export type AuthStatus = 'loading' | 'authenticated' | 'unauthenticated' | 'error';

export interface AuthContextValue {
  status: AuthStatus;
  user: LoginResponse | null;
  authError: string | null;
  sessionNotice: string | null;
  refreshAuth: () => Promise<void>;
  login: (payload: LoginRequest) => Promise<LoginResponse>;
  logout: () => Promise<void>;
  clearSessionNotice: () => void;
}

const AuthContext = createContext<AuthContextValue | undefined>(undefined);

export const AuthProvider: React.FC<{ children: React.ReactNode }> = ({
  children,
}) => {
  const [status, setStatus] = useState<AuthStatus>('loading');
  const [user, setUser] = useState<LoginResponse | null>(null);
  const [authError, setAuthError] = useState<string | null>(null);
  const [sessionNotice, setSessionNotice] = useState<string | null>(null);

  const mountedRef = useRef(true);
  const requestIdRef = useRef(0);

  useEffect(() => {
    mountedRef.current = true;
    return () => {
      mountedRef.current = false;
    };
  }, []);

  const refreshAuth = useCallback(async () => {
    const reqId = ++requestIdRef.current;
    setStatus('loading');
    setAuthError(null);

    try {
      const me = await getAdminMe();
      if (!mountedRef.current || reqId !== requestIdRef.current) {
        return;
      }
      setUser(me);
      setStatus('authenticated');
      setAuthError(null);
    } catch (err) {
      if (!mountedRef.current || reqId !== requestIdRef.current) {
        return;
      }
      if (isApiError(err) && err.status === 401) {
        setUser(null);
        setStatus('unauthenticated');
        setAuthError(null);
        return;
      }
      setUser(null);
      setStatus('error');
      setAuthError(
        isApiError(err)
          ? err.userMessage
          : 'Impossible de vérifier la session administrateur.'
      );
    }
  }, []);

  useEffect(() => {
    void refreshAuth();
  }, [refreshAuth]);

  useEffect(() => {
    return subscribeUnauthorized(() => {
      if (!mountedRef.current) {
        return;
      }
      requestIdRef.current += 1;
      setUser(null);
      setStatus('unauthenticated');
      setAuthError(null);
      setSessionNotice('Votre session a expiré. Veuillez vous reconnecter.');
    });
  }, []);

  const login = useCallback(async (payload: LoginRequest) => {
    const loggedIn = await adminLogin(payload);
    requestIdRef.current += 1;
    if (mountedRef.current) {
      setUser(loggedIn);
      setStatus('authenticated');
      setAuthError(null);
      setSessionNotice(null);
    }
    return loggedIn;
  }, []);

  const logout = useCallback(async () => {
    try {
      await adminLogout();
    } catch (err) {
      if (!isApiError(err) || err.status !== 401) {
        throw err;
      }
    }
    requestIdRef.current += 1;
    if (mountedRef.current) {
      setUser(null);
      setStatus('unauthenticated');
      setAuthError(null);
      setSessionNotice('Vous avez été déconnecté.');
    }
  }, []);

  const clearSessionNotice = useCallback(() => {
    setSessionNotice(null);
  }, []);

  const value = useMemo<AuthContextValue>(
    () => ({
      status,
      user,
      authError,
      sessionNotice,
      refreshAuth,
      login,
      logout,
      clearSessionNotice,
    }),
    [
      status,
      user,
      authError,
      sessionNotice,
      refreshAuth,
      login,
      logout,
      clearSessionNotice,
    ]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
};

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used within an AuthProvider');
  }
  return ctx;
}
