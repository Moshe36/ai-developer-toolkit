package com.example.library;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import java.time.Instant;

@Entity
public class Member {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;

    @Column(unique = true)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MemberType type = MemberType.STANDARD;

    @Column(nullable = false)
    private Instant expiresAt;

    protected Member() {
    }

    public Member(String name, String email, MemberType type, Instant expiresAt) {
        this.name = name;
        this.email = email;
        this.type = type;
        this.expiresAt = expiresAt;
    }

    public void update(String name, String email, MemberType type, Instant expiresAt) {
        this.name = name;
        this.email = email;
        this.type = type;
        if (expiresAt != null) {
            this.expiresAt = expiresAt;
        }
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public MemberType getType() {
        return type;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }
}
