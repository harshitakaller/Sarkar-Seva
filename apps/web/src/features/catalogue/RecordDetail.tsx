"use client";

import { useCallback, useState } from "react";
import Link from "next/link";
import { useResource } from "@/lib/api/use-resource";
import { useI18n } from "@/i18n/client";
import { format } from "@/i18n/config";
import { catalogueApi } from "./api";
import { catalogueMessages } from "./messages";
import { useBookmarks } from "./storage";
import { PreparationChecklist } from "./PreparationChecklist";
import {
  buildSchemePageUrl,
  extractPortalLinks,
  extractQuickFacts,
  formatSchemeTitle,
  parseApplicationSteps,
  parseBulletPoints,
} from "./readability";

function StructuredPoints({
  text,
  unavailable,
  locale,
}: {
  text: string;
  unavailable: string;
  locale: string;
}) {
  const points = parseBulletPoints(text);
  if (!points.length) {
    return (
      <p className="record-text" lang={locale}>
        {unavailable}
      </p>
    );
  }
  if (points.length === 1) {
    return (
      <p className="record-text" lang={locale}>
        {points[0]}
      </p>
    );
  }
  return (
    <ul className="record-bullets" lang={locale}>
      {points.map((point, index) => (
        <li key={`${index}-${point.slice(0, 24)}`}>{point}</li>
      ))}
    </ul>
  );
}

