package com.example.fitnestracker.service;

import com.example.fitnestracker.entity.Exercise;
import com.example.fitnestracker.entity.User;
import com.example.fitnestracker.repository.ExerciseRepository;
import com.example.fitnestracker.repository.WorkoutExerciseRepository;
import com.example.fitnestracker.util.MuscleGroupCatalog;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class ExerciseService {

    private final ExerciseRepository exerciseRepository;
    private final WorkoutExerciseRepository workoutExerciseRepository;

    public ExerciseService(ExerciseRepository exerciseRepository,
            WorkoutExerciseRepository workoutExerciseRepository) {
        this.exerciseRepository = exerciseRepository;
        this.workoutExerciseRepository = workoutExerciseRepository;
    }

    public List<Exercise> getAvailableExercises(User user) {
        return exerciseRepository.findAvailableExercises(user);
    }

    public List<Exercise> getUserCustomExercises(User user) {
        return exerciseRepository.findByCreatedByOrderByNameAsc(user);
    }

    public Exercise getById(Long id) {
        return exerciseRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Übung wurde nicht gefunden."));
    }

    public Exercise createCustomExercise(User user,
            String name,
            String muscleGroup,
            List<String> secondaryMuscleGroups,
            String description) {
        if (!MuscleGroupCatalog.isAllowed(muscleGroup)) {
            throw new IllegalArgumentException("Bitte eine gültige primäre Muskelgruppe auswählen.");
        }
        if (!MuscleGroupCatalog.areAllowed(secondaryMuscleGroups)) {
            throw new IllegalArgumentException("Bitte nur gültige sekundäre Muskelgruppen auswählen.");
        }

        Exercise exercise = new Exercise();
        exercise.setName(name.trim());
        exercise.setMuscleGroup(muscleGroup.trim());
        exercise.setSecondaryMuscleGroups(MuscleGroupCatalog.toCsv(secondaryMuscleGroups));
        exercise.setDescription(description == null || description.isBlank() ? null : description.trim());
        exercise.setCustomExercise(true);
        exercise.setCreatedBy(user);
        return exerciseRepository.save(exercise);
    }

    public void deleteCustomExercise(Long exerciseId, User user) {
        Exercise exercise = exerciseRepository.findById(exerciseId)
                .orElseThrow(() -> new IllegalArgumentException("Übung wurde nicht gefunden."));

        if (!exercise.isCustomExercise()) {
            throw new IllegalArgumentException("Standardübungen können nicht gelöscht werden.");
        }
        if (exercise.getCreatedBy() == null || !exercise.getCreatedBy().getId().equals(user.getId())) {
            throw new IllegalArgumentException("Du kannst nur deine eigenen Übungen löschen.");
        }
        long usageCount = workoutExerciseRepository.countByExerciseId(exerciseId);
        if (usageCount > 0) {
            throw new IllegalArgumentException(
                    "Diese Übung wurde bereits in einem Workout verwendet und kann deshalb nicht gelöscht werden.");
        }

        exerciseRepository.delete(exercise);
    }

    public void seedStandardExercises() {
        createIfMissing("Bankdrücken", "Brust", null, "Klassische Druckübung für Brust, Schulter und Trizeps.");
        createIfMissing("Kniebeugen", "Quadrizeps (Quads)", List.of("Gluteus (Glutes)", "Core"),
                "Grundübung für Beine und Rumpf.");
        createIfMissing("Kreuzheben", "Unterer Rücken", List.of("Gluteus (Glutes)", "Hamstrings", "Trapez (Traps)"),
                "Starke Ganzkörperübung mit Fokus auf Rücken und hintere Kette.");
        createIfMissing("Klimmzüge", "Latissimus (Lats)", List.of("Bizeps", "Oberer Rücken"),
                "Zugübung für Rücken und Bizeps.");
        createIfMissing("Schulterdrücken", "Schultern", List.of("Trizeps"), "Drückübung für Schultern und Trizeps.");
        createIfMissing("Rudern", "Oberer Rücken",
                List.of("Latissimus (Lats)", "Hintere Schulter (Rear Delts)", "Bizeps"),
                "Horizontale Zugübung für den oberen Rücken.");
        createIfMissing("T-Bar Row", "Oberer Rücken",
                List.of("Trapez (Traps)", "Hintere Schulter (Rear Delts)", "Latissimus (Lats)", "Bizeps"),
                "Row-Variation für Upper Back, Traps und Rear Delts.");
        createIfMissing("Seitheben", "Seitliche Schulter (Lateral Delts)", null, "Isolation der seitlichen Schulter.");
        createIfMissing("Face Pulls", "Hintere Schulter (Rear Delts)", List.of("Trapez (Traps)", "Oberer Rücken"),
                "Rear Delts und oberer Rücken.");
        createIfMissing("Bizepscurls", "Bizeps", List.of("Unterarme (Forearms)"), "Isolationsübung für den Bizeps.");
        createIfMissing("Trizepsdrücken", "Trizeps", null, "Isolationsübung für den Trizeps.");
        createIfMissing("Beinbeuger", "Hamstrings", null, "Isolationsübung für die hintere Oberschenkelmuskulatur.");
        createIfMissing("Beinstrecker", "Quadrizeps (Quads)", null, "Isolationsübung für den Quadrizeps.");
        createIfMissing("Wadenheben", "Waden (Calves)", null, "Isolationsübung für die Waden.");
    }

    private void createIfMissing(String name, String muscleGroup, List<String> secondary, String description) {
        if (!exerciseRepository.existsByNameIgnoreCaseAndCustomExerciseFalse(name)) {
            Exercise exercise = new Exercise();
            exercise.setName(name);
            exercise.setMuscleGroup(muscleGroup);
            exercise.setSecondaryMuscleGroups(MuscleGroupCatalog.toCsv(secondary));
            exercise.setDescription(description);
            exercise.setCustomExercise(false);
            exerciseRepository.save(exercise);
        }
    }

    public java.util.List<Double> generateEmbedding(Exercise exercise) {

        java.util.List<String> allMuscles = com.example.fitnestracker.util.MuscleGroupCatalog.all();

        java.util.List<String> primary = java.util.List.of(exercise.getMuscleGroup());
        java.util.List<String> secondary = com.example.fitnestracker.util.MuscleGroupCatalog
                .parseCsv(exercise.getSecondaryMuscleGroups());

        java.util.List<Double> vector = new java.util.ArrayList<>();

        for (String muscle : allMuscles) {
            if (primary.contains(muscle)) {
                vector.add(1.0);
            } else if (secondary.contains(muscle)) {
                vector.add(0.5);
            } else {
                vector.add(0.0);
            }
        }

        return vector;
    }
}
