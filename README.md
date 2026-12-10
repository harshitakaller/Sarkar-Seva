<div align="center">

# SarkarSeva · नागरिक सेवा मार्गदर्शक

**Multilingual Indian Government Scheme Discovery & Eligibility Preparation Platform**

[![Live Web App](https://img.shields.io/badge/Live%20Web-sarkarseva--v2.vercel.app-FF8A32?style=for-the-badge)](https://sarkarseva-v2.vercel.app)
[![Next.js](https://img.shields.io/badge/Next.js-16.4-1A1A2E?style=for-the-badge&logo=nextdotjs&logoColor=white)](apps/web)
[![FastAPI](https://img.shields.io/badge/FastAPI-Python%203.12-047857?style=for-the-badge&logo=fastapi&logoColor=white)](services/api)
[![Android](https://img.shields.io/badge/Android-Kotlin%20%2B%20SQLite-1A1A2E?style=for-the-badge&logo=android&logoColor=3DDC84)](apps/android)

*Browse **3,397** Central & State schemes across **16 categories** · Match your profile · Search in **English, हिन्दी & ಕನ್ನಡ** · Save document checklists*

</div>

---

> [!IMPORTANT]
> **Discovery & Preparation Reference Only:** Imported records come from a **July 2025 reference dataset** and are explicitly labelled `unverified`. They are discovery leads — **not** current official policy, eligibility guarantees, or application portals. Confirm details on the administering department's official portal before applying. See [Data Provenance](docs/integration/DATA_PROVENANCE.md).

---

## Why SarkarSeva?

Navigating thousands of Central and State welfare schemes is fragmented across PDFs, department portals, and technical eligibility clauses. **SarkarSeva** combines a calm, citizen-first interface (`#FAF9F5` parchment, `#1A1A2E` ink, `#FF8A32` saffron) with deterministic profile matching and multi-language access — usable **without mandatory sign-in or AI keys**.

| Capability | Web (`apps/web`) | Android (`apps/android`) | Details |
| :--- | :---: | :---: | :--- |
| **3,397 Scheme Catalogue** | ✅ | ✅ Instant SQLite | Weighted keyword + EN/HI/KN synonym search across 16 categories and Central/State levels |
| **Readable Scheme Breakdowns** | ✅ | ✅ | Structured benefits, eligibility, application steps, document checklists, and official portal links |
| **Profile & Preliminary Matching** | ✅ | ✅ | Fact-based matching with matched, failed, and missing rules (`all_checked_conditions_met` / `needs_information`) |
| **Extractive Scheme Assistant** | ✅ | ✅ Instant SQLite | Grounded passage retrieval with direct citations — no generative hallucinations |
| **Multilingual UI & Translations** | ✅ | ✅ Read-through Cache | Full English, Hindi (हिन्दी), and Kannada (ಕನ್ನಡ) navigation with persistent regional translation caching |
| **Account Restoration & Checklists** | ✅ | ✅ | Local checklist saving plus optional Supabase citizen account persistence |

---

## Repository Architecture

```text
government-services/
├── apps/
│   ├── web/            # Next.js 16 + React 19 + Tailwind CSS v4 frontend (Vercel)
│   └── android/        # Kotlin/Compose shell + 3,397-scheme SQLite bridge (android-app branch)
├── services/
│   └── api/            # FastAPI + SQLAlchemy 2.0 + Alembic + PostgreSQL/pgvector (Render)
├── packages/
│   └── contracts/      # Shared schemas and integration fixtures
├── data/               # Reference scheme CSV source
└── docs/integration/   # Provenance, deployment state, SQL hardening, and runbook
```

### Branch Layout

| Branch | Purpose |
| :--- | :--- |
| `main` / `sarkarseva-v2` | Production web frontend (`apps/web`) and backend API (`services/api`) |
| `android-app` | Hybrid native-accelerated Android application (`apps/android`) with bundled SQLite database |

---

## Application Routes

| Route | Purpose |
| :--- | :--- |
| `/catalogue` | Weighted search, synonym expansion (EN/HI/KN), category & Central/State filters |
| `/catalogue/[slug]` | Structured benefits, eligibility criteria, application guidance, portal links, and checklists |
| `/assistant` | Extractive Q&A retrieving cited scheme excerpts directly from imported records |
| `/discover` | Guided profile creation & optional voice/text extraction for scheme discovery |
| `/recommendations` | Rule-evaluated scheme matches grouped by eligibility status and missing facts |
| `/dashboard` & `/profile` | Manage saved profile facts and review personalized readiness status |
| `/saved` | Saved reference records and personal document preparation checklists |
| `/privacy`, `/disclaimer`, `/help`, `/guide` | Data handling, provenance guarantees, and step-by-step usage help |

---

## Android App Architecture (`android-app`)

The Android client ([`apps/android`](apps/android)) pairs the production SarkarSeva v2 UI with an **on-device 3,397-scheme SQLite engine** (`assets/sarkarseva_schemes.db`) injected via `WebViewCompat.addDocumentStartJavaScript`:

- **Instant Local Catalogue & Search:** Intercepts `/api/v1/capabilities`, `/api/v1/catalogue`, `/api/v1/catalogue/{slug}`, and `/api/v1/assistant` via [`LocalSchemeEngine`](apps/android/app/src/main/java/com/sarkarseva/app/data/local/LocalSchemeEngine.kt) for sub-10ms responses without waiting on API cold starts.
- **Persistent Hindi & Kannada Cache:** Pre-seeded regional translations plus read-through SQLite caching with automatic local fallback.
- **Native Shell Polish:** Edge-to-edge `#FAF9F5` theming, branded Ashoka-wheel splash overlay, Chrome Custom Tabs for external government portals, SPA hardware back navigation, and WebView microphone permission forwarding.

---

## Local Development

### 1. Backend API (`services/api`)

```powershell
cd services/api
uv venv .venv --python 3.12
uv pip install --python .venv/Scripts/python.exe -r requirements-dev.lock
uv pip install --python .venv/Scripts/python.exe --no-deps -e .

# Configure .env from .env.example (choose local SQLite or PostgreSQL URL in RUNBOOK.md)
.venv/Scripts/python.exe -m app.cli.fetch_dataset --output ../../data/schemes/updated_data.csv
.venv/Scripts/python.exe -m app.cli.bootstrap ../../data/schemes/updated_data.csv --create-tables --report ../../docs/integration/dataset-import.json
.venv/Scripts/python.exe -m uvicorn app.main:app --host 127.0.0.1 --port 8000 --reload
```

- Health check: `GET /health` (process liveness) · `GET /ready` (database & catalogue count verification).

### 2. Web Frontend (`apps/web`)

```powershell
cd apps/web
npm ci
# Copy .env.example to .env.local (mode=live; leave optional Supabase keys blank for local reference mode)
npm run dev -- --port 3000
```

Open **`http://127.0.0.1:3000`**.

### 3. Android APK (`apps/android`)

```powershell
cd apps/android
.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon
```

Output APK is generated at `apps/android/app/build/outputs/apk/debug/app-debug.apk`.

---

## Optional Providers & Security Boundaries

- **Zero-Key Core:** Catalogue browsing, search, checklists, manual profile entry, and rule matching require **no** AI API keys or user accounts.
- **Connected Providers:** Optional **Supabase Auth** (account profile restoration), **Groq** (profile fact extraction & translation), and **Sarvam AI** (speech capture), with **Gemini** supported as an alternative extractor.
- **Secret Isolation:** Provider credentials live strictly in server environment variables (`services/api`) — never exposed to browser builds or committed to version control.
- **Abuse Controls:** Per-process budgets enforce `20` extraction requests/min and `30` speech requests/min; add shared Redis/gateway rate limiting before scaling beyond a single worker.

---

## Provenance, Attribution & Docs

Built by integrating [SarkarSeva](https://github.com/satvikpandurangi/sarkarseva) and [Yojana Saathi](https://github.com/aryanbudke/Yojana-Saathi). Hosted across **Vercel** (`apps/web`), **Render** (`services/api`), and **Supabase PostgreSQL / pgvector**.

<details>
<summary><strong>Documentation & Verification Links</strong></summary>

- [Integration Runbook](docs/integration/RUNBOOK.md) — Environment setup, migrations, and local commands
- [Data Provenance](docs/integration/DATA_PROVENANCE.md) — Dataset lineage, verification boundaries, and schema notes
- [Hosted Database Handoff](docs/integration/HOSTED-DATABASE.md) — Supabase setup, role hardening, and bootstrap SQL
- [Mobile Release Notes (v2.0.3)](docs/integration/MOBILE-V2.0.3.md) — Touch/layout verification across Android Chromium & iPhone WebKit
- [Release Notes (v2.0)](docs/integration/RELEASE-V2.md) & [Fixes (v2.0.2)](docs/integration/FIXES-V2.0.2.md)
- [Deployment State](docs/integration/deployment-state.json) & [Integration Progress](docs/integration/PROGRESS.md)

</details>
