package com.example.fitnestracker.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "exercises")
public class Exercise {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, length = 120)
    private String muscleGroup;

    @Column(length = 500)
    private String secondaryMuscleGroups;

    @Column(length = 500)
    private String description;

    @Column(name = "is_custom", nullable = false)
    private boolean customExercise;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by_user_id")

    @ElementCollection
    @CollectionTable(name = "exercise_embeddings", joinColumns = @JoinColumn(name = "exercise_id"))
    @Column(name = "value")
    private java.util.List<Double> embedding;

    private User createdBy;
}
