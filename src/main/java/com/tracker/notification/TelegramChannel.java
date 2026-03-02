package com.tracker.notification;

import com.tracker.domain.ChannelType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

@Component
public class TelegramChannel implements NotificationChannel {

    private static final Logger log = LoggerFactory.getLogger(TelegramChannel.class);

    private final String botToken;
    private final RestTemplate restTemplate = new RestTemplate();

    public TelegramChannel(@Value("${telegram.bot-token:}") String botToken) {
        this.botToken = botToken;
    }

    @Override
    public ChannelType getType() {
        return ChannelType.TELEGRAM;
    }

    @Override
    public void send(String chatId, String teamName, String matchSummary) {
        if (botToken.isBlank()) {
            log.warn("Telegram bot token not configured — skipping notification to chatId={}", chatId);
            return;
        }

        String url = "https://api.telegram.org/bot" + botToken + "/sendMessage";
        String text = "\u26bd Match Alert: " + teamName + "\n\n" + matchSummary;

        Map<String, Object> body = Map.of(
                "chat_id", chatId,
                "text", text
        );

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        try {
            restTemplate.postForEntity(url, new HttpEntity<>(body, headers), String.class);
            log.info("Telegram notification sent to chatId={} team={}", chatId, teamName);
        } catch (Exception e) {
            log.error("Failed to send Telegram notification to chatId={}: {}", chatId, e.getMessage());
        }
    }
}
