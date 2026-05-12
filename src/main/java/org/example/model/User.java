package org.example.model;

import jakarta.persistence.*;
import lombok.Data;

@Entity
@Data
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long telegramId;

    private String name;
    private String phone;

    @Enumerated(EnumType.STRING)
    private Role role;

    // индивидуальный код сотрудника
    private String employeeCode;

    @ManyToOne
    private User referredBy;
}