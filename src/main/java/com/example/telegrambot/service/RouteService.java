package com.example.telegrambot.service;

import com.example.telegrambot.entity.Route;
import com.example.telegrambot.entity.User;
import com.example.telegrambot.repository.RouteRepository;
import com.example.telegrambot.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class RouteService {
    private final RouteRepository routeRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public List<Route> getUserRoutes(Long telegramId) {
        log.debug("Getting routes for user: {}", telegramId);
        return routeRepository.findByUserTelegramId(telegramId);
    }

    @Transactional
    public void createOrUpdateUser(Long telegramId, String username, String firstName, String lastName) {
        User user = userRepository.findByTelegramId(telegramId).orElse(new User());

        user.setTelegramId(telegramId);
        user.setUsername(username);
        user.setFirstName(firstName);
        user.setLastName(lastName);

        User savedUser = userRepository.save(user);
        log.info("User saved/updated: {}", savedUser.getTelegramId());
    }
}