export function RecordDetail({ slug }: { slug: string }) {
  const { locale } = useI18n();
  const t = catalogueMessages[locale];
  const load = useCallback(
    () => catalogueApi.detail(slug, locale),
    [slug, locale],
  );
  const resource = useResource(load);
  const bookmarks = useBookmarks();
  const [storageError, setStorageError] = useState(false);
  const record = resource.data;
  const saved = bookmarks.value.some((item) => item.slug === slug);

  const formattedTitle = record ? formatSchemeTitle(record.name) : null;
  const quickFacts = record ? extractQuickFacts(record) : null;
  const application = record ? parseApplicationSteps(record.application) : null;
  const schemeUrl = record
    ? buildSchemePageUrl(record.slug, record.scheme_url)
    : null;
  const portalLinks = record
    ? extractPortalLinks(
        [
          record.application,
          record.summary,
          record.benefits,
          record.eligibility,
          record.documents,
        ],
        record.portal_urls,
      )
    : [];

  const applyLabel =
    quickFacts?.applyMode === "online"
      ? t.applyOnline
      : quickFacts?.applyMode === "offline"
        ? t.applyOffline
        : quickFacts?.applyMode === "both"
          ? t.applyBoth
          : null;

  return (
    <section className="record-page">
      <Link href="/catalogue" className="text-link">
        ← {t.back}
      </Link>
      {resource.loading && <p aria-live="polite">{t.finding}</p>}
      {resource.error && (
        <div className="panel" role="alert">
          <h1>{t.notFound}</h1>
          <p>{resource.error}</p>
          <button className="button secondary" onClick={resource.retry}>
            {t.retry}
          </button>
        </div>
      )}
      {!resource.loading && !resource.error && record && formattedTitle && (
        <>
          <header className="page-heading">
            <p className="eyebrow">
              {record.category} ·{" "}
              {record.government_level === "central" ? t.central : t.state}
            </p>
            <h1 lang={locale}>{formattedTitle.title}</h1>
            {formattedTitle.umbrella && (
              <p className="record-umbrella" lang={locale}>
                {t.underScheme}: {formattedTitle.umbrella}
              </p>
            )}
            {formattedTitle.original !== formattedTitle.title &&
              !formattedTitle.umbrella && (
                <p className="record-umbrella" lang={locale}>
                  {t.officialTitle}: {formattedTitle.original}
                </p>
              )}
            <div className="record-actions">
              <button
                className="button secondary"
                aria-pressed={saved}
                onClick={() => {
                  const next = saved
                    ? bookmarks.value.filter((item) => item.slug !== slug)
                    : [
                        ...bookmarks.value,
                        { slug, name: formattedTitle.title },
                      ];
                  setStorageError(!bookmarks.save(next));
                }}
              >
                {saved ? t.saved : t.save}
              </button>
              {schemeUrl && (
                <a
                  className="button primary"
                  href={schemeUrl}
                  target="_blank"
                  rel="noopener noreferrer"
                >
                  {t.viewSchemeLink} ↗
                </a>
              )}
              {portalLinks[0] && (
                <a
                  className="button secondary"
                  href={portalLinks[0].url}
                  target="_blank"
                  rel="noopener noreferrer"
                >
                  {t.applyOnPortal} ({portalLinks[0].host}) ↗
                </a>
              )}
            </div>
            {storageError && (
              <p role="alert">
                {t.retry} · {t.bookmarksNote}
              </p>
            )}
          </header>
          <div className="reference-notice" role="status">
            <strong>{t.unverified}</strong>
            <p>{t.notice}</p>
            <p className="small">{t.englishData}</p>
          </div>
          {quickFacts &&
            (quickFacts.benefitHighlight ||
              quickFacts.eligibilityHighlight ||
              quickFacts.department ||
              applyLabel ||
              quickFacts.documentCount > 0) && (
              <section
                className="reference-card quick-glance"
                aria-labelledby="quick-glance-title"
              >
                <h2 id="quick-glance-title">{t.quickGlance}</h2>
                <dl className="quick-glance-grid">
                  {quickFacts.benefitHighlight && (
                    <div>
                      <dt>{t.keyBenefit}</dt>
                      <dd lang={locale}>{quickFacts.benefitHighlight}</dd>
                    </div>
                  )}
                  {quickFacts.eligibilityHighlight && (
                    <div>
                      <dt>{t.whoCanApply}</dt>
                      <dd lang={locale}>{quickFacts.eligibilityHighlight}</dd>
                    </div>
                  )}
                  {applyLabel && (
                    <div>
                      <dt>{t.howToApplyMode}</dt>
                      <dd>{applyLabel}</dd>
                    </div>
                  )}
                  {quickFacts.documentCount > 0 && (
                    <div>
                      <dt>{t.documents}</dt>
                      <dd>
                        {format(t.documentsCount, {
                          count: quickFacts.documentCount,
                        })}
                      </dd>
                    </div>
                  )}
                  {quickFacts.department && (
                    <div>
                      <dt>{t.runBy}</dt>
                      <dd lang={locale}>{quickFacts.department}</dd>
                    </div>
                  )}
                </dl>
              </section>
            )}
          <div className="record-layout">
            <div className="record-sections">
              {(
                [
                  [t.overview, record.summary],
                  [t.benefits, record.benefits],
                  [t.eligibility, record.eligibility],
                ] as const
              ).map(([title, text]) => (
                <section className="reference-card" key={title}>
                  <h2>{title}</h2>
                  <StructuredPoints
                    text={text}
                    unavailable={t.unavailable}
                    locale={locale}
                  />
                </section>
              ))}
              <section className="reference-card">
                <h2>{t.application}</h2>
                {!application || !application.items.length ? (
                  <p className="record-text" lang={locale}>
                    {t.unavailable}
                  </p>
                ) : application.mode === "steps" ? (
                  <ol className="record-steps" lang={locale}>
                    {application.items.map((step, index) => (
                      <li key={`${index}-${step.slice(0, 24)}`}>
                        <span className="record-step-num" aria-hidden="true">
                          {index + 1}
                        </span>
                        <span>{step}</span>
                      </li>
                    ))}
                  </ol>
                ) : (
                  <StructuredPoints
                    text={record.application}
                    unavailable={t.unavailable}
                    locale={locale}
                  />
                )}
              </section>
            </div>
            <aside className="record-sidebar">
              <PreparationChecklist slug={slug} text={record.documents} />
              <section className="reference-card">
                <h2>{t.source}</h2>
                <div className="record-link-list">
                  {schemeUrl && (
                    <a
                      className="text-link"
                      href={schemeUrl}
                      target="_blank"
                      rel="noopener noreferrer"
                    >
                      {t.viewSchemeLink} ↗
                    </a>
                  )}
                  {portalLinks.map((portal) => (
                    <a
                      key={portal.url}
                      className="text-link"
                      href={portal.url}
                      target="_blank"
                      rel="noopener noreferrer"
                    >
                      {t.officialPortal}: {portal.host} ↗
                    </a>
                  ))}
                  <a
                    className="text-link"
                    href="https://www.myscheme.gov.in/search"
                    target="_blank"
                    rel="noopener noreferrer"
                  >
                    {t.officialDirectory} ↗
                  </a>
                </div>
                <p className="small muted">{t.directoryNote}</p>
              </section>
            </aside>
          </div>
        </>
      )}
    </section>
  );
}
