# Plan wdrożenia — Starlinkee Android

Data: 2026-06-08  
Autor: starlinkee

---

## Cel projektu

Aplikacja Android dla pracowników. Pracownik skanuje/wpisuje numer płytki → przykłada telefon do chipa NFC → aplikacja atomowo zapisuje UID chipa w bazie danych i wpisuje URL na chip.

---

## Faza 1 — Backend (starlinkee-v2)

### 1.1 Migracja bazy danych Supabase

Dodać trzy kolumny do tabeli `plates`:

```sql
ALTER TABLE plates
  ADD COLUMN nfc_uid        text unique,
  ADD COLUMN nfc_assigned_at timestamptz,
  ADD COLUMN nfc_assigned_by text;
```

Zastosować migrację przez panel Supabase lub CLI (`supabase db push`).

### 1.2 Endpoint GET /api/mobile/plates/[plate_number]

Plik: `app/api/mobile/plates/[plate_number]/route.ts`

- Weryfikacja nagłówka `X-Mobile-Key`
- Zwraca `plate_number`, `nfc_uid`, `subscription_id`, `plate_language`
- 401 gdy klucz niepoprawny, 404 gdy płytka nie istnieje

### 1.3 Endpoint POST /api/mobile/plates/assign-nfc

Plik: `app/api/mobile/plates/assign-nfc/route.ts`

- Weryfikacja nagłówka `X-Mobile-Key`
- Body: `{ plate_number, nfc_uid, idempotency_key }`
- Logika idempotentności: jeśli ta sama para `(plate_number, idempotency_key)` już istnieje → zwróć ten sam `nfc_url` bez błędu
- Atomowo zapisuje `nfc_uid`, `nfc_assigned_at`, `nfc_assigned_by` w bazie
- 200 z `{ nfc_url }`, 409 gdy UID zajęty, 422 gdy płytka nie istnieje, 401 gdy zły klucz

### 1.4 Klucz API dla aplikacji mobilnej

W panelu admina dodać możliwość generowania klucza `X-Mobile-Key` (lub na razie klucz hardcoded w `.env`).

---

## Faza 2 — Aplikacja Android

### 2.1 Konfiguracja projektu

- Nowy projekt Android Studio: Kotlin + Jetpack Compose
- Min SDK: 26 (Android 8.0)
- Package: `com.starlinkee.android`

**`build.gradle` (app)** — zależności:
```groovy
implementation "com.squareup.retrofit2:retrofit:2.9.0"
implementation "com.squareup.retrofit2:converter-gson:2.9.0"
implementation "com.squareup.okhttp3:logging-interceptor:4.12.0"
implementation "androidx.compose.material3:material3:1.2.0"
implementation "androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0"
```

**BuildConfig** — adresy per wariant:
```groovy
buildTypes {
    debug {
        buildConfigField "String", "API_BASE_URL", '"https://<ngrok-lub-lokalny-tunel>.ngrok.io/"'
    }
    release {
        buildConfigField "String", "API_BASE_URL", '"https://starlinkee.com/"'
    }
}
```

### 2.2 AndroidManifest.xml

```xml
<uses-permission android:name="android.permission.NFC" />
<uses-permission android:name="android.permission.INTERNET" />
<uses-feature android:name="android.hardware.nfc" android:required="true" />
```

Activity: `android:launchMode="singleTop"` (wymagane dla `onNewIntent` przy NFC).

### 2.3 Warstwa danych

**`data/ApiService.kt`** — interfejs Retrofit:
- `GET plates/{plate_number}` → `PlateResponse`
- `POST plates/assign-nfc` → `AssignNfcResponse`

**`data/PlateRepository.kt`** — logika biznesowa:
- `verifyPlate(plateNumber)` — wołaj GET, mapuj odpowiedzi
- `assignNfc(plateNumber, nfcUid, idempotencyKey)` — wołaj POST

Klucz API pobierany z `SharedPreferences` i przekazywany przez OkHttp interceptor.

### 2.4 UI — ekran główny (PlateScreen.kt)

