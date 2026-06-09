package com.example.fitnestracker.repository;

import com.example.fitnestracker.entity.User;
import com.example.fitnestracker.entity.Workout;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface WorkoutRepository extends JpaRepository<Workout, Long> {

    // WICHTIG:
    // Kein EntityGraph mit workoutExercises + sets gleichzeitig,
    // sonst wirft Hibernate eine MultipleBagFetchException.
    List<Workout> findByUserOrderByDateDesc(User user);

    Optional<Workout> findFirstByUserAndDateOrderByIdDesc(User user, LocalDate date);
}