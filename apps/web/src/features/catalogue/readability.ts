import type { Locale } from "@/i18n/config";
import type { CatalogueRecord } from "./api";

const CATEGORY_TRANSLATIONS: Record<string, Record<"hi" | "kn", string>> = {
  "Agriculture, Rural & Environment": {
    hi: "कृषि, ग्रामीण और पर्यावरण",
    kn: "ಕೃಷಿ, ಗ್ರಾಮೀಣ ಮತ್ತು ಪರಿಸರ",
  },
  "Banking, Financial Services and Insurance": {
    hi: "बैंकिंग, वित्तीय सेवाएं और बीमा",
    kn: "ಬ್ಯಾಂಕಿಂಗ್, ಹಣಕಾಸು ಸೇವೆಗಳು ಮತ್ತು ವಿಮೆ",
  },
  "Business & Entrepreneurship": {
    hi: "व्यापार और उद्यमिता",
    kn: "ವ್ಯಾಪಾರ ಮತ್ತು ಉದ್ಯಮಶೀಲತೆ",
  },
  "Education & Learning": {
    hi: "शिक्षा और अध्ययन",
    kn: "ಶಿಕ್ಷಣ ಮತ್ತು ಕಲಿಕೆ",
  },
  "Health & Wellness": {
    hi: "स्वास्थ्य और कल्याण",
    kn: "ಆರೋಗ್ಯ ಮತ್ತು ಕ್ಷೇಮ",
  },
  "Housing & Shelter": {
    hi: "आवास और आश्रय",
    kn: "ವಸತಿ ಮತ್ತು ಆಶ್ರಯ",
  },
  "Law & Justice": {
    hi: "कानून और न्याय",
    kn: "ಕಾನೂನು ಮತ್ತು ನ್ಯಾಯ",
  },
  "Public Safety": {
    hi: "सार्वजनिक सुरक्षा",
    kn: "ಸಾರ್ವಜನಿಕ ಸುರಕ್ಷತೆ",
  },
  "Science, IT & Communications": {
    hi: "विज्ञान, आईटी और संचार",
    kn: "ವಿಜ್ಞಾನ, ಐಟಿ ಮತ್ತು ಸಂವಹನ",
  },
  "Skills & Employment": {
    hi: "कौशल और रोजगार",
    kn: "ಕೌಶಲ್ಯ ಮತ್ತು ಉದ್ಯೋಗ",
  },
  "Social welfare & Empowerment": {
    hi: "सामाजिक कल्याण और सशक्तिकरण",
    kn: "ಸಾಮಾಜಿಕ ಕಲ್ಯಾಣ ಮತ್ತು ಸಬಲೀಕರಣ",
  },
  "Sports & Culture": {
    hi: "खेल और संस्कृति",
    kn: "ಕ್ರೀಡೆ ಮತ್ತು ಸಂಸ್ಕೃತಿ",
  },
  "Transport & Infrastructure": {
    hi: "परिवहन और बुनियादी ढांचा",
    kn: "ಸಾರಿಗೆ ಮತ್ತು ಮೂಲಸೌಕರ್ಯ",
  },
  "Travel & Tourism": {
    hi: "यात्रा और पर्यटन",
    kn: "ಪ್ರವಾಸ ಮತ್ತು ಪ್ರವಾಸೋದ್ಯಮ",
  },
  "Utility & Sanitation": {
    hi: "उपयोगिता और स्वच्छता",
    kn: "ಸೌಲಭ್ಯ ಮತ್ತು ನೈರ್ಮಲ್ಯ",
  },
  "Women and Child": {
    hi: "महिला और बाल विकास",
    kn: "ಮಹಿಳೆ ಮತ್ತು ಮಕ್ಕಳ ಅಭಿವೃದ್ಧಿ",
  },
};

export function translateCategoryLabel(
  category: string,
  locale: Locale,
): string {
  if (locale === "en") return category;
  return CATEGORY_TRANSLATIONS[category]?.[locale] ?? category;
}

export interface FormattedTitle {
  title: string;
  umbrella: string | null;
  original: string;
}

export interface ParsedApplication {
  mode: "steps" | "points";
  items: string[];
}

export interface QuickFacts {
  department: string | null;
  benefitHighlight: string | null;
  eligibilityHighlight: string | null;
  applyMode: "online" | "offline" | "both" | null;
  documentCount: number;
}

