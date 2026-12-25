# Mobile app (Flutter, Android)

Decisions: ADR-1, ADR-4, ADR-9, ADR-11, ADR-17, ADR-18 in `docs/05`. Prototype: `docs/prototype/mobile.html`, screenshots `m01`-`m12`.

## Stack (fixed)
Riverpod (no code generation at the start), dio, flutter_secure_storage, geolocator, go_router.
Fallback if Riverpod slows development: Provider (needs a superseding ADR).

## Architecture
- Layers: `presentation/` (screens, widgets) -> `state/` (Riverpod providers and notifiers)
  -> `data/` (repositories, dio API client, location service). Widgets never call dio or geolocator directly.
- The app only reads location (lat, lon, accuracy) and sends it; the server decides the status.
  The UI shows ACCEPTED / REJECTED / NEEDS_REVIEW from the response.
- Location is read only at check-in/out (NFR-05). No continuous or background tracking in MVP.
- Each check-in/out has a unique request ID; retry reuses it (FR-17).
- No persistent offline queue (ADR-11): on GPS or network error show a clear message and keep a
  retry button on screen (FR-19); the server time at arrival is the registration time (FR-16).
- Tokens in flutter_secure_storage; a dio interceptor refreshes the access token once on 401 (ADR-9).
  Never start a second refresh in parallel: use `AuthRepository.refresh()` (ADR-17).
- Riverpod 2: read `valueOrNull`, not `value`: `value` of a failed `AsyncValue` throws.
- Check-in in at most 3 taps after login (NFR-10).

## Clean code
- User-visible texts only in `presentation/strings.dart` (English).
- Immutable models; JSON mapping only in `data/`.
- `dart format` and `dart analyze` clean before a PR.
- Config (base URL, FCM) from build-time environment; no keys in the repository (NFR-04).

## Testing
- Unit tests: repositories, JSON mapping, notifiers (with provider overrides).
- Widget tests for check-in states: idle, accepted, needs review, rejected, GPS error.
- Manual test on physical Android devices; GPS accuracy results go to the spike / evaluation docs.

## Open (decide after the spike, record as ADR)
- Background execution and FCM for presence checks: after the Android background location spike.
- List of physical test devices: from the GPS accuracy task.

## Do not
- Calculate working time or decide geofence results on the device; device time is not trusted.
- Request background location permission in MVP. No iOS-specific work.
