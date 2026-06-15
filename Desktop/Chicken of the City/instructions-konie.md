# System Rezerwacji Zajęć Jeździeckich - Dokumentacja Techniczna (v1.1)

Dokumentacja opisuje architekturę i stos technologiczny aplikacji typu **Custom Booking System** dla szkółki jeździeckiej, opartej na modelu **Serverless Headless z bazą danych**.

---

## Kontekst projektu

Aplikacja powstała jako następny projekt po systemie zamówień restauracyjnych (Chicken of the City), zbudowanym na tym samym stacku. Programista zna już Next.js App Router, DatoCMS, Stripe i Vercel — nowym elementem jest **Supabase** jako baza danych do obsługi rezerwacji oraz **Retool** jako panel admina / CRM dla właściciela stajni.

### Model wdrożenia: Szablon wieloklientowy (Opcja B)

Kod aplikacji jest **jednym repozytorium-szablonem**, które można wdrożyć wielokrotnie dla różnych klientów (różnych stajni). Każdy klient dostaje **w pełni izolowane, własne środowisko**:

| Zasób | Każdy klient ma własny |
| :--- | :--- |
| Repozytorium GitHub | Fork/kopia szablonu |
| Projekt DatoCMS | Osobne konto lub projekt |
| Projekt Supabase | Osobna baza danych |
| Konto Stripe | Klienta (lub subkonto Connect) |
| Deployment Vercel | Osobny projekt, własna domena |
| Panel Retool | Osobny workspace |

**Wdrożenie nowego klienta** sprowadza się do:
1. Skopiowania repozytorium
2. Założenia projektów w DatoCMS, Supabase, Stripe, Vercel, Retool
3. Uzupełnienia zmiennych środowiskowych (`.env.local` + Vercel)
4. Uruchomienia migracji SQL w Supabase
5. Konfiguracji Retool pod nową bazę

Czas wdrożenia kolejnego klienta (po pierwszym): **kilka godzin**, nie tygodni.

---

## 🏗️ 1. Stos Technologiczny (Tech Stack)

| Warstwa | Technologia | Wykorzystanie |
| :--- | :--- | :--- |
| **Frontend** | **Next.js (App Router)** | Silnik aplikacji, renderowanie hybrydowe (SSG/SSR/ISR) |
| **Stylizacja** | **Tailwind CSS** | System komponentów wizualnych i responsywność |
| **Treści statyczne** | **DatoCMS** | Konie, instruktorzy, typy zajęć, ceny — edytowane przez klienta |
| **Baza danych** | **Supabase (PostgreSQL)** | Rezerwacje, dostępność slotów, konta użytkowników |
| **Panel admina / CRM** | **Retool** | Zarządzanie klientami i rezerwacjami przez stajnię (free tier) |
| **Płatności** | **Stripe (Checkout)** | Opłaty za zajęcia (BLIK, Karty, Apple/Google Pay) |
| **E-maile** | **Resend.com** | Potwierdzenia rezerwacji, przypomnienia, powiadomienia o anulowaniu |
| **Hosting & CI/CD** | **Vercel** | Globalna CDN, automatyczne wdrożenia z GitHuba |
| **Repozytorium** | **GitHub** | Kontrola wersji |

---

## 📊 2. Architektura Danych

### DatoCMS — treści zarządzane przez klienta (statyczne)

Klient edytuje te dane samodzielnie przez panel DatoCMS, bez ingerencji w kod.

**Modele kolekcji (wiele wpisów):**
- **Konie:** (Imię, Zdjęcie, Rasa, Opis, Poziom trudności, Czy aktywny)
- **Instruktorzy:** (Imię i nazwisko, Zdjęcie, Bio, Specjalizacja)
- **Typy zajęć:** (Nazwa, Opis, Czas trwania w minutach, Cena, Max. uczestników, Poziom trudności, Zdjęcie)

