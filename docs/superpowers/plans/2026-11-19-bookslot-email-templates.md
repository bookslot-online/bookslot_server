# Bookslot Email Templates Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Customer emails look and read as Bookslot (light cream/gold), with no SushiBoss in HTML, subjects, or From defaults.

**Architecture:** Keep Velocity HTML templates and i18n keys. Restyle the three existing templates in place. Add a lightweight file-based JUnit test that reads resources from the module root (no Spring context). Change only email From defaults, not SMS.

**Tech Stack:** Spring Boot, Velocity merge, JUnit 5, Maven (IntelliJ bundled `mvn`).

## Global Constraints

- Brand name in customer email UI: `Bookslot` (not SUSHIBOSS, not SushiBoss).
- Domain in footer: `bookslot.online`.
- Page background `#f7f3ef`; card `#ffffff`; accent/buttons `#b8875a`; button text `#fffdf9`; headings/body `#1f1814`; muted `#6b5f56`; header gradient `#f3ebe3` → `#b8875a` with bgcolor `#f3ebe3`; footer `#f3ebe3` with border `#e6d5c4`; code box `#f7f3ef` / `#e6d5c4`.
- Forbidden in the three HTML templates: `SushiBoss`, `sushiboss`, `SUSHIBOSS`, `#a22c29`, `color-scheme: dark`, `dark only`.
- Logo alt text: `Bookslot`. Footer copyright line: `© $year Bookslot. $t.rights`.
- Do not change `phone.verification` (SMS).
- Do not change MFA TOTP issuer or Twilio sender IDs.
- Work in `/Users/s4mdeveloper/git/bookslot_server` only.
- Maven: `"/Applications/IntelliJ IDEA.app/Contents/plugins/maven/lib/maven3/bin/mvn"` with `-o` when possible. Tests need `required_permissions: ["all"]`.
- git: `git -C /Users/s4mdeveloper/git/bookslot_server` (do not commit UI repo).

---

### Task 1: HTML templates + brand test

**Files:**
- Create: `src/test/java/com/panasiuk/pidkati/service/email/template/BookslotEmailBrandTest.java`
- Modify: `src/main/resources/templates/email/mfa-code.html`
- Modify: `src/main/resources/templates/email/password-reset.html`
- Modify: `src/main/resources/templates/email/account-deletion-requested.html`

**Interfaces:**
- Consumes: existing Velocity placeholders (`$t.*`, `$code`, `$resetUrl`, `$cancelUrl`, `$scheduledDate`, `$year`, `${locale}`, `cid:app-icon`)
- Produces: three light Bookslot HTML templates; `BookslotEmailBrandTest.htmlTemplatesHaveBookslotBrandAndNoSushiboss`

- [ ] **Step 1: Write the failing test**

Create `src/test/java/com/panasiuk/pidkati/service/email/template/BookslotEmailBrandTest.java`:

```java
package com.panasiuk.pidkati.service.email.template;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BookslotEmailBrandTest {

    private static final List<String> TEMPLATES = List.of(
            "mfa-code.html",
            "password-reset.html",
            "account-deletion-requested.html"
    );

    @Test
    void htmlTemplatesHaveBookslotBrandAndNoSushiboss() throws Exception {
        for (String name : TEMPLATES) {
            String html = Files.readString(
                    Path.of("src/main/resources/templates/email", name),
                    StandardCharsets.UTF_8);
            String lower = html.toLowerCase();
            assertFalse(lower.contains("sushiboss"), name + " still mentions sushiboss");
            assertFalse(html.contains("#a22c29"), name + " still uses SushiBoss red");
            assertFalse(lower.contains("dark only"), name + " still forces dark color scheme");
            assertTrue(html.contains("alt=\"Bookslot\""), name + " missing Bookslot logo alt");
            assertTrue(html.contains("#f7f3ef"), name + " missing page cream background");
            assertTrue(html.contains("#b8875a"), name + " missing Bookslot accent");
            assertTrue(html.contains("#1f1814"), name + " missing Bookslot text color");
            assertTrue(html.contains("© $year Bookslot."), name + " missing Bookslot copyright");
            assertTrue(html.contains("bookslot.online"), name + " missing bookslot.online");
        }
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run:

```bash
cd /Users/s4mdeveloper/git/bookslot_server && "/Applications/IntelliJ IDEA.app/Contents/plugins/maven/lib/maven3/bin/mvn" -o -Dtest=com.panasiuk.pidkati.service.email.template.BookslotEmailBrandTest test
```

Expected: FAIL — templates still contain `SushiBoss` / `#a22c29`.

