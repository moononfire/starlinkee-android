# Plan Działania - Chicken of the City

System zamówień online dla restauracji oparty na architekturze Serverless Headless.

---

## Faza 0: Przygotowanie Środowiska

- [ ] Utworzyć repozytorium na GitHub Organizations
- [ ] Założyć konto DatoCMS (plan Community)
- [ ] Założyć konto Stripe i skonfigurować metody płatności (BLIK, karty, Apple/Google Pay)
- [ ] Założyć konto Vercel i połączyć z repozytorium GitHub
- [ ] Kupić i skonfigurować domenę

---

## Faza 1: Inicjalizacja Projektu

- [ ] Zainicjować projekt Next.js (App Router)
- [ ] Zainstalować i skonfigurować Tailwind CSS
- [ ] Skonfigurować strukturę katalogów (`app/`, `components/`, `lib/`, `public/`)
- [ ] Skonfigurować zmienne środowiskowe (`.env.local`) — klucze DatoCMS, Stripe
- [ ] Dodać `.gitignore` i `.env.example`

---

## Faza 2: DatoCMS — Modele Danych

- [ ] Utworzyć model **Kategorie** (Nazwa, Ikona, Kolejność wyświetlania)
- [ ] Utworzyć model **Produkty** (Nazwa, Opis, Cena, Zdjęcie, Kategoria [relacja], Alergeny)
- [ ] Utworzyć model singleton **Info o Restauracji** (Godziny otwarcia, Telefon, Adres, E-mail)
- [ ] Utworzyć model singleton **Ustawienia SEO** (Meta title, Meta description, Favicon)
- [ ] Wypełnić modele przykładowymi danymi (kategorie, produkty, info)
- [ ] Napisać klienta API do DatoCMS (`lib/datocms.ts`) z zapytaniami GraphQL

---

## Faza 3: Frontend — Layout i Strony

- [ ] Zaprojektować i zaimplementować główny layout (`app/layout.tsx`)
  - Nagłówek z logo, nawigacją i przyciskiem koszyka
  - Stopka z danymi kontaktowymi (z DatoCMS)
- [ ] Strona główna (`app/page.tsx`) — hero section, kategorie, wyróżnione produkty
- [ ] Strona menu (`app/menu/page.tsx`) — lista kategorii z produktami (SSG)
- [ ] Komponent karty produktu — zdjęcie, nazwa, opis, cena, alergeny, przycisk "Dodaj"
- [ ] Strona sukcesu (`app/zamowienie/sukces/page.tsx`) — potwierdzenie po płatności
- [ ] Strona anulowania (`app/zamowienie/anulowano/page.tsx`)
- [ ] Responsywność (mobile-first) z Tailwind CSS

---

## Faza 4: Koszyk (React State)

- [ ] Utworzyć kontekst koszyka (`context/CartContext.tsx`)
  - Dodawanie produktu
  - Usuwanie produktu
  - Zmiana ilości
  - Obliczanie sumy
- [ ] Komponent koszyka (drawer/sidebar)
- [ ] Przycisk koszyka w nagłówku z licznikiem produktów
- [ ] Przechowywanie koszyka w `localStorage` (persystencja między odświeżeniami)

---

## Faza 5: Stripe — Płatności

- [ ] Utworzyć API route (`app/api/checkout/route.ts`)
  - Walidacja danych koszyka
  - Tworzenie sesji Stripe Checkout z dynamiczną kwotą
  - Przekierowanie na formularz Stripe
- [ ] Skonfigurować metody płatności w Stripe Dashboard (BLIK priorytet)
- [ ] Skonfigurować Stripe Webhook do powiadomień e-mail
  - Powiadomienie do restauratora (nowe zamówienie)
  - Potwierdzenie dla klienta
- [ ] Obsługa sukcesu i anulowania płatności (redirect URLs)

---

## Faza 6: SEO i Optymalizacja

- [x] Skonfigurować metadata z DatoCMS (tytuł, opis, favicon)
- [x] Dodać `generateMetadata()` w layoutach/stronach
- [x] Optymalizacja obrazów (`next/image` z DatoCMS imgix)
- [x] Dodać `sitemap.xml` i `robots.txt`
- [ ] Przetestować Lighthouse (cel: 90+ we wszystkich kategoriach)

---

## Faza 7: Deployment i Webhook

- [ ] Skonfigurować webhook DatoCMS → Vercel (auto-deploy po publikacji)
- [x] Deploy na Vercel — https://chicken-of-the-city.vercel.app
- [ ] Skonfigurować domenę na Vercel
- [x] Skonfigurować zmienne środowiskowe na Vercel
- [ ] Stripe webhook produkcyjny → `/api/webhook` + STRIPE_WEBHOOK_SECRET
- [ ] Test end-to-end na produkcji (zamówienie → płatność → potwierdzenie)

---

## Faza 8: Testy i Przekazanie

- [ ] Test pełnego flow: przeglądanie menu → koszyk → Stripe → sukces
- [ ] Test responsywności na urządzeniach mobilnych
- [ ] Test aktualizacji treści przez DatoCMS (zmiana ceny → auto-deploy)
- [ ] Przygotować dokumentację dla właściciela restauracji (obsługa DatoCMS)
- [ ] Ownership Transfer — przekazanie kont klientowi (opcjonalnie)

---

## Podsumowanie Kosztów

| Usługa | Koszt |
| :--- | :--- |
| Vercel (Hobby) | 0 PLN |
| DatoCMS (Community) | 0 PLN |
| GitHub (Private) | 0 PLN |
| Stripe | ~1.5% + 1 PLN / transakcja |
| Domena | ~50-100 PLN / rok |
