package com.example.fitnestracker.repository;

import com.example.fitnestracker.entity.WorkoutSet;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface WorkoutSetRepository extends JpaRepository<WorkoutSet, Long> {
    Optional<WorkoutSet> findByIdAndWorkoutExerciseWorkoutUserUsername(Long id, String username);
}
