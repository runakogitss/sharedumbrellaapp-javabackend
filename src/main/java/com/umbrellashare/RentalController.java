package com.umbrellashare;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Map;
import java.util.ArrayList;

@RestController
@RequestMapping("/api/rental")
public class RentalController {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /**
     * 1. BORROW UMBRELLA
     * Links the record to the specific station and umbrella type selected.
     */
    @PostMapping("/borrow")
    @Transactional
    public ResponseEntity<String> borrowUmbrella(
            @RequestParam String username,
            @RequestParam String stationName,
            @RequestParam(required = false, defaultValue = "Folding") String type) {
        try {
            // A. Get User ID
            Integer uid = jdbcTemplate.queryForObject("SELECT uid FROM users WHERE username = ?", Integer.class, username);

            // B. Get Station ID
            Map<String, Object> station = jdbcTemplate.queryForMap(
                "SELECT station_id FROM stations WHERE name = ?", stationName);
            int stationId = (int) station.get("station_id");

            // C. Find an available umbrella of the chosen type at this station
            List<Integer> umbrellas = jdbcTemplate.queryForList(
                "SELECT umbrella_id FROM umbrellas WHERE current_station_id = ? AND status = 'AVAILABLE' AND type = ? LIMIT 1",
                Integer.class, stationId, type);

            if (umbrellas.isEmpty()) {
                return ResponseEntity.status(400).body("Error: No " + type + " umbrellas available at " + stationName);
            }
            int umbrellaId = umbrellas.get(0);

            // D. Update Station stock
            jdbcTemplate.update("UPDATE stations SET available_quantity = available_quantity - 1 WHERE station_id = ?", stationId);

            // E. Mark Umbrella as rented
            jdbcTemplate.update("UPDATE umbrellas SET status = 'RENTED', current_station_id = NULL WHERE umbrella_id = ?", umbrellaId);

            // F. Create the Rental Record (start_station_id is correctly set here)
            jdbcTemplate.update("INSERT INTO rental_records (uid, umbrella_id, start_station_id, status) VALUES (?, ?, ?, 'ONGOING')",
                uid, umbrellaId, stationId);

            return ResponseEntity.ok("Rental started at " + stationName + "!");
        } catch (Exception e) {
            return ResponseEntity.status(500).body("Borrow Error: " + e.getMessage());
        }
    }

    /**
     * 2. RETURN UMBRELLA (Now Dynamic)
     * Records the specific end station and calculates the final fee.
     */
    @PostMapping("/return")
    @Transactional
    public ResponseEntity<String> returnUmbrella(
            @RequestParam String username,
            @RequestParam(required = false, defaultValue = "Library Station") String stationName) {
        try {
            Integer uid = jdbcTemplate.queryForObject("SELECT uid FROM users WHERE username = ?", Integer.class, username);

            // A. Find ongoing record
            List<Map<String, Object>> records = jdbcTemplate.queryForList(
                "SELECT record_id, umbrella_id FROM rental_records WHERE uid = ? AND status = 'ONGOING' LIMIT 1", uid);

            if (records.isEmpty()) {
                return ResponseEntity.status(404).body("Error: No active rental found for " + username);
            }

            int recordId = (int) records.get(0).get("record_id");
            int umbrellaId = (int) records.get(0).get("umbrella_id");

            // B. Get ID of the return station
            Integer endStationId = jdbcTemplate.queryForObject("SELECT station_id FROM stations WHERE name = ?", Integer.class, stationName);

            // C. Update Rental Record with end time, end station, and duration
            jdbcTemplate.update("UPDATE rental_records SET end_time = CURRENT_TIMESTAMP, end_station_id = ?, status = 'COMPLETED', " +
                "duration_minutes = TIMESTAMPDIFF(MINUTE, start_time, CURRENT_TIMESTAMP) WHERE record_id = ?", endStationId, recordId);

            // D. Calculate and update fee (¥ 3.5 per hour)
            Map<String, Object> updatedRecord = jdbcTemplate.queryForMap("SELECT duration_minutes FROM rental_records WHERE record_id = ?", recordId);
            int duration = ((Number) updatedRecord.get("duration_minutes")).intValue();
            double fee = Math.max(3.5, Math.ceil(duration / 60.0) * 3.5);
            jdbcTemplate.update("UPDATE rental_records SET fee = ? WHERE record_id = ?", fee, recordId);

            // E. Update Umbrella status and its NEW station location
            jdbcTemplate.update("UPDATE umbrellas SET status = 'AVAILABLE', current_station_id = ? WHERE umbrella_id = ?", endStationId, umbrellaId);

            // F. Increase Station quantity at the return location
            jdbcTemplate.update("UPDATE stations SET available_quantity = available_quantity + 1 WHERE station_id = ?", endStationId);

            return ResponseEntity.ok("Returned to " + stationName + ". Total Fee: ¥" + String.format("%.2f", fee));
        } catch (Exception e) {
            return ResponseEntity.status(500).body("Return Error: " + e.getMessage());
        }
    }

    /**
     * 3. RENTAL HISTORY
     * Fetches all records and maps IDs back to names (Library Station, etc.)
     */
    @GetMapping("/records")
    public ResponseEntity<List<Map<String, Object>>> getRentalHistory(@RequestParam String username) {
        try {
            String sql = "SELECT r.*, u.type, s1.name as start_station, s2.name as end_station " +
                         "FROM rental_records r " +
                         "JOIN users usr ON r.uid = usr.uid " +
                         "JOIN umbrellas u ON r.umbrella_id = u.umbrella_id " +
                         "JOIN stations s1 ON r.start_station_id = s1.station_id " +
                         "LEFT JOIN stations s2 ON r.end_station_id = s2.station_id " +
                         "WHERE usr.username = ? ORDER BY r.start_time DESC";
            List<Map<String, Object>> records = jdbcTemplate.queryForList(sql, username);
            return ResponseEntity.ok(records);
        } catch (Exception e) {
            return ResponseEntity.status(500).body(null);
        }
    }

    /**
     * 4. GET TYPES
     * Helper for the Android app selection dialog.
     */
    @GetMapping("/types")
    public ResponseEntity<List<String>> getAvailableTypes(@RequestParam String stationName) {
        try {
            String sql = "SELECT DISTINCT type FROM umbrellas " +
                         "JOIN stations ON umbrellas.current_station_id = stations.station_id " +
                         "WHERE stations.name = ? AND umbrellas.status = 'AVAILABLE'";
            List<String> types = jdbcTemplate.queryForList(sql, String.class, stationName);
            return ResponseEntity.ok(types);
        } catch (Exception e) {
            return ResponseEntity.status(500).body(new ArrayList<>());
        }
    }
}