const DECORATIVE_QUOTES = /^[“"'](.*)[”"']$/;
const COMPONENT_UNDER_PATTERN =
  /^[“"]([^”"]+)[”"]\s+(?:under|component\s+of(?:\s+the)?)\s+[“"]([^”"]+)[”"](?:\s+(scheme))?$/i;
const HI_COMPONENT_FIRST =
  /^[“"]([^”"]+)[”"]\s*(?:घटक\s*)?[“"]([^”"]+)[”"]\s*(?:योजना\s*(?:का|की|के)|के\s*अंतर्गत)/;
const HI_UMBRELLA_FIRST =
  /^[“"]([^”"]+)[”"]\s*योजना\s*(?:का|की|के)\s*[“"]([^”"]+)[”"]\s*घटक$/;
const KN_UMBRELLA_FIRST =
  /^[“"]([^”"]+)[”"]\s*ಯೋಜನೆಯ\s*[“"]([^”"]+)[”"]\s*ಘಟಕ$/;
const KN_COMPONENT_FIRST =
  /^[“"]([^”"]+)[”"]\s*(?:ಘಟಕ\s*)?[“"]([^”"]+)[”"]\s*(?:ಯೋಜನೆ|ಅಡಿಯಲ್ಲಿ)/;
const COLON_UMBRELLA_PATTERN = /^([^:]{24,}):\s+(.{12,})$/;

const PROTECTED_ABBREVIATIONS = new Set([
  "rs.",
  "no.",
  "sr.",
  "jr.",
  "dr.",
  "mr.",
  "mrs.",
  "ms.",
  "st.",
  "i.e.",
  "e.g.",
  "etc.",
  "vs.",
  "viz.",
  "govt.",
  "dept.",
  "dist.",
  "w.e.f.",
  "u/s.",
  "a.y.",
  "f.y.",
  "s.c.",
  "s.t.",
  "o.b.c.",
  "b.p.l.",
  "p.m.",
  "u.t.",
]);

function normalizeWhitespace(value: string): string {
  return value
    .replace(/\ufeff/g, "")
    .replace(/\s+/g, " ")
    .trim();
}

function cleanQuotes(value: string): string {
  const trimmed = normalizeWhitespace(value);
  const wrapped = trimmed.match(DECORATIVE_QUOTES);
  if (wrapped) return wrapped[1].trim();
  // Remove quotes only around a single quoted prefix like `"SUPER 30" Scheme`
  return trimmed.replace(/^[“"]([^”"]+)[”"]\s+(Scheme\b)/i, "$1 $2");
}

/**
 * Extract a concise primary title and optional parent umbrella scheme name
 * without discarding or fabricating the original record title.
 */
export function formatSchemeTitle(rawName: string): FormattedTitle {
  const original = normalizeWhitespace(rawName);
  if (!original) {
    return { title: "", umbrella: null, original: "" };
  }

  const componentMatch = original.match(COMPONENT_UNDER_PATTERN);
  if (componentMatch) {
    const title = normalizeWhitespace(componentMatch[1]);
    const umbrellaBase = normalizeWhitespace(componentMatch[2]);
    const suffix = componentMatch[3] ? ` ${componentMatch[3]}` : "";
    return {
      title,
      umbrella: `${umbrellaBase}${suffix}`,
      original,
    };
  }

  for (const [pattern, umbrellaFirst] of [
    [HI_UMBRELLA_FIRST, true],
    [HI_COMPONENT_FIRST, false],
    [KN_UMBRELLA_FIRST, true],
    [KN_COMPONENT_FIRST, false],
  ] as const) {
    const m = original.match(pattern);
    if (m) {
      return {
        title: normalizeWhitespace(umbrellaFirst ? m[2] : m[1]),
        umbrella: normalizeWhitespace(umbrellaFirst ? m[1] : m[2]),
        original,
      };
    }
  }

  const colonMatch = original.match(COLON_UMBRELLA_PATTERN);
  if (colonMatch && original.length > 72) {
    return {
      title: cleanQuotes(colonMatch[2]),
      umbrella: cleanQuotes(colonMatch[1]),
      original,
    };
  }

  return {
    title: cleanQuotes(original),
    umbrella: null,
    original,
  };
}

/**
 * Split prose into readable sentences while respecting Indian government
 * abbreviations (Rs., No., Govt., i.e., etc.), decimals, and URLs.
 */
export function splitSentencesSafe(rawText: string): string[] {
  const cleaned = rawText.replace(/\ufeff/g, "").trim();
  if (!cleaned) return [];

  const blocks = cleaned
    .split(/\r?\n+|•/)
    .map((line) => line.replace(/\s+/g, " ").trim())
    .filter(Boolean);

  const sentences: string[] = [];
  for (const block of blocks) {
    let start = 0;
    for (let i = 0; i < block.length; i++) {
      const ch = block[i];
      if (ch !== "." && ch !== "!" && ch !== "?" && ch !== "।") continue;
      const next = block[i + 1];
      if (next !== undefined && !/\s/.test(next)) continue;

      const slice = block.slice(start, i + 1).trim();
      if (!slice) continue;

      if (ch === ".") {
        const lastWord = slice.split(/\s+/).pop()?.toLowerCase() ?? "";
        if (PROTECTED_ABBREVIATIONS.has(lastWord)) continue;
        // Single-letter initials like "S. No." or "A. P."
        if (/^(?:[a-z]\.){1,3}$/i.test(lastWord)) continue;
        // Skip decimals or trailing period inside URLs
        if (/\d\.$/.test(lastWord) && /\d/.test(block[i + 2] ?? "")) continue;
        if (/^https?:\/\/|www\./i.test(lastWord)) continue;
      }

      sentences.push(slice);
      start = i + 1;
    }
    const tail = block.slice(start).trim();
    if (tail) sentences.push(tail);
  }
  return sentences;
}

/**
 * Produce a short, jargon-free card preview by trimming repetitive title echoes.
 */
export function cleanSummaryPreview(
  rawSummary: string,
  rawName: string,
  maxLength = 175,
): string {
  let text = normalizeWhitespace(rawSummary);
  if (!text) return "";

  const { title, umbrella } = formatSchemeTitle(rawName);
  // Trim repetitive openings that just re-read the scheme's full component/umbrella title
  const componentLead =
    /^The\s+[“"][^”"]+[”"]\s+(?:is\s+a\s+Sub-Component\s+under\s+the\s+Umbrella\s+Scheme|Component\s+of(?:\s+the)?)\s+[“"][^”"]+[”"](?:\s+Scheme)?\s*(?:(?:is\s+introduced\s+by|was\s+launched\s+by|by)\s+(?:the\s+)?)?/i;
  if (componentLead.test(text)) {
    const matched = text.match(componentLead)?.[0] ?? "";
    const hasAgencyLead = /\bby\s+(?:the\s+)?$/i.test(matched);
    const rest = text.replace(componentLead, "").trim().replace(/^,\s*/, "");
    if (
      hasAgencyLead &&
      rest &&
      !/^(?:by|is|was|aims|provides|offers|has|will|can|may|covers|seeks)\b/i.test(
        rest,
      )
    ) {
      text = `By ${rest}`;
    } else if (rest) {
      text = rest.charAt(0).toUpperCase() + rest.slice(1);
    }
  } else {
    const schemeLead =
      /^(?:The\s+scheme\s+)?[“"][^”"]+[”"]\s+(?:was\s+launched\s+by|is\s+a\s+scheme\s+(?:launched\s+)?by)\s+(?:the\s+)?/i;
    if (schemeLead.test(text)) {
      text = `By ${text.replace(schemeLead, "").trim()}`;
    } else if (title && text.toLowerCase().startsWith(title.toLowerCase())) {
      const after = text.slice(title.length).replace(/^[\s"”:-]+/, "");
      if (after.length > 30) text = after;
    }
  }

  if (umbrella && text.toLowerCase().includes(umbrella.toLowerCase())) {
    const idx = text.toLowerCase().indexOf(umbrella.toLowerCase());
    if (idx >= 0 && idx < 40) {
      const after = text
        .slice(idx + umbrella.length)
        .replace(/^[\s"”,.;:-]+/, "")
        .trim();
      if (after.length > 30) text = after;
    }
  }

  const sentences = splitSentencesSafe(text);
  const picked = sentences.slice(0, 2).join(" ") || text;
  if (picked.length <= maxLength) return picked;

  const candidate = picked.slice(0, maxLength + 1);
  const lastSpace = candidate.lastIndexOf(" ");
  const cutAt =
    lastSpace >= Math.floor(maxLength * 0.65) ? lastSpace : maxLength;
  return `${candidate.slice(0, cutAt).replace(/[\s,;:.-]+$/, "")}…`;
}

/**
 * Break long descriptive text into clear, single-idea bullet points.
 */
export function parseBulletPoints(rawText: string): string[] {
  const cleaned = rawText.replace(/\ufeff/g, "").trim();
  if (!cleaned) return [];

  const withoutPrefix = cleaned
    .replace(
      /^(?:key\s+benefits?|benefits?|eligibility(?:\s+criteria)?|overview)\s*:\s*/i,
      "",
    )
    .trim();

  // Split semicolon-separated clauses if they look like distinct list items
  const normalized = withoutPrefix
    .split(/\r?\n+|•/)
    .flatMap((line) => {
      const parts = line.split(/;\s+(?=[A-Z0-9₹(])/);
      return parts;
    })
    .join("\n");

  const points = splitSentencesSafe(normalized)
    .map((s) => s.replace(/^\d+[.)]\s+/, "").trim())
    .filter((s) => s.length > 1);

  return points.length ? points : [normalizeWhitespace(withoutPrefix)];
}

/**
 * Parse "Step 1: ... Step 2: ..." or numbered instructions into ordered steps,
 * falling back to readable points when no explicit step markers exist.
 */
export function parseApplicationSteps(rawText: string): ParsedApplication {
  const cleaned = normalizeWhitespace(rawText).replace(
    /^(?:registration\s+process|application\s+process|how\s+to\s+apply)\s*:\s*/i,
    "",
  );
  if (!cleaned) return { mode: "points", items: [] };

  const stepMatches = [
    ...cleaned.matchAll(/(?:^|\s)(?:Step|चरण|ಹಂತ)\s*\d+\s*[:.-]\s*/gi),
  ];
  if (stepMatches.length >= 2) {
    const items: string[] = [];
    for (let i = 0; i < stepMatches.length; i++) {
      const start = (stepMatches[i].index ?? 0) + stepMatches[i][0].length;
      const end =
        i + 1 < stepMatches.length
          ? (stepMatches[i + 1].index ?? cleaned.length)
          : cleaned.length;
      const body = cleaned.slice(start, end).trim();
      if (body) items.push(body);
    }
    if (items.length >= 2) return { mode: "steps", items };
  }

  const numberedMatches = [
    ...cleaned.matchAll(/(?:^|\s)(\d{1,2})\.\s+(?=[A-Z])/g),
  ];
  if (numberedMatches.length >= 2) {
    const items: string[] = [];
    for (let i = 0; i < numberedMatches.length; i++) {
      const start =
        (numberedMatches[i].index ?? 0) + numberedMatches[i][0].length;
      const end =
        i + 1 < numberedMatches.length
          ? (numberedMatches[i + 1].index ?? cleaned.length)
          : cleaned.length;
      const body = cleaned.slice(start, end).trim();
      if (body) items.push(body);
    }
    if (items.length >= 2) return { mode: "steps", items };
  }

  return { mode: "points", items: parseBulletPoints(rawText) };
}

/**
 * Extract individual checkable document items from delimited or sentence-separated lists.
 */
export function extractDocumentItems(rawText: string): string[] {
  const cleaned = rawText.replace(/\ufeff/g, "").trim();
  if (!cleaned) return [];

  const coarse = cleaned
    .split(/\r?\n+|;|•/)
    .map((part) => part.trim())
    .filter(Boolean);

  const items: string[] = [];
  for (const part of coarse) {
    const numbered = part
      .split(/\s+(?=\d{1,2}[.)]\s+)/)
      .map((s) => s.replace(/^\d{1,2}[.)]\s*/, "").trim())
      .filter(Boolean);
    for (const piece of numbered) {
      const sub = splitSentencesSafe(piece)
        .map((s) => s.replace(/\.$/, "").trim())
        .filter(Boolean);
      items.push(...sub);
    }
  }

  const unique = [...new Set(items)]
    .filter((s) => s.length <= 240)
    .slice(0, 40);
  if (unique.length > 1) return unique;
  if (unique.length === 1 && unique[0].length <= 120) return unique;
  return [];
}

function shortenHighlight(text: string, maxLength = 135): string | null {
  const first = splitSentencesSafe(text)[0] ?? normalizeWhitespace(text);
  if (!first) return null;
  if (first.length <= maxLength) return first;
  const slice = first.slice(0, maxLength + 1);
  const space = slice.lastIndexOf(" ");
  const cut = space >= Math.floor(maxLength * 0.6) ? space : maxLength;
  return `${slice.slice(0, cut).replace(/[\s,;:.-]+$/, "")}…`;
}

/**
 * Deterministically extract top-level "At a Glance" facts from the record text.
 */
export function extractQuickFacts(record: CatalogueRecord): QuickFacts {
  const deptMatch = normalizeWhitespace(record.summary).match(
    /\bby\s+(?:the\s+)?([^.;]{5,95}?)(?=\s*(?:,\s*(?:aims|to|for|is|was|provides|offers)|\.|;|$))/i,
  );
  const department = deptMatch
    ? deptMatch[1].replace(/^the\s+/i, "").trim()
    : null;

  const appLower = record.application.toLowerCase();
  const hasOnline =
    /https?:\/\/|www\.|\b(?:portal|online|website|otp|e-district|umang|digilocker|new registration)\b/.test(
      appLower,
    ) || /ऑनलाइन|पोर्टल|वेबसाइट|ಆನ್‌ಲೈನ್|ಪೋರ್ಟಲ್|ವೆಬ್‌ಸೈಟ್/.test(appLower);
  const hasOffline =
    /\b(?:visit|office|prescribed format|in person|offline|counter|block development|district|panchayat|tehsil)\b/.test(
      appLower,
    ) || /कार्यालय|दफ्तर|प्रपत्र|केंद्र|ಕಚೇರಿ|ನೇರವಾಗಿ/.test(appLower);

  const applyMode =
    hasOnline && hasOffline
      ? "both"
      : hasOnline
        ? "online"
        : hasOffline
          ? "offline"
          : null;

  return {
    department,
    benefitHighlight: shortenHighlight(record.benefits),
    eligibilityHighlight: shortenHighlight(record.eligibility),
    applyMode,
    documentCount: extractDocumentItems(record.documents).length,
  };
}

export type PortalLink = {
  url: string;
  host: string;
};

const PORTAL_URL_RE = /https?:\/\/[^\s<>\"'\]\[`]+/gi;
const BLOCKED_PORTAL_HOSTS = new Set([
  "kaggle.com",
  "www.kaggle.com",
  "localhost",
  "127.0.0.1",
  "0.0.0.0",
  "example.com",
  "example.net",
  "example.org",
]);

/** Return the direct myScheme page URL for a scheme slug. */
export function buildSchemePageUrl(
  slug: string,
  apiSchemeUrl?: string | null,
): string {
  if (apiSchemeUrl && /^https?:\/\//i.test(apiSchemeUrl)) {
    return apiSchemeUrl;
  }
  return `https://www.myscheme.gov.in/schemes/${encodeURIComponent(slug.trim())}`;
}

function cleanPortalCandidate(rawMatch: string): PortalLink | null {
  let candidate = rawMatch.trim().replace(/[.,;:!?"'`_]+$/, "");
  while (
    candidate.endsWith(")") &&
    candidate.split(")").length > candidate.split("(").length
  ) {
    candidate = candidate.slice(0, -1).replace(/[.,;:!?"'`_]+$/, "");
  }
  if (!/^https?:\/\//i.test(candidate)) return null;
  candidate = candidate
    .replace(/^https:\/\//i, "https://")
    .replace(/^http:\/\//i, "http://");
  try {
    const parsed = new URL(candidate);
    const host = parsed.hostname.toLowerCase().replace(/\.$/, "");
    if (!host || !host.includes(".") || BLOCKED_PORTAL_HOSTS.has(host)) {
      return null;
    }
    if (
      /^\d{1,3}(?:\.\d{1,3}){3}$/.test(host) ||
      host.endsWith(".example") ||
      host.endsWith(".invalid") ||
      host.endsWith(".localhost") ||
      host.endsWith(".test")
    ) {
      return null;
    }
    const cleanPath = parsed.pathname.replace(/\/$/, "");
    if (
      (host === "myscheme.gov.in" || host === "www.myscheme.gov.in") &&
      (cleanPath === "/search" || cleanPath.startsWith("/schemes/"))
    ) {
      return null;
    }
    return { url: parsed.toString(), host: host.replace(/^www\./, "") };
  } catch {
    return null;
  }
}

/** Extract clean official application portal links from scheme text or API metadata. */
export function extractPortalLinks(
  texts: Array<string | null | undefined>,
  apiPortalUrls?: string[],
): PortalLink[] {
  const seen = new Set<string>();
  const links: PortalLink[] = [];
  const push = (raw: string) => {
    const link = cleanPortalCandidate(raw);
    if (!link) return;
    const key = link.url.toLowerCase().replace(/\/$/, "");
    if (seen.has(key)) return;
    seen.add(key);
    links.push(link);
  };

  for (const url of apiPortalUrls ?? []) push(url);
  for (const text of texts) {
    if (!text) continue;
    for (const match of text.match(PORTAL_URL_RE) ?? []) push(match);
  }
  return links;
}