- [ ] **Step 3: Write the three HTML templates**

Replace `mfa-code.html` with:

```html
<!DOCTYPE html>
<html lang="${locale}">
<head>
    <meta charset="UTF-8">
    <meta http-equiv="Content-Type" content="text/html; charset=UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <meta name="color-scheme" content="light">
    <meta name="supported-color-schemes" content="light">
    <title>$t.subject</title>
    <!--[if mso]>
    <style type="text/css">
        body, table, td {font-family: Arial, sans-serif !important;}
    </style>
    <![endif]-->
    <style type="text/css">
        body {
            margin: 0 !important;
            padding: 0 !important;
            -webkit-text-size-adjust: 100%;
            -ms-text-size-adjust: 100%;
            font-family: Arial, 'Helvetica Neue', Helvetica, sans-serif;
            background-color: #f7f3ef !important;
            color: #1f1814 !important;
        }
        table { border-collapse: collapse; mso-table-lspace: 0pt; mso-table-rspace: 0pt; }
        @media only screen and (max-width: 600px) {
            .email-container { width: 100% !important; max-width: 100% !important; }
            .content-padding { padding: 30px 20px !important; }
            .header-padding { padding: 30px 20px 24px !important; }
            .footer-padding { padding: 20px !important; }
            h2 { font-size: 22px !important; }
            .brand-logo { width: 140px !important; height: auto !important; }
        }
    </style>
</head>
<body style="margin: 0; padding: 0; background-color: #f7f3ef; color: #1f1814; font-family: Arial, 'Helvetica Neue', Helvetica, sans-serif;">
    <table role="presentation" class="email-wrapper" width="100%" border="0" cellspacing="0" cellpadding="0" style="margin: 0; padding: 0; background-color: #f7f3ef;" bgcolor="#f7f3ef">
        <tr>
            <td align="center" style="padding: 40px 20px;">
                <table role="presentation" class="email-container" width="600" border="0" cellspacing="0" cellpadding="0" style="max-width: 600px; width: 100%; margin: 0 auto; background-color: #ffffff; border-radius: 12px; border: 1px solid #e6d5c4;" bgcolor="#ffffff">
                    <tr>
                        <td class="header-padding" align="center" style="padding: 36px 40px 28px; text-align: center; background: linear-gradient(135deg, #f3ebe3 0%, #b8875a 100%); border-radius: 12px 12px 0 0;" bgcolor="#f3ebe3">
                            <img class="brand-logo" src="cid:app-icon" alt="Bookslot" width="168" height="44" style="display: block; width: 168px; max-width: 168px; height: auto; margin: 0 auto; border: 0; outline: none; text-decoration: none;">
                        </td>
                    </tr>
                    <tr>
                        <td class="content-padding content-cell" style="padding: 40px; background-color: #ffffff;" bgcolor="#ffffff">
                            <h2 class="content-heading" style="margin: 0 0 12px; padding: 0; font-size: 24px; font-weight: 600; line-height: 1.3; color: #1f1814; font-family: Arial, 'Helvetica Neue', Helvetica, sans-serif;">
                                $t.title
                            </h2>
                            <p class="content-text" style="margin: 0 0 20px; padding: 0; font-size: 16px; line-height: 1.6; color: #1f1814; font-family: Arial, 'Helvetica Neue', Helvetica, sans-serif;">
                                $t.message
                            </p>
                            <div class="code-box" style="margin: 16px 0 20px; padding: 18px; border-radius: 12px; background: #f7f3ef; border: 1px solid #e6d5c4; text-align: center;">
                                <div style="font-size: 12px; color: #6b5f56; margin-bottom: 6px;">$t.codeLabel</div>
                                <div style="font-size: 28px; font-weight: bold; letter-spacing: 6px; color: #1f1814;">$code</div>
                            </div>
                            <p class="content-text-light" style="margin: 12px 0 0; padding: 0; font-size: 13px; line-height: 1.5; color: #6b5f56; font-family: Arial, 'Helvetica Neue', Helvetica, sans-serif;">
                                $t.ignore
                            </p>
                        </td>
                    </tr>
                    <tr>
                        <td class="footer-padding footer-cell" align="center" style="padding: 24px 40px; text-align: center; background-color: #f3ebe3; border-radius: 0 0 12px 12px; border-top: 1px solid #e6d5c4;" bgcolor="#f3ebe3">
                            <p class="footer-text" style="margin: 0; padding: 0; font-size: 13px; line-height: 1.5; color: #6b5f56; font-family: Arial, 'Helvetica Neue', Helvetica, sans-serif;">
                                $t.footer
                            </p>
                            <p class="footer-text" style="margin: 8px 0 0; padding: 0; font-size: 13px; line-height: 1.5; color: #6b5f56; font-family: Arial, 'Helvetica Neue', Helvetica, sans-serif;">
                                © $year Bookslot. $t.rights
                            </p>
                            <p class="footer-text" style="margin: 8px 0 0; padding: 0; font-size: 13px; line-height: 1.5; color: #6b5f56; font-family: Arial, 'Helvetica Neue', Helvetica, sans-serif;">
                                bookslot.online
                            </p>
                        </td>
                    </tr>
                </table>
            </td>
        </tr>
    </table>
</body>
</html>
```

