package com.example.telegrambot.entity;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import org.locationtech.jts.geom.LineString; // Используем JTS!
import javax.persistence.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "routes")
public class Route {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "name")
    private String name;

    @Column(name = "description")
    private String description;

    @Column(name = "path", columnDefinition = "geometry(LineString,4326)")
    private LineString path; // Теперь это JTS LineString

    @ManyToOne
    @JoinColumn(name = "user_telegram_id")
    private User user;
}