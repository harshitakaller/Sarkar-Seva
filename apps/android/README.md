# SarkarSeva Android App

Native Kotlin + Jetpack Compose Android application for **SarkarSeva**, connected directly to the production PostgreSQL-backed citizen auth service and scheme matching API.

## Architecture
Clean Architecture inside `apps/android/app/src/main/java/com/sarkarseva/app/`:
- `core/` — Multilingual copy (`EN` / `HI` / `KN`), Indian States/UTs (`36`), scheme categories (`16`), and typed API exceptions.
- `domain/` — Pure Kotlin models (`UserAccount`, `ProfileFacts`, `CatalogueDetail`, `SchemeMatch`, `NextQuestion`, `AssistantResponse`, `GuidanceResponse`, `SavedSchemeItem`) and repository contracts.
- `data/` — OkHttp + `kotlinx.serialization` client with Render cold-start recovery (`ApiHttpClient`), PostgreSQL-synced auth/profile repository (`AuthRepositoryImpl`), live catalogue & assistant repository (`SchemeRepositoryImpl`), deterministic matching repository (`MatchingRepositoryImpl`), and persistent saved schemes store (`SavedSchemesRepositoryImpl`).
- `ui/` — Material 3 theme, navigation shell, and screens (`HomeScreen`, `BrowseScreen`, `SchemeDetailScreen`, `DiscoverScreen`, `MatchesScreen`, `SavedScreen`, `AssistantSheet`, `AccountAuthDialog`, `GuidanceDialog`).

## Build & Run
From `apps/android`:
```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
```
- **Debug APK**: `app/build/outputs/apk/debug/app-debug.apk`
- **Live end-to-end backend test**:
```powershell
.\gradlew.bat testDebugUnitTest "-DrunLive=true" --tests "*.LiveBackendIntegrationTest"
```
