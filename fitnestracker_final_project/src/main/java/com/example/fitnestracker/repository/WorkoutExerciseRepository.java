package com.example.fitnestracker.repository;

import com.example.fitnestracker.entity.WorkoutExercise;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface WorkoutExerciseRepository extends JpaRepository<WorkoutExercise, Long> {
    Optional<WorkoutExercise> findByIdAndWorkoutUserUsername(Long id, String username);

    long countByExerciseId(Long exerciseId);
}
