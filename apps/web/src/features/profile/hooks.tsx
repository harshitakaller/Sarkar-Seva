"use client";
import {
  createContext,
  useEffect,
  useContext,
  useState,
  useRef,
  type ReactNode,
} from "react";
import { api, ApiError, isMock } from "@/lib/api";
import { useSpeech } from "@/features/speech/SpeechProvider";
import {
  blankFacts,
  profileSchema,
  type ProfileSession,
  type ProfileField,
  type ProfileFacts,
} from "@/lib/api/contracts";
import {
  fieldsToConfirm,
  mergeExtraction,
  getFieldStatus as computeFieldStatus,
  getExtractedFields,
} from "./model";
import type { ProfileDraft, FieldStatus } from "./types";
import {
  useAuth,
  type StoredYojanaProfile,
} from "@/features/auth/AuthProvider";
function useProfileState() {
  const { language } = useSpeech();
  const {
    user,
    loading: authLoading,
    saveProfileFacts,
    clearProfileFacts,
  } = useAuth();
  const [draft, setDraft] = useState<ProfileDraft>({
    facts: { ...blankFacts },
    origins: {},
  });
  const [extractedSnapshot, setExtractedSnapshot] =
    useState<ProfileFacts | null>(null);
  const [confirmedFacts, setConfirmedFacts] = useState<ProfileFacts | null>(
    null,
  );
  const [text, setText] = useState("");
  const [reviewing, setReviewing] = useState(false);
  const [confirmed, setConfirmed] = useState(false);
  const [hydrating, setHydrating] = useState(false);
  const [session, setSession] = useState<ProfileSession | null>(null);
  const revision = useRef(0);
  const hydratedUserId = useRef<string | null>(null);
  const confirmedFactsRef = useRef<ProfileFacts | null>(null);
  useEffect(() => {
    confirmedFactsRef.current = confirmed ? confirmedFacts : null;
  }, [confirmed, confirmedFacts]);

  // Auth can emit the same user as different objects during initial restoration.
  // Depend on identity and serialized facts so that notification cannot cancel
  // an in-flight matching-session restore for the same account and profile.
  const userId = user?.id ?? null;
  const storedFacts = JSON.stringify(
    (user?.user_metadata?.yojana_profile as StoredYojanaProfile | undefined)
      ?.facts ?? null,
  );

  useEffect(() => {
    let cancelled = false;
    void (async () => {
      await Promise.resolve();
      if (cancelled || authLoading) return;

      if (!userId) {
        if (hydratedUserId.current) {
          revision.current++;
          setText("");
          setDraft({ facts: { ...blankFacts }, origins: {} });
          setSession(null);
          setReviewing(false);
          setConfirmed(false);
          setConfirmedFacts(null);
        }
        hydratedUserId.current = null;
        setHydrating(false);
        return;
      }

      if (hydratedUserId.current === userId) {
        setHydrating(false);
        return;
      }

      const parsed = profileSchema.safeParse(JSON.parse(storedFacts));
      if (!parsed.success) {
        hydratedUserId.current = userId;
        setHydrating(false);
        if (confirmedFactsRef.current) {
          await saveProfileFacts(confirmedFactsRef.current);
        }
        return;
      }

      const facts = parsed.data;
      setHydrating(true);
      setDraft({
        facts,
        origins: Object.fromEntries(
          Object.keys(facts).map((field) => [field, "imported"]),
        ),
      });
      setReviewing(true);
      setConfirmed(false);

      let active = await api.createSession();
      if (isMock) {
        for (const field of fieldsToConfirm(facts, active.facts)) {
          const response = await api.answer(
            active.session_id,
            field,
            facts[field],
          );
          active = { ...active, facts: response.facts };
        }
      } else {
        // Live POST /api/v1/matches persists all confirmed facts in a single transaction,
        // so hydrating does not need N sequential /profiles/answers roundtrips.
        active = { ...active, facts };
      }
      if (cancelled) return;
      hydratedUserId.current = userId;
      setSession(active);
      setConfirmed(true);
      setConfirmedFacts(facts);
      setHydrating(false);
    })().catch(() => {
      if (!cancelled) {
        setConfirmed(false);
        setHydrating(false);
      }
    });

    return () => {
      cancelled = true;
    };
  }, [authLoading, userId, storedFacts, saveProfileFacts]);

  async function ensureActiveSession() {
    if (session && Date.parse(session.expires_at) > Date.now()) {
      return session;
    }
    const created = await api.createSession();
    setSession(created);
    return created;
  }

  async function saveFacts(facts: ProfileFacts) {
    let active = await ensureActiveSession();
    try {
      for (const field of fieldsToConfirm(facts, active.facts)) {
        const response = await api.answer(
          active.session_id,
          field,
          facts[field],
        );
        active = { ...active, facts: response.facts };
        setSession(active);
      }
    } catch (error) {
      if (error instanceof ApiError && error.status === 404) {
        setSession(null);
        setConfirmed(false);
        throw new ApiError(
          "SESSION_EXPIRED",
          "Your session expired. Your details are still here; confirm them to start a new session.",
          404,
        );
      }
      throw error;
    }
    return active;
  }

  async function extract() {
    const current = revision.current;
    const response = await api.extract(text, language);
    if (revision.current !== current) return;
    setExtractedSnapshot(response.facts);
    const extractedDraft = mergeExtraction(draft, response.facts);
    setDraft(extractedDraft);
    setReviewing(true);
    setConfirmed(false);
    setConfirmedFacts(null);
    if (isMock) {
      await saveFacts(profileSchema.parse(extractedDraft.facts));
    } else {
      await ensureActiveSession();
    }
  }
  function edit(field: ProfileField, value: ProfileFacts[ProfileField]) {
    setDraft((prev) => ({
      facts: { ...prev.facts, [field]: value },
      origins: { ...prev.origins, [field]: "user" },
    }));
    setConfirmed(false);
  }
  async function confirm() {
    const facts = profileSchema.parse(draft.facts);
    let active: ProfileSession;
    if (isMock) {
      active = await saveFacts(facts);
    } else {
      const baseSession = await ensureActiveSession();
      active = { ...baseSession, facts };
      setSession(active);
    }
    if (user) await saveProfileFacts(facts);
    setDraft({
      facts,
      origins: Object.fromEntries(Object.keys(facts).map((k) => [k, "user"])),
    });
    setConfirmed(true);
    setConfirmedFacts(facts);
    return active;
  }
  async function clear() {
    if (session) {
      try {
        await api.deleteSession(session.session_id);
      } catch (e) {
        if (!(e instanceof ApiError) || e.status !== 404) throw e;
      }
    }
    if (user) await clearProfileFacts();
    revision.current++;
    setText("");
    setDraft({ facts: { ...blankFacts }, origins: {} });
    setExtractedSnapshot(null);
    setConfirmedFacts(null);
    setSession(null);
    setReviewing(false);
    setConfirmed(false);
  }
  async function applyAnswer(
    field: ProfileField,
    value: ProfileFacts[ProfileField],
  ) {
    if (!session) throw new Error("Start a session first");
    profileSchema.parse({ ...draft.facts, [field]: value });
    const response = await api.answer(session.session_id, field, value);
    setSession({ ...session, facts: response.facts });
    setDraft((prev) => ({
      facts: response.facts,
      origins: { ...prev.origins, [field]: "user" },
    }));
    if (user) await saveProfileFacts(response.facts);
    if (confirmed) {
      setConfirmedFacts(response.facts);
    }
    return response.facts;
  }

  const extractedFields = getExtractedFields(extractedSnapshot, draft);
  const extractedCount = extractedFields.length;

  function getFieldStatus(field: ProfileField): FieldStatus {
    return computeFieldStatus(field, draft, extractedSnapshot, confirmed);
  }

  function isExtracted(field: ProfileField): boolean {
    return extractedFields.includes(field);
  }

  function isCorrected(field: ProfileField): boolean {
    return getFieldStatus(field) === "user_corrected";
  }

  function isUnknown(field: ProfileField): boolean {
    return draft.facts[field] === null;
  }

  return {
    draft,
    extractedSnapshot,
    confirmedFacts,
    extractedFields,
    extractedCount,
    getFieldStatus,
    isExtracted,
    isCorrected,
    isUnknown,
    text,
    setText,
    reviewing,
    setReviewing,
    confirmed,
    hydrating: authLoading || hydrating,
    session,
    extract,
    edit,
    confirm,
    clear,
    applyAnswer,
  };
}

const Context = createContext<ReturnType<typeof useProfileState> | null>(null);
export function ProfileProvider({ children }: { children: ReactNode }) {
  const value = useProfileState();
  return <Context.Provider value={value}>{children}</Context.Provider>;
}
export function useProfile() {
  const value = useContext(Context);
  if (!value) throw new Error("Profile provider is missing");
  return value;
}
