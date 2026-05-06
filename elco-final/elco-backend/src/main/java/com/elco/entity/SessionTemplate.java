package com.elco.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "session_templates")
@Getter
@Setter
@NoArgsConstructor
public class SessionTemplate extends BaseEntity {

    @Column(name = "name", nullable = false, length = 200)
    private String name;

    @Column(name = "description", length = 1000)
    private String description;

    @Column(name = "agenda", length = 5000)
    private String agenda;

    @Column(name = "materials", length = 5000)
    private String materials;

    @Column(name = "default_capacity")
    private Integer defaultCapacity;

    @Column(name = "default_duration_hours")
    private Integer defaultDurationHours;

    @Column(name = "is_virtual")
    private boolean virtual = false;

    @Column(name = "default_location", length = 300)
    private String defaultLocation;

    @Column(name = "notes", length = 2000)
    private String notes;

    @Column(name = "active")
    private boolean active = true;
}
