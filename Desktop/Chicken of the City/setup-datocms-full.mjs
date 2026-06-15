/**
 * setup-datocms-full.mjs
 *
 * Kompleksowy skrypt inicjalizacyjny dla DatoCMS.
 * Tworzy wszystkie modele, pola i przykładowe dane (3 produkty).
 * Bezpieczny do wielokrotnego uruchamiania — pomija istniejące modele/pola.
 *
 * Uruchomienie (z katalogu chicken-of-the-city/):
 *   node ../setup-datocms-full.mjs
 *
 * Wymagane zmienne w .env.local:
 *   DATOCMS_FULL_ACCESS_API_TOKEN=...
 */

import { buildClient } from '@datocms/cma-client-node';
import { readFileSync, existsSync } from 'fs';
import { resolve, dirname } from 'path';
import { fileURLToPath } from 'url';

// --- Resolve .env.local (szukaj w katalogu skryptu i CWD) ---
const __dir = dirname(fileURLToPath(import.meta.url));
const envPaths = [
  resolve(process.cwd(), '.env.local'),
  resolve(__dir, 'chicken-of-the-city', '.env.local'),
];
const envPath = envPaths.find(existsSync);
if (!envPath) {
  console.error('Nie znaleziono .env.local. Uruchom skrypt z katalogu chicken-of-the-city/');
  process.exit(1);
}
const env = readFileSync(envPath, 'utf-8');
const token = env.match(/DATOCMS_FULL_ACCESS_API_TOKEN=(.+)/)?.[1]?.trim();
if (!token) {
  console.error('Brak DATOCMS_FULL_ACCESS_API_TOKEN w .env.local');
  process.exit(1);
}

const client = buildClient({ apiToken: token });

// --- Helpers ---
async function getOrCreateModel(apiKey, createFn) {
  const allTypes = await client.itemTypes.list();
  const existing = allTypes.find(t => t.api_key === apiKey);
  if (existing) {
    console.log(`  Model "${apiKey}" już istnieje — pomijam tworzenie.`);
    return existing;
  }
  const model = await createFn();
  console.log(`  Model "${apiKey}" utworzony.`);
  return model;
}

async function ensureField(modelId, apiKey, createFn) {
  const fields = await client.fields.list(modelId);
  if (fields.find(f => f.api_key === apiKey)) {
    console.log(`    Pole "${apiKey}" już istnieje — pomijam.`);
    return;
  }
  await createFn();
  console.log(`    Pole "${apiKey}" dodane.`);
}

// ============================================================
// MODELE
// ============================================================

async function setupCategory() {
  console.log('\n[1/6] Category');
  const allTypes = await client.itemTypes.list();
  const existing = allTypes.find(t => t.api_key === 'category');
  if (existing) {
    console.log('  Model "category" już istnieje — pomijam.');
    return existing;
  }
  const model = await client.itemTypes.create({
    name: 'Category',
    api_key: 'category',
    singleton: false,
    all_locales_required: true,
    draft_mode_active: false,
  });
  await client.fields.create(model.id, {
    label: 'Name', api_key: 'name', field_type: 'string',
    validators: { required: {} },
    appearance: { editor: 'single_line', parameters: { heading: false }, addons: [] },
  });
  await client.fields.create(model.id, {
    label: 'Order', api_key: 'order', field_type: 'integer',
    validators: { required: {} },
    hint: 'Kolejność wyświetlania (rosnąco)',
    appearance: { editor: 'integer', parameters: {}, addons: [] },
  });
  console.log('  Model "category" utworzony.');
  return model;
}

async function setupProduct(categoryModel) {
  console.log('\n[2/6] Product');
  const model = await getOrCreateModel('product', () =>
    client.itemTypes.create({
      name: 'Product', api_key: 'product',
      singleton: false, all_locales_required: true, draft_mode_active: false,
    })
  );

  const fields = [
    {
      label: 'Name', api_key: 'name', field_type: 'string',
      validators: { required: {} },
      appearance: { editor: 'single_line', parameters: { heading: false }, addons: [] },
    },
    {
      label: 'Description', api_key: 'description', field_type: 'text',
      validators: {},
      appearance: { editor: 'textarea', parameters: {}, addons: [] },
    },
    {
      label: 'Price', api_key: 'price', field_type: 'float',
      validators: { required: {} },
      hint: 'Cena w PLN (np. 24.99)',
      appearance: { editor: 'float', parameters: {}, addons: [] },
    },
    {
      label: 'Image', api_key: 'image', field_type: 'file',
      validators: { extension: { extensions: [], predefined_list: 'image' } },
      appearance: { editor: 'file', parameters: {}, addons: [] },
    },
    {
      label: 'Category', api_key: 'category', field_type: 'link',
      validators: { required: {}, item_item_type: { item_types: [categoryModel.id] } },
      appearance: { editor: 'link_select', parameters: {}, addons: [] },
    },
    {
      label: 'Allergens', api_key: 'allergens', field_type: 'string',
      validators: {},
      hint: 'Np. gluten, mleko, jaja (opcjonalne)',
      appearance: { editor: 'single_line', parameters: { heading: false }, addons: [] },
    },
  ];

  for (const f of fields) {
    await ensureField(model.id, f.api_key, () => client.fields.create(model.id, f));
  }
  return model;
}

