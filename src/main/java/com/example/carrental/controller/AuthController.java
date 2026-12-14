package com.example.carrental.controller;

import com.example.carrental.dto.LoginRequest;
import com.example.carrental.dto.LoginResponse;
import com.example.carrental.dto.RegisterRequest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin(origins = "*")
public class AuthController {

    private final NamedParameterJdbcTemplate jdbc;

    public AuthController(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest request) {
        String sql = "SELECT u.user_id, u.username, u.role, c.customer_id " +
                "FROM users u " +
                "LEFT JOIN customers c ON c.user_id = u.user_id " +
                "WHERE u.username = :username AND u.password = :password";

        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("username", request.username())
                .addValue("password", request.password());

        System.out.println("\n[SQL] " + sql);
        System.out.println("[PARAMS] {username=" + request.username() + ", password=***}");

        List<LoginResponse> results = jdbc.query(sql, params, (rs, rowNum) -> new LoginResponse(
                rs.getInt("user_id"),
                rs.getString("username"),
                rs.getString("role"),
                (Integer) rs.getObject("customer_id")
        ));

        if (results.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("Kullanıcı adı veya şifre hatalı.");
        }
        return ResponseEntity.ok(results.get(0));
    }

    @PostMapping("/register")
    @Transactional
    public ResponseEntity<?> register(@RequestBody RegisterRequest request) {
        String username = request.username() == null ? "" : request.username().trim();
        String password = request.password() == null ? "" : request.password().trim();
        String fullName = request.fullName() == null ? "" : request.fullName().trim();
        String email = request.email() == null ? "" : request.email().trim();
        String phone = request.phone() == null ? "" : request.phone().trim();
        String licenseNo = request.driverLicenseNo() == null ? "" : request.driverLicenseNo().trim();

        if (username.isEmpty() || password.isEmpty() || fullName.isEmpty()
                || email.isEmpty() || phone.isEmpty() || licenseNo.isEmpty()) {
            return ResponseEntity.badRequest().body("Lütfen tüm alanları doldurun.");
        }

        // 1. Kullanıcı adı benzersizlik kontrolü
        String checkSql = "SELECT COUNT(*) FROM users WHERE username = :username";
        MapSqlParameterSource checkParams = new MapSqlParameterSource("username", username);
        System.out.println("\n[SQL] " + checkSql);
        System.out.println("[PARAMS] " + checkParams.getValues());

        Integer count = jdbc.queryForObject(checkSql, checkParams, Integer.class);
        if (count != null && count > 0) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Bu kullanıcı adı zaten alınmış.");
        }

        try {
            // 2. users tablosuna ekle ve oluşan user_id'yi al
            String insertUserSql = "INSERT INTO users (username, password, role) " +
                    "VALUES (:username, :password, 'USER')";
            MapSqlParameterSource userParams = new MapSqlParameterSource()
                    .addValue("username", username)
                    .addValue("password", password);

            KeyHolder keyHolder = new GeneratedKeyHolder();
            System.out.println("\n[SQL] " + insertUserSql);
            System.out.println("[PARAMS] {username=" + username + ", password=***}");
            jdbc.update(insertUserSql, userParams, keyHolder, new String[]{"user_id"});

            Number generatedId = keyHolder.getKey();
            if (generatedId == null) {
                throw new IllegalStateException("user_id üretilemedi.");
            }
            int newUserId = generatedId.intValue();

            // 3. fullName'i first_name ve last_name olarak böl
            int lastSpace = fullName.lastIndexOf(' ');
            String firstName = (lastSpace > 0) ? fullName.substring(0, lastSpace).trim() : fullName;
            String lastName  = (lastSpace > 0) ? fullName.substring(lastSpace + 1).trim() : "-";

            // 4. customers tablosuna user_id FK ile ekle
            String insertCustomerSql = "INSERT INTO customers " +
                    "(user_id, first_name, last_name, email, phone, password_hash, driver_license_no) " +
                    "VALUES (:userId, :firstName, :lastName, :email, :phone, :passwordHash, :licenseNo)";
            MapSqlParameterSource customerParams = new MapSqlParameterSource()
                    .addValue("userId", newUserId)
                    .addValue("firstName", firstName)
                    .addValue("lastName", lastName)
                    .addValue("email", email)
                    .addValue("phone", phone)
                    .addValue("passwordHash", password)
                    .addValue("licenseNo", licenseNo);

            System.out.println("\n[SQL] " + insertCustomerSql);
            System.out.println("[PARAMS] " + customerParams.getValues());
            jdbc.update(insertCustomerSql, customerParams);

            return ResponseEntity.status(HttpStatus.CREATED)
                    .body("Hesap ve müşteri kaydı oluşturuldu.");
        } catch (DataIntegrityViolationException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("E-posta veya ehliyet numarası zaten kayıtlı.");
        }
    }
}