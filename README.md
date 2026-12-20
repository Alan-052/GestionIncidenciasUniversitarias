# University Incident Management App

Native Android application built with **Kotlin** and **Jetpack Compose** for reporting, locating, managing, and tracking incidents across university facilities. Designed with a layered **MVVM** architecture and an **Offline-First** persistence strategy combining **Room** and **Firebase**.

## Key Features

- **Offline-First Sync:** Reads and writes locally to Room (`SQLite`) first using sync control flags (`isSynced`, `remoteId`), automatically reconciling with Cloud Firestore when network connectivity and an active session are available.
- **Role-Based Access Control (RBAC):** Supports four roles (`SUPERADMIN`, `COORDINATOR`, `WORKER`, `REPORTER`) with account status (`isActive`) and delegated permissions (`canManageCatalog`, `canCreateWorkers`) enforced across UI navigation and ViewModels.
- **Hybrid Location Selection:** Combines a spatial hierarchy (Faculty → Building → Floor → Space / Exterior Zone), QR code scanning/generation, and GPS coordinates rendered on **OpenStreetMap (OSMDroid)**.
- **Media Evidence & Security:** Captures and attaches photographic evidence (via `FileProvider` with secure temporary URIs) and video evidence validated between **5 and 15 seconds**.
- **Auditable Incident Lifecycle:** Enforces valid state transitions (`PENDING` → `UNDER_REVIEW` → `IN_PROGRESS` → `RESOLVED` / `CANCELLED`) via `canTransitionTo` and logs every change in `IncidentHistoryEntry` with user, timestamp, and notes.

## Architecture

Structured under **MVVM** with clear separation of concerns and mapper functions (`toDomain()`, `toEntity()`, `toDto()`):

```text
app/src/main/java/.../
├── ui/       # Jetpack Compose screens (Material 3), AppNav, Theme, ViewModels (StateFlow)
├── domain/   # Pure domain models (User, Incident, LocationSelection) & repository interfaces
├── data/     # Repository implementations, Room (Entities/DAOs), Firebase (Auth/Firestore/DTOs), Mappers
└── core/     # Utilities (LocationHelper, Base64ImageConverter, LocalVideoEvidence)
```
## Tech Stack
- Language & UI: Kotlin, Jetpack Compose, Material Design 3, Navigation Compose
- Architecture & Async: MVVM, Kotlin Coroutines, StateFlow / Flow
- Local Persistence: Room (SQLite)
- Backend / Cloud: Firebase Authentication, Cloud Firestore
- Maps & Media: OSMDroid (OpenStreetMap), QR Scanning/Generation, Android FileProvider
## Permissions Used
- INTERNET & ACCESS_NETWORK_STATE — Firebase sync, authentication, and OSM tile loading.
- ACCESS_FINE_LOCATION / ACCESS_COARSE_LOCATION — GPS reference for outdoor zones and maps.
- CAMERA (required="false") — QR code scanning and photo/video evidence capture.

## Getting Started
- Clone the repository:
- git clone [https://github.com/Alan-052/GestionIncidenciasUniversitarias.git](https://github.com/Alan-052/GestionIncidenciasUniversitarias.git)
- Open the project in Android Studio.
- Configure your own Firebase project (Authentication + Cloud Firestore) and add your google-services.json inside app/.
- Sync Gradle and run on an emulator or physical Android device (API 29+ recommended for Scoped Storage / FileProvider testing).
## Note
Developed as a practical academic project for Programación aplicada a Sistemas de cómputo móvil (CU UAEMéx Tianguistenco, 2026). Sensitive configuration files and credentials are excluded from this repository.