Replace `password-reset.html` with the same chrome (light colors, Bookslot alt/footer). Keep the CTA block:

```html
                            <h2 style="margin: 0 0 12px; font-size: 24px; font-weight: 600; color: #1f1814;">$t.title</h2>
                            <p style="margin: 0 0 20px; font-size: 16px; line-height: 1.6; color: #1f1814;">$t.message</p>
                            <div style="margin: 20px 0; text-align: center;">
                                <a href="$resetUrl" style="display: inline-block; padding: 14px 28px; background-color: #b8875a; color: #fffdf9; text-decoration: none; border-radius: 12px; font-size: 16px; font-weight: 600;">
                                    $t.button
                                </a>
                            </div>
                            <p style="margin: 20px 0 0; font-size: 13px; line-height: 1.5; color: #6b5f56;">$t.ignore</p>
```

Header image `alt="Bookslot"`. Footer copyright `© $year Bookslot. $t.rights` and `bookslot.online`. Page bgcolor `#f7f3ef`. Button must be `#b8875a` / `#fffdf9`, never `#a22c29`.

Replace `account-deletion-requested.html` with the same chrome as MFA. Keep deletion-specific body:

```html
                            <h2 class="content-heading" style="margin: 0 0 12px; padding: 0; font-size: 24px; font-weight: 600; line-height: 1.3; color: #1f1814; font-family: Arial, 'Helvetica Neue', Helvetica, sans-serif;">
                                $t.title
                            </h2>
                            <p class="content-text" style="margin: 0 0 20px; padding: 0; font-size: 16px; line-height: 1.6; color: #1f1814; font-family: Arial, 'Helvetica Neue', Helvetica, sans-serif;">
                                $t.message
                            </p>
                            <p class="content-text" style="margin: 0 0 20px; padding: 0; font-size: 16px; line-height: 1.6; color: #1f1814; font-family: Arial, 'Helvetica Neue', Helvetica, sans-serif;">
                                <strong>$t.scheduledLabel</strong> $scheduledDate
                            </p>
                            <p class="content-text" style="margin: 0 0 16px; padding: 0; font-size: 16px; line-height: 1.6; color: #1f1814; font-family: Arial, 'Helvetica Neue', Helvetica, sans-serif;">
                                $t.cancelIntro
                            </p>
                            <div style="margin: 20px 0; text-align: center;">
                                <a href="$cancelUrl" style="display: inline-block; padding: 14px 28px; background-color: #b8875a; color: #fffdf9; text-decoration: none; border-radius: 12px; font-size: 16px; font-weight: 600;">
                                    $t.cancelButton
                                </a>
                            </div>
                            <p class="content-text" style="margin: 16px 0 0; padding: 0; font-size: 16px; line-height: 1.6; color: #1f1814; font-family: Arial, 'Helvetica Neue', Helvetica, sans-serif;">
                                $t.loginHint
                            </p>
                            <p class="content-text-light" style="margin: 20px 0 0; padding: 0; font-size: 13px; line-height: 1.5; color: #6b5f56; font-family: Arial, 'Helvetica Neue', Helvetica, sans-serif;">
                                $t.ignore
                            </p>
```