async function setupRestaurantInfo() {
  console.log('\n[3/6] Restaurant Info');
  const model = await getOrCreateModel('restaurant_info', () =>
    client.itemTypes.create({
      name: 'Restaurant Info', api_key: 'restaurant_info',
      singleton: true, all_locales_required: true, draft_mode_active: false,
    })
  );

  const fields = [
    {
      label: 'Phone', api_key: 'phone', field_type: 'string',
      validators: {},
      appearance: { editor: 'single_line', parameters: { heading: false }, addons: [] },
    },
    {
      label: 'Address', api_key: 'address', field_type: 'string',
      validators: {},
      appearance: { editor: 'single_line', parameters: { heading: false }, addons: [] },
    },
    {
      label: 'Email', api_key: 'email', field_type: 'string',
      validators: {},
      appearance: { editor: 'single_line', parameters: { heading: false }, addons: [] },
    },
    {
      label: 'Opening Hours', api_key: 'opening_hours', field_type: 'text',
      validators: {},
      hint: 'Np. Pn-Pt: 11:00-22:00',
      appearance: { editor: 'textarea', parameters: {}, addons: [] },
    },
    {
      label: 'Minimum Order Amount', api_key: 'minimum_order_amount', field_type: 'float',
      validators: {},
      hint: 'Minimalna kwota zamówienia w PLN. Pozostaw puste aby wyłączyć.',
      appearance: { editor: 'float', parameters: {}, addons: [] },
    },
  ];

  for (const f of fields) {
    await ensureField(model.id, f.api_key, () => client.fields.create(model.id, f));
  }
  return model;
}

async function setupSeoSettings() {
  console.log('\n[4/6] SEO Settings');
  const model = await getOrCreateModel('seo_setting', () =>
    client.itemTypes.create({
      name: 'SEO Settings', api_key: 'seo_setting',
      singleton: true, all_locales_required: true, draft_mode_active: false,
    })
  );

  const fields = [
    {
      label: 'Meta Title', api_key: 'meta_title', field_type: 'string',
      validators: {},
      appearance: { editor: 'single_line', parameters: { heading: false }, addons: [] },
    },
    {
      label: 'Meta Description', api_key: 'meta_description', field_type: 'text',
      validators: {},
      appearance: { editor: 'textarea', parameters: {}, addons: [] },
    },
    {
      label: 'Favicon', api_key: 'favicon', field_type: 'file',
      validators: {},
      appearance: { editor: 'file', parameters: {}, addons: [] },
    },
  ];

  for (const f of fields) {
    await ensureField(model.id, f.api_key, () => client.fields.create(model.id, f));
  }
  return model;
}

