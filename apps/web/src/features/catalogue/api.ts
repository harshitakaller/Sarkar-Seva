import { z } from "zod";
import type { Locale } from "@/i18n/config";
import { ApiError } from "@/lib/api/client";
import { fetchWithRecovery } from "@/lib/api/transport";

const summarySchema = z.object({
  slug: z.string().regex(/^[a-z0-9][a-z0-9_-]{0,159}$/),
  name: z.string(),
  category: z.string(),
  government_level: z.enum(["central", "state"]),
  summary: z.string(),
  verification_status: z.literal("unverified"),
  scheme_url: z.string().url().optional(),
  portal_urls: z.array(z.string().url()).optional(),
});
const listingSchema = z.object({
  items: z.array(summarySchema),
  total: z.number().int().nonnegative(),
  offset: z.number().int().nonnegative(),
  limit: z.number().int().positive(),
  categories: z.array(z.string()),
  notice: z.string(),
});
const detailSchema = summarySchema.extend({
  benefits: z.string(),
  eligibility: z.string(),
  application: z.string(),
  documents: z.string(),
  official_url: z.null(),
  dataset_url: z.string(),
  notice: z.string(),
});
const answerSchema = z.object({
  mode: z.literal("extractive"),
  answer: z.string(),
  notice: z.string(),
  sources: z.array(
    z.object({
      slug: summarySchema.shape.slug,
      name: z.string(),
      excerpt: z.string(),
      verification_status: z.literal("unverified"),
      scheme_url: z.string().url().optional(),
      portal_urls: z.array(z.string().url()).optional(),
    }),
  ),
});
export type CatalogueRecord = z.infer<typeof detailSchema>;

const GET_CACHE_TTL_MS = 60_000;
const GET_CACHE_MAX_ENTRIES = 100;
const responseCache = new Map<string, { value: unknown; expiresAt: number }>();
const inFlightRequests = new Map<string, Promise<unknown>>();

function readCached<T>(key: string): T | undefined {
  const entry = responseCache.get(key);
  if (!entry) return undefined;
  if (entry.expiresAt <= Date.now()) {
    responseCache.delete(key);
    return undefined;
  }
  responseCache.delete(key);
  responseCache.set(key, entry);
  return entry.value as T;
}

function writeCached(key: string, value: unknown): void {
  if (responseCache.size >= GET_CACHE_MAX_ENTRIES) {
    const oldestKey = responseCache.keys().next().value;
    if (oldestKey !== undefined) responseCache.delete(oldestKey);
  }
  responseCache.set(key, { value, expiresAt: Date.now() + GET_CACHE_TTL_MS });
}

async function fetchParsed<T>(
  url: string,
  schema: z.ZodType<T>,
  body?: object,
): Promise<T> {
  try {
    const response = await fetchWithRecovery(fetch, url, {
      method: body ? "POST" : "GET",
      cache: body ? "no-store" : "default",
      headers: {
        Accept: "application/json",
        ...(body ? { "Content-Type": "application/json" } : {}),
      },
      ...(body ? { body: JSON.stringify(body) } : {}),
    });
    if (!response.ok)
      throw new ApiError(
        "HTTP_ERROR",
        "The request could not be completed.",
        response.status,
      );
    const parsed = schema.safeParse(await response.json());
    if (!parsed.success)
      throw new ApiError(
        "INVALID_RESPONSE",
        "The scheme response was incomplete.",
      );
    return parsed.data;
  } catch (error) {
    if (error instanceof ApiError) throw error;
    if (error instanceof Error && error.name === "TimeoutError")
      throw new ApiError(
        "SERVICE_TIMEOUT",
        "The service is taking longer to start. Please try again.",
      );
    throw new ApiError(
      "NETWORK_ERROR",
      "The scheme service is unavailable. Please try again.",
    );
  }
}

async function request<T>(
  path: string,
  schema: z.ZodType<T>,
  body?: object,
): Promise<T> {
  const base = process.env.NEXT_PUBLIC_API_BASE_URL?.replace(/\/$/, "");
  if (!base)
    throw new ApiError(
      "CONFIGURATION",
      "The scheme service is not configured.",
    );
  const url = `${base}/api/v1${path}`;
  if (body) return fetchParsed(url, schema, body);

  const cached = readCached<T>(url);
  if (cached !== undefined) return cached;

  const existing = inFlightRequests.get(url);
  if (existing) return existing as Promise<T>;

  const pending = fetchParsed(url, schema)
    .then((data) => {
      writeCached(url, data);
      return data;
    })
    .finally(() => {
      inFlightRequests.delete(url);
    });
  inFlightRequests.set(url, pending);
  return pending;
}
export const catalogueApi = {
  list: (query: string, lang: Locale = "en") => {
    const params = new URLSearchParams(query);
    if (lang !== "en") params.set("lang", lang);
    const qs = params.toString();
    return request(`/catalogue${qs ? `?${qs}` : ""}`, listingSchema);
  },
  detail: (slug: string, lang: Locale = "en") => {
    const suffix = lang !== "en" ? `?lang=${encodeURIComponent(lang)}` : "";
    return request(
      `/catalogue/${encodeURIComponent(slug)}${suffix}`,
      detailSchema,
    );
  },
  ask: (question: string, lang: Locale = "en") =>
    request("/assistant", answerSchema, { question, lang }),
};
