"use client";
import {
  createContext,
  useContext,
  useState,
  useCallback,
  useRef,
  type ReactNode,
} from "react";
import { api } from "@/lib/api";
import { useI18n } from "@/i18n/client";
import type { MatchesResponse, ProfileFacts } from "@/lib/api/contracts";
function useMatchingState() {
  const { locale } = useI18n();
  const revision = useRef(0);
  const inFlight = useRef<{
    fullKey: string;
    promise: Promise<MatchesResponse>;
  } | null>(null);
  const [key, setKey] = useState("");
  const [matchesLocale, setMatchesLocale] = useState("");
  const [matches, setMatches] = useState<MatchesResponse | null>(null);
  const rematch = useCallback(
    async (sessionId: string, facts: ProfileFacts) => {
      const cacheKey = JSON.stringify({ sessionId, facts });
      const fullKey = JSON.stringify({ sessionId, facts, locale });
      if (inFlight.current?.fullKey === fullKey) {
        return inFlight.current.promise;
      }
      const currentRevision = revision.current;
      const promise = api.matches(sessionId, facts, locale).then(
        (response) => {
          if (inFlight.current?.fullKey === fullKey) {
            inFlight.current = null;
          }
          if (currentRevision === revision.current) {
            setMatches(response);
            setKey(cacheKey);
            setMatchesLocale(locale);
          }
          return response;
        },
        (error) => {
          if (inFlight.current?.fullKey === fullKey) {
            inFlight.current = null;
          }
          throw error;
        },
      );
      inFlight.current = { fullKey, promise };
      return promise;
    },
    [locale],
  );
  function reset() {
    revision.current++;
    inFlight.current = null;
    setMatches(null);
    setKey("");
    setMatchesLocale("");
  }
  return { key, matchesLocale, matches, rematch, reset };
}
const Context = createContext<ReturnType<typeof useMatchingState> | null>(null);
export function MatchingProvider({ children }: { children: ReactNode }) {
  const value = useMatchingState();
  return <Context.Provider value={value}>{children}</Context.Provider>;
}
export function useMatching() {
  const value = useContext(Context);
  if (!value) throw new Error("Matching provider is missing");
  return value;
}