async function setupBrandSettings() {
  console.log('\n[5/6] Brand Settings');
  const model = await getOrCreateModel('brand_setting', () =>
    client.itemTypes.create({
      name: 'Brand Settings', api_key: 'brand_setting',
      singleton: true, all_locales_required: true, draft_mode_active: false,
    })
  );

  const fields = [
    { label: 'Restaurant Name',    api_key: 'restaurant_name',    field_type: 'string', required: true,  hint: 'Główna część nazwy (np. "Chicken")' },
    { label: 'Restaurant Tagline', api_key: 'restaurant_tagline', field_type: 'string', required: false, hint: 'Podtytuł (np. "of the City"). Opcjonalne.' },
    { label: 'Hero Label',         api_key: 'hero_label',         field_type: 'string', required: true,  hint: 'Mały tekst nad tytułem hero (np. "Zamów online")' },
    { label: 'Hero Title',         api_key: 'hero_title',         field_type: 'string', required: true,  hint: 'Pierwsza linia tytułu (np. "Najlepszy kurczak")' },
    { label: 'Hero Highlight',     api_key: 'hero_highlight',     field_type: 'string', required: true,  hint: 'Druga linia tytułu — w kolorze marki (np. "w mieście.")' },
    { label: 'Hero Subtitle',      api_key: 'hero_subtitle',      field_type: 'text',   required: true,  hint: 'Opis pod tytułem hero' },
    { label: 'Category Emoji',     api_key: 'category_emoji',     field_type: 'string', required: true,  hint: 'Emoji przy kategoriach (np. 🍗)' },
    { label: 'Brand Color',        api_key: 'brand_color',        field_type: 'string', required: true,  hint: 'Główny kolor marki w hex (np. #f97316)' },
    { label: 'Secondary Color',    api_key: 'secondary_color',    field_type: 'string', required: false, hint: 'Drugi kolor w hex (np. #1d4ed8). Używany do akcentów.' },
  ];

  for (const f of fields) {
    await ensureField(model.id, f.api_key, () =>
      client.fields.create(model.id, {
        label: f.label, api_key: f.api_key, field_type: f.field_type,
        validators: f.required ? { required: {} } : {},
        hint: f.hint,
        appearance: {
          editor: f.field_type === 'text' ? 'textarea' : 'single_line',
          parameters: f.field_type === 'string' ? { heading: false } : {},
          addons: [],
        },
      })
    );
  }
  return model;
}

async function setupEmailSettings() {
  console.log('\n[6/6] Email Settings');
  const model = await getOrCreateModel('email_setting', () =>
    client.itemTypes.create({
      name: 'Email Settings', api_key: 'email_setting',
      singleton: true, all_locales_required: true, draft_mode_active: false,
    })
  );

  const fields = [
    {
      label: 'Owner Subject', api_key: 'owner_subject', field_type: 'string',
      hint: 'Temat maila do właściciela. Zmienne: {amount}, {name}, {orderId}',
    },
    {
      label: 'Owner Body', api_key: 'owner_body', field_type: 'text',
      hint: 'Treść maila do właściciela. Zmienne: {name}, {email}, {amount}, {orderId}, {items}, {notes}',
    },
    {
      label: 'Customer Subject', api_key: 'customer_subject', field_type: 'string',
      hint: 'Temat maila do klienta. Zmienne: {amount}, {name}, {orderId}',
    },
    {
      label: 'Customer Body', api_key: 'customer_body', field_type: 'text',
      hint: 'Treść maila do klienta. Zmienne: {name}, {amount}, {orderId}, {items}',
    },
  ];

  for (const f of fields) {
    await ensureField(model.id, f.api_key, () =>
      client.fields.create(model.id, {
        label: f.label, api_key: f.api_key, field_type: f.field_type,
        validators: { required: {} },
        hint: f.hint,
        appearance: {
          editor: f.field_type === 'text' ? 'textarea' : 'single_line',
          parameters: f.field_type === 'string' ? { heading: false } : {},
          addons: [],
        },
      })
    );
  }
  return model;
}

// ============================================================
// DANE PRZYKŁADOWE
// ============================================================

