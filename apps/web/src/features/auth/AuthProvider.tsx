"use client";

import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from "react";
import type { User } from "@supabase/supabase-js";
import type { ProfileFacts } from "@/lib/api/contracts";
import {
  getSupabaseBrowserClient,
  isSupabaseConfigured,
} from "@/lib/supabase/client";

export type StoredYojanaProfile = {
  version: 1;
  facts: ProfileFacts;
  confirmed_at: string;
};

type BackendAccountUser = {
  id: string;
  email: string;
  full_name: string;
  profile: StoredYojanaProfile | null;
};

export type BackendAuthErrorCode =
  | "invalid_credentials"
  | "user_already_exists"
  | "configuration"
  | "submit_failed";

export class BackendAuthError extends Error {
  constructor(public code: BackendAuthErrorCode) {
    super(code);
    this.name = "BackendAuthError";
  }
}

type AuthContextValue = {
  user: User | null;
  loading: boolean;
  signIn: (email: string, password: string) => Promise<void>;
  signUp: (
    name: string,
    email: string,
    password: string,
  ) => Promise<{ needsEmailConfirmation: boolean }>;
  signOut: () => Promise<void>;
  saveProfileFacts: (facts: ProfileFacts) => Promise<void>;
  clearProfileFacts: () => Promise<void>;
};

const BACKEND_TOKEN_KEY = "sarkarseva_auth_token";
const DEFAULT_CITIZEN_AUTH_URL =
  "https://alsqodvrsefjlinstzth.supabase.co/functions/v1/citizen-auth";

function isLocalUrl(url: string): boolean {
  return /^https?:\/\/(localhost|127\.0\.0\.1)(:\d+)?$/i.test(url);
}

function authApiBaseUrl(): string {
  if (process.env.NEXT_PUBLIC_API_MODE === "mock") return "";
  const apiBase = (process.env.NEXT_PUBLIC_API_BASE_URL ?? "").replace(
    /\/$/,
    "",
  );
  if (!apiBase) return "";
  if (isLocalUrl(apiBase)) return `${apiBase}/api/v1/auth`;
  return (
    process.env.NEXT_PUBLIC_CITIZEN_AUTH_URL ?? DEFAULT_CITIZEN_AUTH_URL
  ).replace(/\/$/, "");
}

function toFrontendUser(account: BackendAccountUser): User {
  return {
    id: account.id,
    email: account.email,
    user_metadata: {
      full_name: account.full_name,
      yojana_profile: account.profile,
    },
  } as unknown as User;
}

function readStoredToken(): string {
  if (typeof window === "undefined") return "";
  try {
    return localStorage.getItem(BACKEND_TOKEN_KEY) ?? "";
  } catch {
    return "";
  }
}