Komponenty:
1. **Pole tekstowe** — numer płytki (6 znaków, auto-uppercase)
2. **Wskaźnik statusu** — "Płytka znaleziona" / "Nie znaleziono" / "Już otagowana" / ładowanie
3. **Przycisk CTA** — "Przyłóż chip NFC" (aktywny tylko gdy płytka zweryfikowana)
4. **Wynik** — zielony checkmark (sukces) lub komunikat błędu

Stany ViewModel:
```
Idle → Verifying → PlateFound / PlateNotFound / AlreadyTagged
PlateFound → WaitingForNfc → Assigning → Success / Error
```

### 2.5 UI — ekran ustawień (SettingsScreen.kt)

- Jedno pole tekstowe: klucz API (`X-Mobile-Key`)
- Przycisk "Zapisz" → `SharedPreferences`
- Dostępny z menu górnego paska

### 2.6 MainActivity.kt

- Inicjalizacja `NfcAdapter`
- `onResume` / `onPause` — `enableForegroundDispatch` / `disableForegroundDispatch`
- `onNewIntent` — odbiera intent z chipem, przekazuje `Tag` do ViewModel
- Nawigacja Compose między `PlateScreen` i `SettingsScreen`

### 2.7 Logika zapisu NFC

```kotlin
fun writeNdefUrl(tag: Tag, url: String) {
    val ndefUri = NdefRecord.createUri(url)
    val ndefMessage = NdefMessage(arrayOf(ndefUri))
    val ndef = Ndef.get(tag) ?: throw IOException("Tag does not support NDEF")
    ndef.connect()
    try {
        ndef.writeNdefMessage(ndefMessage)
    } finally {
        ndef.close()
    }
}
```

Kolejność (atomowość):
1. POST assign-nfc → 200 OK
2. Zapis NDEF na chip
3. Wyświetl sukces

---

## Faza 3 — Dystrybucja (GitHub Actions + GitHub Releases)

### 3.1 Plik workflow `.github/workflows/build.yml`

```yaml
name: Build APK
on:
  push:
    branches: [main]

jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          java-version: '17'
          distribution: 'temurin'
      - name: Build release APK
        run: ./gradlew assembleRelease
      - name: Upload APK as artifact
        uses: actions/upload-artifact@v4
        with:
          name: starlinkee-release
          path: app/build/outputs/apk/release/*.apk
```

### 3.2 Podpisywanie APK (Release)

- Wygenerować keystore: `keytool -genkey -v -keystore starlinkee.jks ...`
- Zapisać jako GitHub Secret (`KEYSTORE_BASE64`, `KEY_ALIAS`, `KEY_PASSWORD`, `STORE_PASSWORD`)
- Dodać krok podpisywania do workflow

### 3.3 Instalacja na urządzeniach

Opcja A (najprostsza): GitHub Releases — CI uploaduje APK, pracownicy pobierają link.  
Opcja B: Firebase App Distribution — automatyczne powiadomienia email.  
Opcja C: Telegram / Google Drive — doraźne wysłanie pliku.

Wymaganie jednorazowe na telefonie: **Zezwól na instalację z nieznanych źródeł**.

---

## Kolejność implementacji (sugerowana)

| Krok | Co | Gdzie |
|------|----|-------|
| 1 | Migracja SQL (3 kolumny) | Supabase |
| 2 | Endpoint GET `/api/mobile/plates/[plate_number]` | starlinkee-v2 |
| 3 | Endpoint POST `/api/mobile/plates/assign-nfc` | starlinkee-v2 |
| 4 | Projekt Android + konfiguracja Gradle | starlinkee-android |
| 5 | `ApiService.kt` + `PlateRepository.kt` | starlinkee-android |
| 6 | `SettingsScreen.kt` (klucz API) | starlinkee-android |
| 7 | `PlateScreen.kt` + ViewModel | starlinkee-android |
| 8 | `MainActivity.kt` + NFC dispatch | starlinkee-android |
| 9 | Testy end-to-end na fizycznym telefonie | - |
| 10 | GitHub Actions workflow + dystrybucja APK | GitHub |

---

## Poza zakresem MVP

- Tryb offline / kolejka w tle
- Lista wszystkich płytek (panel webowy)
- Zarządzanie klientami
- Ekran logowania
- Google Play Store
