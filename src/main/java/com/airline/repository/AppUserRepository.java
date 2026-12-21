package com.airline.repository;

import com.airline.model.AppUser;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class AppUserRepository {

    private final JdbcTemplate jdbcTemplate;

    private final RowMapper<AppUser> userRowMapper = (rs, rowNum) -> {
        Timestamp createdTs = rs.getTimestamp("created_at");
        Timestamp updatedTs = rs.getTimestamp("updated_at");
        return AppUser.builder()
                .id(rs.getLong("id"))
                .username(rs.getString("username"))
                .email(rs.getString("email"))
                .passwordHash(rs.getString("password_hash"))
                .role(rs.getString("role"))
                .enabled(rs.getBoolean("enabled"))
                .createdAt(createdTs != null ? createdTs.toInstant().atOffset(ZoneOffset.UTC) : null)
                .updatedAt(updatedTs != null ? updatedTs.toInstant().atOffset(ZoneOffset.UTC) : null)
                .build();
    };

    public Optional<AppUser> findByUsername(String username) {
        return jdbcTemplate.query(
                "SELECT * FROM app_user WHERE username = ?",
                userRowMapper, username
        ).stream().findFirst();
    }

    public Optional<AppUser> findById(Long id) {
        return jdbcTemplate.query(
                "SELECT * FROM app_user WHERE id = ?",
                userRowMapper, id
        ).stream().findFirst();
    }

    public Optional<AppUser> findByEmail(String email) {
        return jdbcTemplate.query(
                "SELECT * FROM app_user WHERE email = ?",
                userRowMapper, email
        ).stream().findFirst();
    }

    public List<AppUser> findAll() {
        return jdbcTemplate.query(
                "SELECT * FROM app_user ORDER BY username",
                userRowMapper
        );
    }

    public List<AppUser> findByRole(String role) {
        return jdbcTemplate.query(
                "SELECT * FROM app_user WHERE role = ? ORDER BY username",
                userRowMapper, role
        );
    }

    public boolean existsByUsername(String username) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM app_user WHERE username = ?",
                Integer.class, username);
        return count != null && count > 0;
    }

    public boolean existsByEmail(String email) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM app_user WHERE email = ?",
                Integer.class, email);
        return count != null && count > 0;
    }

    /**
     * Zapisuje nowego użytkownika i zwraca wygenerowane id.
     */
    public Long save(AppUser user) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO app_user (username, email, password_hash, role, enabled) " +
                    "VALUES (?, ?, ?, ?, ?)",
                    new String[]{"id"});
            ps.setString(1, user.getUsername());
            ps.setString(2, user.getEmail());
            ps.setString(3, user.getPasswordHash());
            ps.setString(4, user.getRole() != null ? user.getRole() : "GOSC");
            ps.setBoolean(5, user.isEnabled());
            return ps;
        }, keyHolder);
        return keyHolder.getKey().longValue();
    }

    public void updateRole(Long id, String role) {
        jdbcTemplate.update(
                "UPDATE app_user SET role = ?, updated_at = now() WHERE id = ?",
                role, id);
    }

    public void setEnabled(Long id, boolean enabled) {
        jdbcTemplate.update(
                "UPDATE app_user SET enabled = ?, updated_at = now() WHERE id = ?",
                enabled, id);
    }

    public void updatePassword(Long id, String passwordHash) {
        jdbcTemplate.update(
                "UPDATE app_user SET password_hash = ?, updated_at = now() WHERE id = ?",
                passwordHash, id);
    }

    public void delete(Long id) {
        jdbcTemplate.update("DELETE FROM app_user WHERE id = ?", id);
    }
}