function writeStoredToken(token: string | null): void {
  if (typeof window === "undefined") return;
  try {
    if (token) localStorage.setItem(BACKEND_TOKEN_KEY, token);
    else localStorage.removeItem(BACKEND_TOKEN_KEY);
  } catch {
    // Ignore storage quota/privacy-mode errors
  }
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null>(null);
  const [loading, setLoading] = useState(() => isSupabaseConfigured());

  useEffect(() => {
    const supabase = getSupabaseBrowserClient();
    if (supabase) {
      let active = true;
      void supabase.auth.getUser().then(({ data }) => {
        if (!active) return;
        setUser(data.user ?? null);
        setLoading(false);
      });

      const {
        data: { subscription },
      } = supabase.auth.onAuthStateChange((_event, session) => {
        if (!active) return;
        setUser(session?.user ?? null);
        setLoading(false);
      });

      return () => {
        active = false;
        subscription.unsubscribe();
      };
    }

    const base = authApiBaseUrl();
    const token = readStoredToken();
    if (!base || !token) return;

    let active = true;
    void Promise.resolve().then(async () => {
      if (!active) return;
      setLoading(true);
      try {
        const response = await fetch(`${base}/me`, {
          headers: {
            Accept: "application/json",
            Authorization: `Bearer ${token}`,
          },
          cache: "no-store",
        });
        if (!active) return;
        if (!response.ok) {
          if (response.status === 401) writeStoredToken(null);
          setUser(null);
          return;
        }
        const account = (await response.json()) as BackendAccountUser;
        if (active) setUser(toFrontendUser(account));
      } catch {
        if (active) setUser(null);
      } finally {
        if (active) setLoading(false);
      }
    });

    return () => {
      active = false;
    };
  }, []);

  const signIn = useCallback(async (email: string, password: string) => {
    const supabase = getSupabaseBrowserClient();
    if (supabase) {
      const { error } = await supabase.auth.signInWithPassword({
        email,
        password,
      });
      if (error) {
        throw new BackendAuthError(
          error.code === "invalid_credentials"
            ? "invalid_credentials"
            : "submit_failed",
        );
      }
      return;
    }

    const base = authApiBaseUrl();
    if (!base) throw new BackendAuthError("configuration");

    const response = await fetch(`${base}/signin`, {
      method: "POST",
      headers: {
        Accept: "application/json",
        "Content-Type": "application/json",
      },
      body: JSON.stringify({ email, password }),
      cache: "no-store",
    });
    if (!response.ok) {
      throw new BackendAuthError(
        response.status === 401 ? "invalid_credentials" : "submit_failed",
      );
    }
    const payload = (await response.json()) as {
      access_token: string;
      user: BackendAccountUser;
    };
    writeStoredToken(payload.access_token);
    setUser(toFrontendUser(payload.user));
  }, []);

  const signUp = useCallback(
    async (
      name: string,
      email: string,
      password: string,
    ): Promise<{ needsEmailConfirmation: boolean }> => {
      const supabase = getSupabaseBrowserClient();
      if (supabase) {
        const { data, error } = await supabase.auth.signUp({
          email,
          password,
          options: { data: { full_name: name } },
        });
        if (error) {
          throw new BackendAuthError(
            error.code === "user_already_exists"
              ? "user_already_exists"
              : "submit_failed",
          );
        }
        if (data.user?.identities?.length === 0) {
          throw new BackendAuthError("user_already_exists");
        }
        return { needsEmailConfirmation: !data.session };
      }

      const base = authApiBaseUrl();
      if (!base) throw new BackendAuthError("configuration");

      const response = await fetch(`${base}/signup`, {
        method: "POST",
        headers: {
          Accept: "application/json",
          "Content-Type": "application/json",
        },
        body: JSON.stringify({ name, email, password }),
        cache: "no-store",
      });
      if (!response.ok) {
        throw new BackendAuthError(
          response.status === 409 ? "user_already_exists" : "submit_failed",
        );
      }
      const payload = (await response.json()) as {
        access_token: string;
        user: BackendAccountUser;
      };
      writeStoredToken(payload.access_token);
      setUser(toFrontendUser(payload.user));
      return { needsEmailConfirmation: false };
    },
    [],
  );

  const signOut = useCallback(async () => {
    const supabase = getSupabaseBrowserClient();
    if (supabase) {
      const { error } = await supabase.auth.signOut();
      if (error) throw error;
      setUser(null);
      return;
    }

    const base = authApiBaseUrl();
    const token = readStoredToken();
    if (base && token) {
      await fetch(`${base}/signout`, {
        method: "POST",
        headers: { Authorization: `Bearer ${token}` },
        cache: "no-store",
      }).catch(() => undefined);
    }
    writeStoredToken(null);
    setUser(null);
  }, []);

  const saveProfileFacts = useCallback(async (facts: ProfileFacts) => {
    const supabase = getSupabaseBrowserClient();
    if (supabase) {
      const profile: StoredYojanaProfile = {
        version: 1,
        facts,
        confirmed_at: new Date().toISOString(),
      };
      const { data, error } = await supabase.auth.updateUser({
        data: { yojana_profile: profile },
      });
      if (error) throw error;
      setUser(data.user);
      return;
    }

    const base = authApiBaseUrl();
    const token = readStoredToken();
    if (!base || !token) throw new Error("Sign in required");
    const response = await fetch(`${base}/profile`, {
      method: "PUT",
      headers: {
        Accept: "application/json",
        "Content-Type": "application/json",
        Authorization: `Bearer ${token}`,
      },
      body: JSON.stringify({ facts }),
      cache: "no-store",
    });
    if (!response.ok) throw new Error("Failed to save profile");
    const account = (await response.json()) as BackendAccountUser;
    setUser(toFrontendUser(account));
  }, []);

  const clearProfileFacts = useCallback(async () => {
    const supabase = getSupabaseBrowserClient();
    if (supabase) {
      const { data, error } = await supabase.auth.updateUser({
        data: { yojana_profile: null },
      });
      if (error) throw error;
      setUser(data.user);
      return;
    }

    const base = authApiBaseUrl();
    const token = readStoredToken();
    if (!base || !token) throw new Error("Sign in required");
    const response = await fetch(`${base}/profile`, {
      method: "DELETE",
      headers: {
        Accept: "application/json",
        Authorization: `Bearer ${token}`,
      },
      cache: "no-store",
    });
    if (!response.ok) throw new Error("Failed to clear profile");
    const account = (await response.json()) as BackendAccountUser;
    setUser(toFrontendUser(account));
  }, []);

  const value = useMemo(
    () => ({
      user,
      loading,
      signIn,
      signUp,
      signOut,
      saveProfileFacts,
      clearProfileFacts,
    }),
    [
      user,
      loading,
      signIn,
      signUp,
      signOut,
      saveProfileFacts,
      clearProfileFacts,
    ],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const value = useContext(AuthContext);
  if (!value) throw new Error("AuthProvider is missing");
  return value;
}
