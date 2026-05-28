package com.umbrellashare;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import java.util.List;
import java.util.Map;
import java.math.BigDecimal;

@RestController
@RequestMapping("/api/users")
public class UserController {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /**
     * 1. USER REGISTRATION ENDPOINT
     * Handles inputs sent from RegisterActivity.java
     */
    @PostMapping("/register")
    public ResponseEntity<String> registerUser(
            @RequestParam String username,
            @RequestParam String fullName, 
            @RequestParam String phone, 
            @RequestParam String password) {
        
        System.out.println("Processing registration for username: " + username);
        
        try {
            // Inserts matching your table schema columns exactly
            String sql = "INSERT INTO users (username, name, phone, password, credit_score, balance) VALUES (?, ?, ?, ?, 100, 15.00)";
            jdbcTemplate.update(sql, username, fullName, phone, password);
            
            System.out.println("Registration successful: " + username);
            return ResponseEntity.ok("Registration successful!");
            
        } catch (DuplicateKeyException e) {
            System.err.println("Registration conflict: Username or Phone unique constraint violation.");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body("Registration failed: Username or Phone number already exists.");
        } catch (Exception e) {
            System.err.println("Registration exception: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Registration failed: " + e.getMessage());
        }
    }

    /**
     * 2. USER LOGIN ENDPOINT
     * Verifies identity (username OR phone) and returns the core username token handle
     */
    @PostMapping("/login")
    public ResponseEntity<String> loginUser(
            @RequestParam String identity, 
            @RequestParam String password) {
        
        String cleanIdentity = identity.trim().toLowerCase();
        System.out.println("Processing login security check for: " + cleanIdentity);
        
        try {
            String sql = "SELECT password, username FROM users WHERE LOWER(TRIM(username)) = ? OR TRIM(phone) = ?";
            List<Map<String, Object>> results = jdbcTemplate.queryForList(sql, cleanIdentity, cleanIdentity);
            
            if (results.isEmpty()) {
                System.err.println("Authentication failed: Identity entry missing from schema rows.");
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body("Login failed: Account not found.");
            }
            
            Map<String, Object> userRow = results.get(0);
            String dbPassword = (String) userRow.get("password");
            String dbUsername = (String) userRow.get("username");
            
            if (dbPassword != null && dbPassword.trim().equals(password.trim())) {
                System.out.println("Authentication success for token: " + dbUsername);
                return ResponseEntity.ok(dbUsername);
            } else {
                System.err.println("Authentication failed: Password check verification rejected.");
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body("Login failed: Incorrect password.");
            }
        } catch (Exception e) {
            System.err.println("Login database exception: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Login error: Database connectivity failure.");
        }
    }

    /**
     * 3. USER PROFILE SYNC ENDPOINT
     * Fetches details required by both ProfileFragment and LoginActivity data parsing chains
     */
    @GetMapping("/profile")
    public ResponseEntity<?> getUserProfile(@RequestParam String username) {
        
        String cleanUsername = username.trim().toLowerCase();
        System.out.println("Retrieving system user data profile for: " + cleanUsername);
        
        try {
            String sql = "SELECT username, name, phone, credit_score, balance FROM users WHERE LOWER(TRIM(username)) = ?";
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql, cleanUsername);
            
            if (rows.isEmpty()) {
                System.err.println("Profile lookup failed: Token missing.");
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body("Profile data not found.");
            }
            
            // Returns the map which automatically converts to a structured JSON object
            return ResponseEntity.ok(rows.get(0));
            
        } catch (Exception e) {
            System.err.println("Profile database exception: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Profile sync error: " + e.getMessage());
        }
    }

    /**
     * 4. WALLET TRANSACTION DEDUCT ENDPOINT
     * Evaluates reserves and alters balance upon umbrella payment fulfillment
     */
    @PostMapping("/deduct")
    public ResponseEntity<String> deductBalance(
            @RequestParam String username, 
            @RequestParam String amount) {
        
        String cleanUsername = username.trim().toLowerCase();
        System.out.println("Transaction order: Deducting " + amount + " from account token: " + cleanUsername);
        
        try {
            // Step A: Extract existing numeric ledger value safely
            String checkSql = "SELECT balance FROM users WHERE LOWER(TRIM(username)) = ?";
            List<BigDecimal> balances = jdbcTemplate.queryForList(checkSql, BigDecimal.class, cleanUsername);
            
            if (balances.isEmpty()) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body("User record not found.");
            }
            
            BigDecimal currentBalance = balances.get(0);
            BigDecimal deductAmount = new BigDecimal(amount);
            
            // Step B: Evaluate balance parameters to prevent debt values
            if (currentBalance == null || currentBalance.compareTo(deductAmount) < 0) {
                System.err.println("Transaction rejected: Account ledger contains insufficient credit volume.");
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Insufficient balance.");
            }
            
            // Step C: Apply transaction changes to database mapping
            String updateSql = "UPDATE users SET balance = balance - ? WHERE LOWER(TRIM(username)) = ?";
            int checks = jdbcTemplate.update(updateSql, deductAmount, cleanUsername);
            
            if (checks > 0) {
                System.out.println("Transaction verified. Deducted amount cleared securely.");
                return ResponseEntity.ok("Deduction successful.");
            } else {
                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Failed to process ledger shift.");
            }
            
        } catch (Exception e) {
            System.err.println("Deduction processing system exception: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Transaction error.");
        }
    }
}