**Modele pojedyncze (konfiguracja globalna):**
- **Info o stajni:** (Nazwa, Adres, Telefon, E-mail, Godziny otwarcia)
- **Polityka anulowania:** (Liczba godzin przed zajęciami, po której anulowanie jest bezpłatne — np. 24)
- **Ustawienia SEO:** (Meta title, Meta description, Favicon)

---

### Supabase — dane dynamiczne (rezerwacje i użytkownicy)

Zarządzane automatycznie przez aplikację. Klient zarządza nimi przez Retool, nie przez Supabase Dashboard.

**Tabele:**

```sql
-- Sloty zajęć (harmonogram)
slots (
  id uuid PRIMARY KEY,
  class_type_id text,        -- ID typu zajęć z DatoCMS
  instructor_id text,        -- ID instruktora z DatoCMS
  horse_id text,             -- ID konia z DatoCMS
  starts_at timestamptz,     -- Data i godzina rozpoczęcia
  spots_total int,           -- Łączna liczba miejsc
  spots_taken int DEFAULT 0, -- Zajęte miejsca
  is_cancelled bool DEFAULT false
)

-- Rezerwacje
bookings (
  id uuid PRIMARY KEY,
  slot_id uuid REFERENCES slots(id),
  user_id uuid REFERENCES auth.users(id),
  status text,               -- 'pending' | 'confirmed' | 'cancelled'
  cancelled_by text,         -- 'client' | 'stable' | null
  cancelled_at timestamptz,
  refund_status text,        -- 'none' | 'full' | 'refused'
  stripe_session_id text,
  stripe_payment_intent_id text,
  notes text,                -- notatki pracownika stajni (widoczne w Retool)
  created_at timestamptz DEFAULT now()
)

-- Profile użytkowników
profiles (
  id uuid REFERENCES auth.users(id) PRIMARY KEY,
  full_name text,
  phone text,
  notes text,                -- notatki CRM np. "alergia na siano", "tylko Kasztan"
  created_at timestamptz DEFAULT now()
)
```

---

## 💳 3. System Płatności (Stripe)

Identyczny model jak w projekcie restauracyjnym — **Stripe Checkout**.

- **Metody płatności:** BLIK (priorytet), Karty płatnicze, Apple/Google Pay
- **Kwota:** pobierana z DatoCMS (cena typu zajęć) i przesyłana do Stripe przy inicjalizacji sesji
- **Po płatności:** Stripe Webhook → `booking.status = confirmed`, `slot.spots_taken++` → e-mail przez Resend
- **Zwroty:** obsługiwane przez Stripe Refund API wywoływane z API route Next.js

---

## 🔄 4. Przepływ Rezerwacji

1. **Przeglądanie:** Użytkownik wybiera typ zajęć (dane z DatoCMS, SSG)
2. **Wybór terminu:** Użytkownik wybiera dostępny slot z kalendarza (dane z Supabase, SSR)
3. **Logowanie:** Użytkownik loguje się lub zakłada konto (Supabase Auth)
4. **Płatność:** Przekierowanie do Stripe Checkout
5. **Potwierdzenie:** Webhook Stripe → `booking.status = confirmed`, `slot.spots_taken++`
6. **E-mail:** Resend wysyła potwierdzenie do klienta i powiadomienie do stajni

---

## ❌ 5. Przepływ Anulowania

### Anulowanie przez klienta (self-service)

Klient wchodzi w panel swojego konta → lista rezerwacji → klika "Anuluj".

**Logika w API route (`/api/bookings/cancel`):**

```
IF starts_at - now() > cancellation_hours (z DatoCMS):
  → Stripe Refund API (zwrot 100%)
  → booking.refund_status = 'full'
ELSE:
  → brak zwrotu
  → booking.refund_status = 'refused'

booking.status = 'cancelled'
booking.cancelled_by = 'client'
slot.spots_taken--
Resend → e-mail z potwierdzeniem anulowania (+ info o zwrocie lub jego braku)
```

### Anulowanie przez stajnię (przez Retool)

Pracownik stajni klika "Anuluj" w Retool (np. zajęcia odwołane z powodu choroby konia).

