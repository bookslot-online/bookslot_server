package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.config.OAuthProperties;
import com.panasiuk.pidkati.model.shop.ShopOrder;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.service.phone.TransactionalSmsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.util.Locale;

@Service
@RequiredArgsConstructor
@Slf4j
public class PhoneOrderInviteSmsService {

    private final TransactionalSmsService transactionalSmsService;
    private final OAuthProperties oauthProperties;

    public void sendInvite(User user, ShopOrder order, String inviteToken) {
        if (user == null || StringUtils.isBlank(user.getPhone())) {
            return;
        }
        String inviteUrl = buildInviteUrl(inviteToken);
        String message = buildMessage(user.getLocale(), inviteUrl);
        try {
            transactionalSmsService.sendMessage(user.getPhone(), message);
        } catch (Exception e) {
            log.warn("Phone-order invite SMS failed for {}: {}", user.getLogin(), e.getMessage());
        }
    }

    private String buildInviteUrl(String inviteToken) {
        String baseUrl = StringUtils.defaultIfBlank(oauthProperties.getFrontendUrl(), "http://localhost:3000");
        return baseUrl.replaceAll("/+$", "") + "/auth/complete-account?token=" + inviteToken;
    }

    private String buildMessage(String locale, String inviteUrl) {
        String lang = resolveLang(locale);
        return switch (lang) {
            case "uk" -> "Ваше замовлення успішно створено. Щоб відстежувати його стан, перейдіть за посиланням:\n"
                    + inviteUrl;
            case "ru" -> "Ваш заказ успешно создан. Чтобы отслеживать его статус, перейдите по ссылке:\n"
                    + inviteUrl;
            case "cs" -> "Vaše objednávka byla úspěšně vytvořena. Chcete-li sledovat její stav, přejděte na odkaz:\n"
                    + inviteUrl;
            case "pl" -> "Twoje zamówienie zostało pomyślnie utworzone. Aby śledzić jego status, przejdź pod link:\n"
                    + inviteUrl;
            default -> "Your order has been placed successfully. To track its status, follow the link:\n"
                    + inviteUrl;
        };
    }

    private static String resolveLang(String locale) {
        if (StringUtils.isBlank(locale)) {
            return "uk";
        }
        String normalized = locale.trim().toLowerCase(Locale.ROOT);
        if (normalized.startsWith("uk")) {
            return "uk";
        }
        if (normalized.startsWith("ru")) {
            return "ru";
        }
        if (normalized.startsWith("cs")) {
            return "cs";
        }
        if (normalized.startsWith("pl")) {
            return "pl";
        }
        return "en";
    }
}