- [ ] **Step 4: Run test to verify it passes**

Same Maven command as Step 2. Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git -C /Users/s4mdeveloper/git/bookslot_server add \
  src/test/java/com/panasiuk/pidkati/service/email/template/BookslotEmailBrandTest.java \
  src/main/resources/templates/email/mfa-code.html \
  src/main/resources/templates/email/password-reset.html \
  src/main/resources/templates/email/account-deletion-requested.html
git -C /Users/s4mdeveloper/git/bookslot_server commit -m "$(cat <<'EOF'
feat: restyle customer emails as Bookslot

Replace SushiBoss dark/red chrome with light cream and gold so MFA, password reset, and account-deletion mail match bookslot.online.
EOF
)"
```

---

### Task 2: password-reset subjects

**Files:**
- Modify: `src/main/resources/i18n/email_en.properties` (`passwordReset.subject=Bookslot password reset`)
- Modify: `src/main/resources/i18n/email_uk.properties` (`passwordReset.subject=Відновлення пароля Bookslot`)
- Modify: `src/main/resources/i18n/email_ru.properties` (`passwordReset.subject=Восстановление пароля Bookslot`)
- Modify: `src/main/resources/i18n/email_cs.properties` (`passwordReset.subject=Obnova hesla Bookslot`)
- Modify: `src/main/resources/i18n/email_de.properties` (`passwordReset.subject=Bookslot Passwort zurücksetzen`)
- Modify: `src/main/resources/i18n/email_pl.properties` (`passwordReset.subject=Resetowanie hasła Bookslot`)
- Modify: `src/main/resources/i18n/email_es.properties` (`passwordReset.subject=Restablecimiento de contraseña Bookslot`)
- Modify: `src/main/resources/i18n/email_fr.properties` (`passwordReset.subject=Réinitialisation du mot de passe Bookslot`)
- Modify: `src/main/resources/i18n/email_pt-BR.properties` (`passwordReset.subject=Redefinição de senha Bookslot`)
- Modify: `src/test/java/com/panasiuk/pidkati/service/email/template/BookslotEmailBrandTest.java`

**Interfaces:**
- Consumes: existing `passwordReset.subject` key used by `EmailTemplateServiceImpl.generatePasswordReset`
- Produces: `BookslotEmailBrandTest.passwordResetSubjectsUseBookslot`

- [ ] **Step 1: Add failing assertion**

Append to `BookslotEmailBrandTest`:

```java
    @Test
    void passwordResetSubjectsUseBookslot() throws Exception {
        Path dir = Path.of("src/main/resources/i18n");
        try (var paths = Files.list(dir)) {
            List<Path> files = paths
                    .filter(p -> p.getFileName().toString().startsWith("email_")
                            && p.getFileName().toString().endsWith(".properties"))
                    .toList();
            assertFalse(files.isEmpty());
            for (Path file : files) {
                String body = Files.readString(file, StandardCharsets.UTF_8);
                String subject = body.lines()
                        .filter(line -> line.startsWith("passwordReset.subject="))
                        .findFirst()
                        .orElseThrow(() -> new AssertionError("missing passwordReset.subject in " + file));
                assertFalse(subject.toLowerCase().contains("sushiboss"), file + " subject still SushiBoss");
                assertTrue(subject.contains("Bookslot"), file + " subject missing Bookslot");
            }
        }
    }
