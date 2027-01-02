# Bookslot client email templates

Date: 2026-11-19

## Problem

Transactional emails still look and read as SushiBoss: dark chrome, red `#a22c29`, hardcoded “SushiBoss” in HTML, subjects, and the From display name.

## Scope

Customer-visible email only:

- HTML: `mfa-code.html`, `password-reset.html`, `account-deletion-requested.html`
- i18n subjects used by those templates (`passwordReset.subject` in all `email_*.properties`)
- Dev From defaults: `Bookslot <noreply@bookslot.online>`

Out of scope: SMS (`phone.verification`), Twilio, MFA TOTP issuer, shop/catalog SushiBoss comments.

## Visual

Match bookslot.online light `:root`:

| Token | Value |
| --- | --- |
| Page background | `#f7f3ef` |
| Card | `#ffffff` |
| Header gradient | `#f3ebe3` → `#b8875a` (fallback bgcolor `#f3ebe3`) |
| Accent / buttons | `#b8875a` |
| Button text | `#fffdf9` |
| Headings / body | `#1f1814` |
| Muted | `#6b5f56` |
| Footer | `#f3ebe3`, top border `#e6d5c4` |
| Code box | background `#f7f3ef`, border `#e6d5c4` |

No `#a22c29`, no `color-scheme: dark`. Logo `alt="Bookslot"`. Footer: `© $year Bookslot. $t.rights` plus `bookslot.online`.

## Copy

Replace SushiBoss in `passwordReset.subject` with Bookslot in every locale; keep the rest of the sentence. Do not change `phone.verification`.

## Sender

`EmailServiceImpl` and `application-dev.yml` defaults: `from=noreply@bookslot.online`, `fromName=Bookslot`. Prod still uses `EMAIL_FROM` / `EMAIL_FROM_NAME`.

## Tests

Classpath/file assertions: HTML has Bookslot tokens and no SushiBoss / `#a22c29`; all `passwordReset.subject` values contain Bookslot and not SushiBoss; Java/YAML From defaults are Bookslot.