```
→ Stripe Refund API (zwrot 100% zawsze)
→ booking.refund_status = 'full'
→ booking.cancelled_by = 'stable'
→ slot.is_cancelled = true
→ Resend → e-mail przeprosinowy do wszystkich klientów tego slotu
```

---

## 👥 6. Panel Admina i CRM (Retool)

Retool łączy się bezpośrednio z Supabase przez REST API lub PostgreSQL connection.

**Widoki w panelu:**

- **Kalendarz slotów** — podgląd tygodnia, ile miejsc zostało, kto zapisany
- **Lista klientów** — imię, telefon, liczba zajęć, ostatnia wizyta, notatki CRM
- **Historia rezerwacji klienta** — wszystkie wizyty, statusy, płatności
- **Zarządzanie rezerwacją** — ręczne anulowanie z automatycznym zwrotem przez Stripe
- **Eksport CSV** — lista klientów, raport miesięczny

**Kto ma dostęp:** max. 5 użytkowników wewnętrznych (właściciel + pracownicy). Free tier Retool w zupełności wystarcza.

**Klient NIE zarządza przez:** Supabase Dashboard (zbyt techniczny).

---

## 🔑 7. Kluczowe różnice względem projektu restauracyjnego

| Aspekt | Restauracja (Chicken of the City) | Stajnia (ten projekt) |
| :--- | :--- | :--- |
| Dane produktów | DatoCMS | DatoCMS |
| Koszyk | React State + localStorage | Brak koszyka — rezerwacja 1 slotu |
| Stan dostępności | Brak (menu zawsze dostępne) | Supabase — sloty z limitem miejsc |
| Konta użytkowników | Brak | Supabase Auth (wymagane do rezerwacji) |
| Renderowanie | SSG (menu statyczne) | SSG (typy zajęć) + SSR (kalendarz/dostępność) |
| Po płatności | E-mail do restauratora | Webhook → update bazy + e-mail |
| Anulowanie | Brak | Self-service z polityką zwrotów + Stripe Refund API |
| Panel admina | Brak | Retool (CRM + zarządzanie rezerwacjami) |

---

## 💰 8. Analiza Kosztów

| Usługa | Koszt |
| :--- | :--- |
| Vercel (Hobby) | 0 PLN |
| DatoCMS (Community) | 0 PLN (do 300 rekordów) |
| Supabase (Free) | 0 PLN (do 500MB bazy, 50k użytkowników) |
| Retool (Free) | 0 PLN (do 5 użytkowników wewnętrznych) |
| Resend (Free) | 0 PLN (do 3000 e-maili/mc) |
| GitHub (Private) | 0 PLN |
| Stripe | ~1.5% + 1 PLN / transakcja |
| Domena | ~50-100 PLN / rok |

---

## 🛡️ 9. Bezpieczeństwo

- **Row Level Security (RLS):** Supabase — użytkownik widzi tylko swoje rezerwacje
- **Walidacja slotów:** API route sprawdza dostępność przed utworzeniem sesji Stripe (race condition prevention)
- **Walidacja anulowania:** API route weryfikuje że `booking.user_id === zalogowany użytkownik` przed anulowaniem
- **Stripe Webhook Secret:** weryfikacja podpisu każdego webhooka
- **Zmienne środowiskowe:** klucze DatoCMS, Supabase, Stripe, Resend wyłącznie w `.env.local` i Vercel

---

## 📋 10. Zmienne środowiskowe (.env.local)

```
# DatoCMS
DATOCMS_API_TOKEN=

# Supabase
NEXT_PUBLIC_SUPABASE_URL=
NEXT_PUBLIC_SUPABASE_ANON_KEY=
SUPABASE_SERVICE_ROLE_KEY=

# Stripe
STRIPE_SECRET_KEY=
NEXT_PUBLIC_STRIPE_PUBLISHABLE_KEY=
STRIPE_WEBHOOK_SECRET=

# Resend
RESEND_API_KEY=

# App
NEXT_PUBLIC_BASE_URL=
```

---

**Wersja:** 1.1.0