async function seedData(categoryModel, productModel, restaurantInfoModel, seoModel, brandModel, emailModel) {
  console.log('\n--- Sprawdzam istniejące dane ---');

  // Kategorie (tylko jeśli brak)
  const existingItems = await client.items.list({ filter: { type: 'category' } });
  if (existingItems.length > 0) {
    console.log(`Kategorie już istnieją (${existingItems.length} szt.) — pomijam seeding.`);
    return;
  }

  console.log('Brak danych — dodaję przykładowe...\n');

  // 2 kategorie
  const cat1 = await client.items.create({
    item_type: { type: 'item_type', id: categoryModel.id },
    name: 'Dania główne', order: 1,
  });
  const cat2 = await client.items.create({
    item_type: { type: 'item_type', id: categoryModel.id },
    name: 'Napoje', order: 2,
  });
  console.log('Kategorie: Dania główne, Napoje');

  // 3 przykładowe produkty (bez zdjęć)
  const products = [
    { name: 'Classic Burger', description: 'Soczysta wołowina, sałata, pomidor, sos własny.', price: 24.99, allergens: 'gluten, mleko, jaja', category: cat1.id },
    { name: 'Spicy Wings (6 szt.)', description: 'Chrupiące skrzydełka w pikantnym sosie.', price: 22.99, allergens: 'gluten, soja', category: cat1.id },
    { name: 'Lemoniada', description: 'Świeża lemoniada miętowa 0.5L.', price: 9.99, allergens: '', category: cat2.id },
  ];
  for (const p of products) {
    await client.items.create({
      item_type: { type: 'item_type', id: productModel.id },
      name: p.name, description: p.description, price: p.price,
      allergens: p.allergens, category: p.category,
    });
    console.log(`Produkt: ${p.name}`);
  }

  // Restaurant Info
  const existingInfo = await client.items.list({ filter: { type: 'restaurant_info' } });
  if (existingInfo.length === 0) {
    await client.items.create({
      item_type: { type: 'item_type', id: restaurantInfoModel.id },
      phone: '+48 123 456 789',
      address: 'ul. Przykładowa 1, 00-001 Warszawa',
      email: 'kontakt@restauracja.pl',
      opening_hours: 'Pn-Pt: 11:00-22:00\nSb-Nd: 12:00-23:00',
      // minimum_order_amount: pozostaw puste (null) — ustaw w panelu DatoCMS gdy potrzebne
    });
    console.log('Restaurant Info OK');
  }

  // SEO Settings
  const existingSeo = await client.items.list({ filter: { type: 'seo_setting' } });
  if (existingSeo.length === 0) {
    await client.items.create({
      item_type: { type: 'item_type', id: seoModel.id },
      meta_title: 'Restauracja – Zamów online',
      meta_description: 'Zamów online. Szybka dostawa, płatność BLIK i kartą.',
    });
    console.log('SEO Settings OK');
  }

  // Brand Settings
  const existingBrand = await client.items.list({ filter: { type: 'brand_setting' } });
  if (existingBrand.length === 0) {
    const brandRecord = await client.items.create({
      item_type: { type: 'item_type', id: brandModel.id },
      restaurant_name: 'Restauracja',
      restaurant_tagline: 'Zamów online',
      hero_label: 'Zamów online',
      hero_title: 'Najlepsze jedzenie',
      hero_highlight: 'w mieście.',
      hero_subtitle: 'Świeże składniki, wyjątkowe smaki. Zamów teraz i odbierz gotowe danie.',
      category_emoji: '🍽️',
      brand_color: '#f97316',
      secondary_color: '#1d4ed8',
    });
    await client.items.publish(brandRecord.id);
    console.log('Brand Settings OK (opublikowany)');
  }

  // Email Settings
  const existingEmail = await client.items.list({ filter: { type: 'email_setting' } });
  if (existingEmail.length === 0) {
    await client.items.create({
      item_type: { type: 'item_type', id: emailModel.id },
      owner_subject: 'Nowe zamówienie — {amount} PLN',
      owner_body: `Nowe zamówienie od: {name} <{email}>\nKwota: {amount} PLN\nNr zamówienia: {orderId}\n\nPozycje:\n{items}\n\nUwagi:\n{notes}`,
      customer_subject: 'Dziękujemy za zamówienie! — {amount} PLN',
      customer_body: `Cześć {name},\n\nDziękujemy za zamówienie!\n\nPodsumowanie:\n{items}\n\nŁączna kwota: {amount} PLN\nNr zamówienia: {orderId}\n\nDo zobaczenia!`,
    });
    console.log('Email Settings OK');
  }
}

// ============================================================
// MAIN
// ============================================================

async function main() {
  console.log('=== Setup DatoCMS — Chicken of the City ===\n');
  console.log('Tworzę modele...');

  const categoryModel      = await setupCategory();
  const productModel       = await setupProduct(categoryModel);
  const restaurantInfoModel = await setupRestaurantInfo();
  const seoModel           = await setupSeoSettings();
  const brandModel         = await setupBrandSettings();
  const emailModel         = await setupEmailSettings();

  await seedData(categoryModel, productModel, restaurantInfoModel, seoModel, brandModel, emailModel);

  console.log('\n=== Gotowe! ===');
  console.log('Następne kroki:');
  console.log('  1. Wejdź w DatoCMS > Brand Settings i dostosuj nazwę, kolory, teksty hero.');
  console.log('  2. Wejdź w DatoCMS > Restaurant Info i uzupełnij dane kontaktowe.');
  console.log('     Pole "Minimum Order Amount" — ustaw minimalną kwotę lub pozostaw puste.');
  console.log('  3. Dodaj swoje produkty i kategorie (lub edytuj przykładowe).');
  console.log('  4. Wejdź w DatoCMS > Email Settings i dostosuj treści maili.');
}

main().catch(err => {
  console.error('\nBłąd:', err.message);
  process.exit(1);
});
