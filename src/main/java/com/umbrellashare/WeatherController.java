package com.umbrellashare;

import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

@RestController
@RequestMapping("/api/weather")
public class WeatherController {

    private final String[] CONDITIONS = {"Sunny", "Rainy", "Cloudy", "Stormy"};
    private final Random random = new Random();

    /**
     * Recommends the type of umbrella based on weather.
     *
     * TESTING TIP:
     * You can force a specific weather condition by adding ?force=Condition to the URL.
     * Examples:
     * - http://localhost:8080/api/weather/recommend?force=Rainy
     * - http://localhost:8080/api/weather/recommend?force=Sunny
     */
    @GetMapping("/recommend")
    public ResponseEntity<Map<String, Object>> getRecommendation(@RequestParam(required = false) String force) {
        String condition;

        // Check if a manual override was provided in the URL
        if (force != null && !force.isEmpty()) {
            condition = force;
        } else {
            // Otherwise, keep it random for natural simulation
            condition = CONDITIONS[random.nextInt(CONDITIONS.length)];
        }

        int temp = 20 + random.nextInt(15);
        String recommendation;
        String alertMessage;
        String recommendedType;

        switch (condition) {
            case "Rainy":
                recommendedType = "Long-handle";
                recommendation = "It's raining! We recommend a Long-handle umbrella for better coverage.";
                alertMessage = "Don't forget to take an umbrella before you leave!";
                break;
            case "Stormy":
                recommendedType = "Long-handle";
                recommendation = "Heavy storms detected! Use a sturdy long-handle umbrella.";
                alertMessage = "WARNING: Strong winds. Please be careful!";
                break;
            case "Sunny":
                recommendedType = "Folding";
                recommendation = "It's sunny! A compact folding umbrella with UV protection is best.";
                alertMessage = "Stay protected from the sun!";
                break;
            default: // Cloudy
                recommendedType = "Folding";
                recommendation = "It's cloudy. A light folding umbrella is recommended just in case.";
                alertMessage = "Have a great day!";
                break;
        }

        Map<String, Object> response = new HashMap<>();
        response.put("condition", condition);
        response.put("temp", temp);
        response.put("recommendedType", recommendedType);
        response.put("recommendation", recommendation);
        response.put("alertMessage", alertMessage);

        return ResponseEntity.ok(response);
    }
}