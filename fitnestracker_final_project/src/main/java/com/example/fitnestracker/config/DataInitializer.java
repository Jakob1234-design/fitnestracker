package com.example.fitnestracker.config;

import com.example.fitnestracker.service.ExerciseService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
public class DataInitializer implements CommandLineRunner {

    private final ExerciseService exerciseService;

    public DataInitializer(ExerciseService exerciseService) {
        this.exerciseService = exerciseService;
    }

    @Override
    public void run(String... args) {
        exerciseService.seedStandardExercises();
    }
}
