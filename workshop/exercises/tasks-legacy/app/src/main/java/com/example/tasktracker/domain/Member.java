package com.example.tasktracker.domain;

import org.hibernate.annotations.DynamicUpdate;

import com.example.tasktracker.common.Constants;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@DynamicUpdate
@Table(name = "members")
public class Member {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 10000)
    private String name;

    @Column(nullable = false, length = 10000)
    private String email;

    @Column(name = "email_key", nullable = false, unique = true, length = 10000)
    private String emailKey;

    @Column(name = "wip_limit", nullable = false,
            columnDefinition = "integer default " + Constants.Limits.DEFAULT_MAX_IN_PROGRESS_PER_MEMBER
                    + " not null")
    private int wipLimit = Constants.Limits.DEFAULT_MAX_IN_PROGRESS_PER_MEMBER;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getEmailKey() {
        return emailKey;
    }

    public void setEmailKey(String emailKey) {
        this.emailKey = emailKey;
    }

    public int getWipLimit() {
        return wipLimit;
    }

    public void setWipLimit(int wipLimit) {
        this.wipLimit = wipLimit;
    }
}
