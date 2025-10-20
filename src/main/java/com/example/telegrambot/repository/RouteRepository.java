package com.example.telegrambot.repository;

import com.example.telegrambot.entity.Route;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RouteRepository extends JpaRepository<Route, Long> {
    List<Route> findByUserTelegramId(Long telegramId);

    @Query("SELECT r " +
            "FROM Route r " +
            "WHERE r.user.telegramId = :telegramId AND ST_Length(r.path) > :minLength")
    List<Route> findUserRoutesWithMinLength(@Param("telegramId") Long telegramId,
                                            @Param("minLength") double minLength);
}