```

Do **not** assert on `phone.verification`.

- [ ] **Step 2: Run test to verify it fails**

```bash
cd /Users/s4mdeveloper/git/bookslot_server && "/Applications/IntelliJ IDEA.app/Contents/plugins/maven/lib/maven3/bin/mvn" -o -Dtest=com.panasiuk.pidkati.service.email.template.BookslotEmailBrandTest test
```

Expected: FAIL on `passwordResetSubjectsUseBookslot`.

- [ ] **Step 3: Update subjects**

Set `passwordReset.subject` to the exact strings listed under Files. Leave every other key unchanged, including `phone.verification`.

- [ ] **Step 4: Re-run test**

Same Maven command. Expected: PASS (both tests).

- [ ] **Step 5: Commit**

```bash
git -C /Users/s4mdeveloper/git/bookslot_server add src/main/resources/i18n/email_*.properties src/test/java/com/panasiuk/pidkati/service/email/template/BookslotEmailBrandTest.java
git -C /Users/s4mdeveloper/git/bookslot_server commit -m "$(cat <<'EOF'
fix: use Bookslot in password-reset email subjects

Customers see the subject line in the inbox; SushiBoss there contradicted the Bookslot templates.
EOF
)"
```

---

### Task 3: From defaults

**Files:**
- Modify: `src/main/java/com/panasiuk/pidkati/service/email/impl/EmailServiceImpl.java` — `@Value` defaults `noreply@bookslot.online` and `Bookslot`
- Modify: `src/main/resources/application-dev.yml` — `app.email.from` / `fromName`
- Modify: `src/test/java/com/panasiuk/pidkati/service/email/template/BookslotEmailBrandTest.java`

**Interfaces:**
- Consumes: `app.email.from` / `app.email.fromName`
- Produces: `BookslotEmailBrandTest.fromDefaultsAreBookslot`

- [ ] **Step 1: Add failing test**

```java
    @Test
    void fromDefaultsAreBookslot() throws Exception {
        String java = Files.readString(
                Path.of("src/main/java/com/panasiuk/pidkati/service/email/impl/EmailServiceImpl.java"),
                StandardCharsets.UTF_8);
        assertTrue(java.contains("noreply@bookslot.online"));
        assertTrue(java.contains("fromName:Bookslot") || java.contains("${app.email.fromName:Bookslot}"));
        assertFalse(java.toLowerCase().contains("sushiboss"));

        String yml = Files.readString(Path.of("src/main/resources/application-dev.yml"), StandardCharsets.UTF_8);
        int email = yml.indexOf("  email:");
        int next = yml.indexOf("  mfa:", email);
        String block = yml.substring(email, next);
        assertTrue(block.contains("from: noreply@bookslot.online"));
        assertTrue(block.contains("fromName: Bookslot"));
        assertFalse(block.toLowerCase().contains("sushiboss"));
    }
```

- [ ] **Step 2: Run test — expect FAIL**

Same Maven `-Dtest=com.panasiuk.pidkati.service.email.template.BookslotEmailBrandTest` command.

- [ ] **Step 3: Implementation**

In `EmailServiceImpl.java`:

```java
    @Value("${app.email.from:noreply@bookslot.online}")
    private String fromEmail;

    @Value("${app.email.fromName:Bookslot}")
    private String fromName;
```

In `application-dev.yml` under `app.email` only:

```yaml
  email:
    from: noreply@bookslot.online
    fromName: Bookslot
```

Do not change `app.mfa.issuer` or `phone-verification.sms-sender-id`.

- [ ] **Step 4: Re-run test — expect PASS**

- [ ] **Step 5: Commit**

```bash
git -C /Users/s4mdeveloper/git/bookslot_server add \
  src/main/java/com/panasiuk/pidkati/service/email/impl/EmailServiceImpl.java \
  src/main/resources/application-dev.yml \
  src/test/java/com/panasiuk/pidkati/service/email/template/BookslotEmailBrandTest.java
git -C /Users/s4mdeveloper/git/bookslot_server commit -m "$(cat <<'EOF'
fix: send customer mail as Bookslot

Dev and fallback From still said SushiBoss, which showed in the inbox next to Bookslot templates.
EOF
)"
```
