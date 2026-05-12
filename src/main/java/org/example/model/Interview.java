package org.example.model;

import jakarta.persistence.*;
import lombok.Data;

@Entity
@Data
public class Interview {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    private User client;

    @ManyToOne
    private TimeSlot timeSlot;

    private boolean reminderSent = false;

    private boolean requestCall = false;
}