# Cloudflare WAF — операційний чекліст (Bookslot)

Короткий чекліст для зони DNS і Railway. Це **додатковий** шар на межі. Підлога захисту — бакети додатка (`AuthAbuseFilter` + Redis у prod). Edge-правила в дашборді **не** замінюють їх.

Не комітьте в git Account ID, API-токени чи секрети Turnstile.

## DNS (прокси)

| Запис | Proxy status |
|---|---|
| `api` | **Proxied** (помаранчева хмара) |
| `@` (apex) | **DNS only** (сіра хмара) |
| `www` | **DNS only** |
| `*` | **DNS only** |

Помаранчева хмара на `api` потрібна, щоб WAF, Bot Fight і L7 DDoS взагалі бачили трафік API. Сіра хмара на Vercel (`@` / `www` / `*`) — навмисно: wildcard TLS на Vercel ламається, якщо ввімкнути проксі Cloudflare.

Не вмикайте помаранчеву хмару на apex / `www` / `*`.

SSL/TLS: **Full (strict)**, поки `api` проксується. Railway вже має валідний сертифікат для хоста API.

## IP клієнта (`APP_CLIENT_IP_TRUST_CLOUDFLARE_HEADERS`)

Додаток ключує ліміти за IP (`DeviceUtilsImpl` / `ClientIpProperties`). За замовчуванням `app.client-ip.trust-cloudflare-headers` = **false**: заголовки `CF-Connecting-IP`, `True-Client-IP`, `X-Real-IP` ігноруються (їх може підставити клієнт, якщо `api` сірий).

| Де | Ключ |
|---|---|
| YAML | `app.client-ip.trust-cloudflare-headers` |
| Railway / Spring env | `APP_CLIENT_IP_TRUST_CLOUDFLARE_HEADERS` |

`APP_CLIENT_IP_TRUST_CLOUDFLARE_HEADERS=true` **лише** поки `api` проксується (помаранчева хмара) і origin отримує заголовки від Cloudflare, а не від браузера.

- Якщо `api` знову DNS-only — вимкніть прапорець (`false`). Інакше ліміти можна обійти підробленим `CF-Connecting-IP`.
- Не використовуйте ім’я `CLIENT_IP_TRUST_CLOUDFLARE_HEADERS` — Spring його не біндить.

## Login Turnstile ≠ WAF

Логін-капча — **додаток**: `CAPTCHA_ENABLED` / `app.captcha.enabled` і віджет Turnstile на формі логіна.

**Не** замінюйте login Turnstile правилом WAF (Managed Challenge / JS Challenge / «I’m Under Attack») на `/api/auth/login`. Edge на логін — лише rate limit за потреби; виклик капчі лишається в коді після невдалих спроб, коли прапорець увімкнено.

Managed Challenge на платних POST (OTP, скидання пароля, MFA send, Gemini) — окрема інструкція в дашборді Denys. Не копіюйте її на логін.

Stripe webhook (`/api/v1/stripe/webhook`): skip WAF/challenge; автентифікація — підпис `Stripe-Signature`. Не застосовуйте challenge до цього шляху.

## Підлога — бакети додатка

Навіть якщо WAF відсутній, `api` сірий або правило знято, працюють хвилинні бакети `AuthAbuseFilter` (prod — Redis, `REDIS_URL`):

| Бакет | Приклад | Підлога / хв / IP |
|---|---|---|
| `LOGIN` | POST `/api/auth/login` | 12 |
| `AUTH_POST` | інші POST `/api/auth` | 40 |
| `PAID_SEND` | OTP / reset / MFA send | 5 |
| `PAID_AI` | Gemini translations | 3 |
| `PUBLIC_POST` | публічні POST bookslot | 8 |

Плюс годинні ліміти в сервісах (пошта, SMS, Gemini). Edge WAF може бути жорсткішим; **не** послаблюйте бакети додатка «бо є Cloudflare».

## Що підтвердити в ops (не в git)

1. `api` — помаранчевий; `@` / `www` / `*` — сірі.
2. `APP_CLIENT_IP_TRUST_CLOUDFLARE_HEADERS=true` на Railway **лише** в цьому стані.
3. Login Turnstile увімкнений через `CAPTCHA_ENABLED`, не через WAF на `/api/auth/login`.
4. Stripe webhook без challenge.
5. Бакети додатка не вимкнені (`app.rate-limit.enabled`).
