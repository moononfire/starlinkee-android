# 🍕 System Zamówień Online - Dokumentacja Techniczna (v1.0)

Dokumentacja opisuje architekturę i stos technologiczny nowoczesnej aplikacji typu **Single Restaurant E-commerce**, opartej na modelu **Serverless Headless**.

---

## 🏗️ 1. Stos Technologiczny (Tech Stack)

Zastosowano architekturę odseparowaną (decoupled), co zapewnia maksymalną szybkość ładowania (SEO) oraz zerowe koszty utrzymania serwera.

| Warstwa | Technologia | Wykorzystanie |
| :--- | :--- | :--- |
| **Frontend** | **Next.js (App Router)** | Silnik aplikacji, renderowanie hybrydowe (SSG/SSR). |
| **Stylizacja** | **Tailwind CSS** | System komponentów wizualnych i responsywność. |
| **Zarządzanie Treścią** | **DatoCMS** | Headless CMS dla właściciela (menu, ceny, godziny otwarcia). |
| **Płatności** | **Stripe (Checkout)** | Procesowanie transakcji (BLIK, Karty, Apple/Google Pay). |
| **Hosting & CI/CD** | **Vercel** | Globalna sieć CDN, automatyczne wdrożenia z GitHuba. |
| **Repozytorium** | **GitHub Organizations** | Izolacja kodu klienta w profesjonalnym środowisku agencji. |

---

## 📊 2. Architektura Danych (DatoCMS)

Struktura bazy w DatoCMS została zaprojektowana tak, aby umożliwić edycję treści bez ingerencji w kod źródłowy.

### Modele Kolekcji (Wiele wpisów)
- **Produkty:** (Nazwa, Opis, Cena, Zdjęcie, Kategoria, Alergeny).
- **Kategorie:** (Nazwa, Ikona, Kolejność wyświetlania).

### Modele Pojedyncze (Konfiguracja globalna)
- **Info o Restauracji:** (Godziny otwarcia, Numer telefonu, Adres, E-mail).
- **Ustawienia SEO:** (Meta title, Meta description, Favicon).

---

## 💳 3. System Płatności (Stripe)

System wykorzystuje model **Stripe Checkout**, co zdejmuje z dewelopera odpowiedzialność za bezpieczeństwo danych bankowych (PCI Compliance).

- **Metody płatności:** BLIK (priorytet), Karty płatnicze, Apple/Google Pay.
- **Dynamiczna Kwota:** Kwota przesyłana jest do Stripe w momencie inicjalizacji sesji na podstawie zawartości koszyka w React.
- **Status Zamówienia:** Po udanej transakcji Stripe wysyła powiadomienie e-mail do restauratora i klienta.

---

## 🔄 4. Przepływ Pracy (Workflow)

1. **Aktualizacja Treści:** Właściciel zmienia cenę pizzy w DatoCMS i klika "Publish".
2. **Budowanie (Deploy):** Webhook z DatoCMS uderza do Vercel, inicjując nowy "Build".
3. **Statyczna Generacja:** Next.js pobiera nowe dane i generuje gotowe pliki HTML (SSG).
4. **Interakcja Klienta:** Użytkownik przegląda menu, dodaje produkty do koszyka (React State).
5. **Finalizacja:** Klient zostaje przekierowany do bezpiecznego formularza Stripe.

---

## 💰 5. Analiza Kosztów (Opłacalność)

System został zaprojektowany pod model **Zero-Cost Maintenance** (brak stałych opłat serwerowych).

* **Vercel (Hobby Plan):** 0 PLN (do 100GB transferu/mc).
* **DatoCMS (Community):** 0 PLN (do 300 rekordów - zapas na lata).
* **GitHub (Private):** 0 PLN (w ramach darmowej organizacji).
* **Stripe:** Prowizja wyłącznie od faktycznej sprzedaży (ok. 1.5% + 1 PLN za transakcję).
* **Domena:** Jedyny stały koszt klienta (ok. 50-100 PLN rocznie).

---

## 🛡️ 6. Bezpieczeństwo i Skalowalność

- **Brak SQL:** Wykorzystanie CMS-a przez API eliminuje ryzyko ataków typu SQL Injection.
- **Serverless:** Brak fizycznego serwera oznacza brak konieczności aktualizacji systemów Linux/Nginx i ochrony przed DDoS (Vercel dba o to automatycznie).
- **Transfer:** Projekt można w każdej chwili przenieść na własne konto klienta (Ownership Transfer).

---

**Autor:** [Twoje Imię / Nazwa Studia]
**Wersja:** 1.0.0