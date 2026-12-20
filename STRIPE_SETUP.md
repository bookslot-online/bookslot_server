# Stripe Setup Guide

## Локальна розробка (Development)

### 1. Stripe CLI встановлено
- Розташування: `C:\Users\Denys\Downloads\stripe_1.34.0_windows_x86_64\stripe.exe`
- Версія: 1.34.0
- Статус: ✅ Авторизовано

### 2. Конфігурація в `application-dev.yml`
```yaml
stripe:
  secret-key: ${STRIPE_SECRET_KEY}
  webhook-secret: ${STRIPE_WEBHOOK_SECRET}
  webhook-ip-allowlist: ${STRIPE_WEBHOOK_IP_ALLOWLIST:}
```

### 3. Запуск webhook forwarding

Для локальної розробки потрібно запустити Stripe CLI для forwarding webhooks:

```powershell
cd C:\Users\Denys\Downloads\stripe_1.34.0_windows_x86_64
.\stripe.exe listen --forward-to localhost:9999/api/v1/stripe/webhook
```

Ця команда:
- Перехоплює всі події з Stripe
- Forwarding їх на ваш локальний сервер
- Показує webhook secret (який вже додано в конфігурацію)

**Важливо:** Запускайте цю команду окремим терміналом перед запуском сервера!

## Production

### 1. Отримання Live API Key

1. Увійдіть в [Stripe Dashboard](https://dashboard.stripe.com/)
2. Перемкніть на **Live mode** (перемикач зверху)
3. Перейдіть: **Developers** → **API keys**
4. Скопіюйте **Secret key** (починається з `sk_live_...`)

### 2. Створення Webhook Endpoint

1. У **Live mode** перейдіть: **Developers** → **Webhooks**
2. Натисніть **Add endpoint**
3. Вкажіть URL: `https://yourdomain.com/api/v1/stripe/webhook`
4. Виберіть події:
   - ✅ `checkout.session.completed`
   - ✅ `customer.subscription.updated`
   - ✅ `customer.subscription.deleted`
   - ✅ `invoice.payment_succeeded`
   - ✅ `invoice.payment_failed`
   - ✅ `charge.refunded`
5. Натисніть **Add endpoint**
6. Після створення натисніть на endpoint
7. У розділі **Signing secret** натисніть **Reveal**
8. Скопіюйте secret (починається з `whsec_...`)

### 3. Налаштування Environment Variables

На production сервері встановіть:

```bash
STRIPE_SECRET_KEY=sk_live_your_live_key_here
STRIPE_WEBHOOK_SECRET=whsec_your_live_webhook_secret_here

# Bookslot SaaS monthly prices (Stripe Price IDs from Dashboard; leave blank if unused)
BOOKSLOT_STRIPE_PRICE_USD=
BOOKSLOT_STRIPE_PRICE_EUR=
BOOKSLOT_STRIPE_PRICE_CZK=
BOOKSLOT_STRIPE_PRICE_UAH=
```

## Тестування

### Тестові картки Stripe

Використовуйте тестові картки для перевірки:

- **Успішна оплата:** `4242 4242 4242 4242`
- **Невдала оплата:** `4000 0000 0000 0002`
- **3D Secure:** `4000 0025 0000 3155`

Будь-яка дата в майбутньому, будь-який CVC.

### Перевірка webhooks

1. Запустіть `stripe listen` в окремому терміналі
2. Запустіть ваш сервер
3. Створіть тестову checkout сесію
4. Перевірте логи в обох терміналах

## Корисні команди Stripe CLI

```powershell
# Перевірити версію
.\stripe.exe --version

# Перевірити конфігурацію
.\stripe.exe config --list

# Перезапустити авторизацію
.\stripe.exe login

# Запустити webhook forwarding
.\stripe.exe listen --forward-to localhost:9999/api/v1/stripe/webhook

# Отримати webhook secret
.\stripe.exe listen --print-secret

# Тригерити тестову подію
.\stripe.exe trigger checkout.session.completed
```

## Важливі зауваження

⚠️ **НЕ комітьте реальні ключі в Git!**
- Використовуйте environment variables для production
- Test keys можна залишити в `application-dev.yml` (вони не працюють з реальними грошима)

🔒 **Безпека:**
- Webhook secret захищає ваш endpoint від підроблених запитів
- Завжди перевіряйте signature в production

📝 **Примітка:**
- Test mode keys дійсні 90 днів, потім потрібно переавторизуватися
- Live mode keys не мають терміну дії
- `stripe.webhook-ip-allowlist` порожній = дозволити всі IP (підпис HMAC обовʼязковий). Ops leftover.
- Shop і SaaS billing — окремі Stripe-акаунти (ops leftover); у коді немає Connect і немає подвійних ключів.

