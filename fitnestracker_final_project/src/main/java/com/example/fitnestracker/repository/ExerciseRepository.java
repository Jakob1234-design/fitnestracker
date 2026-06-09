package com.example.fitnestracker.repository;

import com.example.fitnestracker.entity.Exercise;
import com.example.fitnestracker.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ExerciseRepository extends JpaRepository<Exercise, Long> {

    @Query("SELECT e FROM Exercise e WHERE e.customExercise = false OR e.createdBy = :user ORDER BY e.name ASC")
    List<Exercise> findAvailableExercises(@Param("user") User user);

    List<Exercise> findByCreatedByOrderByNameAsc(User user);

    boolean existsByNameIgnoreCaseAndCustomExerciseFalse(String name);
}
