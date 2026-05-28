package com.umbrellashare;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import java.util.List;
import java.util.Map;
import java.util.HashMap;

@RestController
public class UmbrellaController {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    // Test this in your browser: http://localhost:8081/
    @GetMapping("/")
    public String home() {
        return "Umbrella Backend is Running on Port 8081!";
    }

    @GetMapping("/db-check")
    public ResponseEntity<String> checkDb() {
        try {
            jdbcTemplate.execute("SELECT 1");
            return ResponseEntity.ok("SUCCESS: Connected to MySQL!");
        } catch (Exception e) {
            return ResponseEntity.status(500).body("DB Error: " + e.getMessage());
        }
    }

    @PostMapping("/login")
    public ResponseEntity<String> login(@RequestParam String username, @RequestParam String password) {
        String sql = "SELECT name FROM users WHERE (phone = ? OR name = ?) AND password = ?";
        List<String> results = jdbcTemplate.queryForList(sql, String.class, username, username, password);
        if (!results.isEmpty()) {
            return ResponseEntity.ok("Login successful: " + results.get(0));
        }
        return ResponseEntity.status(401).body("Invalid credentials");
    }

    @PostMapping("/register")
    public ResponseEntity<String> register(@RequestParam String fullName, @RequestParam String phone, @RequestParam String password) {
        String sql = "INSERT INTO users (name, phone, password, credit_score, balance) VALUES (?, ?, ?, 100, 0.00)";
        jdbcTemplate.update(sql, fullName, phone, password);
        return ResponseEntity.ok("Registration successful!");
    }

    /**
     * NEW: Fetch all stations for the Home screen
     */
    @GetMapping("/api/umbrella/stations")
    public ResponseEntity<List<Map<String, Object>>> getStations() {
        try {
            String sql = "SELECT * FROM stations";
            List<Map<String, Object>> stations = jdbcTemplate.queryForList(sql);
            return ResponseEntity.ok(stations);
        } catch (Exception e) {
            return ResponseEntity.status(500).body(null);
        }
    }

    /**
     * NEW: Support for the existing WeatherFragment
     */
    @GetMapping("/api/umbrella/weather")
    public ResponseEntity<Map<String, Object>> getSimpleWeather() {
        Map<String, Object> weather = new HashMap<>();
        weather.put("temp", 28);
        weather.put("condition", "Sunny");
        return ResponseEntity.ok(weather);
    }
}