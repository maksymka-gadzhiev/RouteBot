package com.example.telegrambot.bot;

import com.example.telegrambot.service.RouteService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.example.telegrambot.entity.Route;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.LineString;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.User;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

import javax.annotation.PostConstruct;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class TelegramBot extends TelegramLongPollingBot {

    private final RouteService routeService;

    @Value("${bot.token}")
    private String botToken;

    @Value("${bot.username}")
    private String botUsername;

    @PostConstruct
    public void init() {
        log.info("Bot initialized with token: {}...", botToken.substring(0, 10));
    }

    @Override
    public void onUpdateReceived(Update update) {
        if (!update.hasMessage() || !update.getMessage().hasText()) {
            return;
        }

        String messageText = update.getMessage().getText();
        Long chatId = update.getMessage().getChatId();
        User telegramUser = update.getMessage().getFrom();

        log.info("Received message from {}: {}", telegramUser.getUserName(), messageText);

        // Сохраняем/обновляем пользователя
        routeService.createOrUpdateUser(
                telegramUser.getId(),
                telegramUser.getUserName(),
                telegramUser.getFirstName(),
                telegramUser.getLastName()
        );

        // Обрабатываем команды
        switch (messageText) {
            case "/start":
            case "/help":
                sendHelpMessage(chatId);
                break;
            case "/routes":
            case "/myroutes":
                showUserRoutes(chatId, telegramUser.getId());
                break;
            case "/map":
            case "/showmap":
                showMapOptions(chatId, telegramUser.getId());
                break;
            default:
                if (messageText.startsWith("/map_")) {
                    showRouteOnMap(chatId, telegramUser.getId(), messageText);
                } else {
                    sendMessage(chatId, "Неизвестная команда. Используйте /help для списка команд.");
                }
        }
    }

    private void sendHelpMessage(Long chatId) {
        String helpText = "🗺️ Бот для управления маршрутами \n " +
                "Доступные команды: \n" +
                "/routes - показать мои маршруты \n" +
                "/myroutes - альтернативная команда \n" +
                "/map - показать маршруты на Яндекс Картах \n" +
                "/help - эта справка";
        sendMessage(chatId, helpText);
    }

    private void showUserRoutes(Long chatId, Long telegramUserId) {
        try {
            List<Route> routes = routeService.getUserRoutes(telegramUserId);

            if (routes.isEmpty()) {
                sendMessage(chatId, "У вас пока нет сохраненных маршрутов.");
                return;
            }

            StringBuilder response = new StringBuilder("📍 Ваши маршруты:\n\n");

            for (Route route : routes) {
                response.append("🏁 ").append(route.getName()).append("\n");
                if (route.getDescription() != null && !route.getDescription().isEmpty()) {
                    response.append("📝 ").append(route.getDescription()).append("\n");
                }
                response.append("---\n");
            }

            sendMessage(chatId, response.toString());
        } catch (Exception e) {
            log.error("Error getting routes for user {}", telegramUserId, e);
            sendMessage(chatId, "Ошибка при получении маршрутов");
        }
    }

    private void showMapOptions(Long chatId, Long telegramUserId) {
        try {
            List<Route> routes = routeService.getUserRoutes(telegramUserId);

            if (routes.isEmpty()) {
                sendMessage(chatId, "У вас пока нет сохраненных маршрутов для отображения на карте.");
                return;
            }

            StringBuilder response = new StringBuilder("🗺️ Выберите маршрут для отображения на Яндекс Картах:\n\n");

            for (int i = 0; i < routes.size(); i++) {
                Route route = routes.get(i);
                response.append(i + 1).append(". ").append(route.getName()).append("\n");
                response.append("   👉 /map_").append(route.getId()).append("\n\n");
            }

            sendMessage(chatId, response.toString());
        } catch (Exception e) {
            log.error("Error getting routes for map display for user {}", telegramUserId, e);
            sendMessage(chatId, "Ошибка при получении маршрутов для карты");
        }
    }

    private void showRouteOnMap(Long chatId, Long telegramUserId, String messageText) {
        try {
            String routeIdStr = messageText.substring(5);
            Long routeId = Long.parseLong(routeIdStr);

            List<Route> userRoutes = routeService.getUserRoutes(telegramUserId);
            Route targetRoute = userRoutes.stream()
                    .filter(route -> route.getId().equals(routeId))
                    .findFirst()
                    .orElse(null);

            if (targetRoute == null) {
                sendMessage(chatId, "❌ Маршрут не найден или у вас нет доступа к этому маршруту.");
                return;
            }

            String yandexMapsUrl = generateYandexMapsUrl(targetRoute);
            String response = String.format("🗺️ <b>%s</b> %s <a href='%s'> Открыть в Яндекс Картах</a>",
                    escapeHtml(targetRoute.getName()),
                    targetRoute.getDescription() != null ? escapeHtml(targetRoute.getDescription()) : "",
                    yandexMapsUrl
            );

            sendMessage(chatId, response, true);
        } catch (NumberFormatException e) {
            sendMessage(chatId, "❌ Неверный формат команды. Используйте /map для выбора маршрута.");
        } catch (Exception e) {
            log.error("Error showing route on map for user {}", telegramUserId, e);
            sendMessage(chatId, "❌ Ошибка при отображении маршрута на карте");
        }
    }

    private String escapeHtml(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
    private String generateYandexMapsUrl(Route route) {
        try {
            LineString path = route.getPath();
            if (path == null) {
                return "https://yandex.ru/maps";
            }

            Coordinate[] coordinates = path.getCoordinates();
            if (coordinates.length == 0) {
                return "https://yandex.ru/maps";
            }

            StringBuilder url = new StringBuilder("https://yandex.ru/maps/?mode=routes&rtext=");

            for (int i = 0; i < coordinates.length; i++) {
                Coordinate coord = coordinates[i];
                // Яндекс Карты используют формат: широта,долгота
                url.append(coord.y).append(",").append(coord.x);
                if (i < coordinates.length - 1) {
                    url.append("~");
                }
            }

            url.append("&rtt=pd");
            url.append("&z=13");

            return url.toString();
        } catch (Exception e) {
            log.error("Error generating Yandex Maps URL for route {}", route.getId(), e);
            return "https://yandex.ru/maps";
        }
    }

    private void sendMessage(Long chatId, String text) {
        sendMessage(chatId, text, false);
    }

    private void sendMessage(Long chatId, String text, boolean useHtml) {
        SendMessage message = new SendMessage();
        message.setChatId(chatId.toString());
        message.setText(text);
        if (useHtml) {
            message.setParseMode("HTML");
        }
        try {
            execute(message);
            log.debug("Message sent to chat {}: {}", chatId, text);
        } catch (TelegramApiException e) {
            log.error("Failed to send message to chat {}", chatId, e);
        }
    }

    @Override
    public String getBotUsername() {
        return botUsername;
    }

    @Override
    public String getBotToken() {
        return botToken;
    }
}