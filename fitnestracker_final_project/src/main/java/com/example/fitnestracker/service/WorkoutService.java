package com.example.fitnestracker.service;

import com.example.fitnestracker.entity.*;
import com.example.fitnestracker.repository.WorkoutExerciseRepository;
import com.example.fitnestracker.repository.WorkoutRepository;
import com.example.fitnestracker.repository.WorkoutSetRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
@Transactional
public class WorkoutService {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final WorkoutRepository workoutRepository;
    private final WorkoutExerciseRepository workoutExerciseRepository;
    private final WorkoutSetRepository workoutSetRepository;
    private final ExerciseService exerciseService;

    public WorkoutService(WorkoutRepository workoutRepository,
                          WorkoutExerciseRepository workoutExerciseRepository,
                          WorkoutSetRepository workoutSetRepository,
                          ExerciseService exerciseService) {
        this.workoutRepository = workoutRepository;
        this.workoutExerciseRepository = workoutExerciseRepository;
        this.workoutSetRepository = workoutSetRepository;
        this.exerciseService = exerciseService;
    }

    // =========================
    // WORKOUT LOGIC
    // =========================

    public Workout getOrCreateTodayWorkout(User user) {
        return getOrCreateWorkoutByDate(user, LocalDate.now());
    }

    public Workout getOrCreateWorkoutByDate(User user, LocalDate date) {
        return workoutRepository.findFirstByUserAndDateOrderByIdDesc(user, date)
                .map(w -> {
                    updateUserStreak(user, date);
                    return w;
                })
                .orElseGet(() -> {
                    Workout workout = new Workout();
                    workout.setUser(user);
                    workout.setDate(date);

                    updateUserStreak(user, date);

                    return workoutRepository.save(workout);
                });
    }

    public Workout addExerciseToWorkout(Long workoutId, Long exerciseId, User user) {
        Workout workout = getWorkoutOwnedByUser(workoutId, user);
        Exercise exercise = exerciseService.getById(exerciseId);

        if (exercise.isCustomExercise() &&
                exercise.getCreatedBy() != null &&
                !exercise.getCreatedBy().getId().equals(user.getId())) {
            throw new IllegalArgumentException("Diese benutzerdefinierte Übung gehört einem anderen User.");
        }

        WorkoutExercise workoutExercise = new WorkoutExercise();
        workoutExercise.setWorkout(workout);
        workoutExercise.setExercise(exercise);

        workout.getWorkoutExercises().add(workoutExercise);
        workoutExerciseRepository.save(workoutExercise);

        return workout;
    }

    public void addSetToWorkoutExercise(Long workoutExerciseId, int reps, double weight, User user) {
        WorkoutExercise workoutExercise = workoutExerciseRepository
                .findByIdAndWorkoutUserUsername(workoutExerciseId, user.getUsername())
                .orElseThrow(() -> new IllegalArgumentException("Workout-Übung wurde nicht gefunden oder gehört nicht dir."));

        WorkoutSet set = new WorkoutSet();
        set.setWorkoutExercise(workoutExercise);
        set.setReps(reps);
        set.setWeight(weight);
        set.setSetNumber(workoutExercise.getSets().size() + 1);

        workoutExercise.getSets().add(set);
        workoutSetRepository.save(set);
    }

    public void removeWorkoutExercise(Long workoutExerciseId, User user) {
        WorkoutExercise workoutExercise = workoutExerciseRepository
                .findByIdAndWorkoutUserUsername(workoutExerciseId, user.getUsername())
                .orElseThrow(() -> new IllegalArgumentException("Workout-Übung wurde nicht gefunden oder gehört nicht dir."));

        workoutExerciseRepository.delete(workoutExercise);
    }

    public void removeWorkoutSet(Long workoutSetId, User user) {
        WorkoutSet workoutSet = workoutSetRepository
                .findByIdAndWorkoutExerciseWorkoutUserUsername(workoutSetId, user.getUsername())
                .orElseThrow(() -> new IllegalArgumentException("Satz wurde nicht gefunden oder gehört nicht dir."));

        WorkoutExercise workoutExercise = workoutSet.getWorkoutExercise();
        workoutExercise.getSets().remove(workoutSet);

        workoutSetRepository.delete(workoutSet);

        int number = 1;
        for (WorkoutSet set : workoutExercise.getSets()) {
            set.setSetNumber(number++);
        }
    }

    // =========================
    // RPE SYSTEM
    // =========================

    public void updateRPE(Long setId, int rpe, User user) {
        WorkoutSet set = workoutSetRepository
                .findByIdAndWorkoutExerciseWorkoutUserUsername(setId, user.getUsername())
                .orElseThrow(() -> new IllegalArgumentException("Set gehört nicht dir"));

        set.setRpe(rpe);
        workoutSetRepository.save(set);
    }

    // =========================
    // CHART DATA
    // =========================

    public Map<String, Double> getVolumePerDay(User user) {
        List<Workout> workouts = getUserWorkouts(user);
        Map<LocalDate, Double> volumeByDate = new TreeMap<>();

        for (Workout workout : workouts) {
            LocalDate date = workout.getDate();
            if (date == null) {
                continue;
            }

            double volume = 0;
            for (WorkoutExercise we : workout.getWorkoutExercises()) {
                for (WorkoutSet set : we.getSets()) {
                    volume += set.getReps() * set.getWeight();
                }
            }

            volumeByDate.merge(date, volume, Double::sum);
        }

        Map<String, Double> formatted = new LinkedHashMap<>();
        for (Map.Entry<LocalDate, Double> entry : volumeByDate.entrySet()) {
            formatted.put(entry.getKey().format(DATE_FORMATTER), entry.getValue());
        }
        return formatted;
    }

    public Map<String, Double> getMaxWeightPerDay(User user, Long exerciseId) {
        List<Workout> workouts = getUserWorkouts(user);
        Map<LocalDate, Double> maxByDate = new TreeMap<>();

        for (Workout workout : workouts) {
            LocalDate date = workout.getDate();
            if (date == null) {
                continue;
            }

            double maxWeight = workout.getWorkoutExercises().stream()
                    .filter(we -> we.getExercise() != null && we.getExercise().getId().equals(exerciseId))
                    .flatMap(we -> we.getSets().stream())
                    .mapToDouble(WorkoutSet::getWeight)
                    .max()
                    .orElse(0);

            if (maxWeight > 0) {
                maxByDate.merge(date, maxWeight, Double::max);
            }
        }

        Map<String, Double> formatted = new LinkedHashMap<>();
        for (Map.Entry<LocalDate, Double> entry : maxByDate.entrySet()) {
            formatted.put(entry.getKey().format(DATE_FORMATTER), entry.getValue());
        }
        return formatted;
    }

    // =========================
    // STREAK SYSTEM
    // =========================

    public void updateUserStreak(User user, LocalDate date) {

        if (user.getLastWorkoutDate() == null) {
            user.setCurrentStreak(1);
        } else if (user.getLastWorkoutDate().plusDays(1).equals(date)) {
            user.setCurrentStreak(user.getCurrentStreak() + 1);
        } else if (!user.getLastWorkoutDate().equals(date)) {
            user.setCurrentStreak(1);
        }

        if (user.getCurrentStreak() > user.getLongestStreak()) {
            user.setLongestStreak(user.getCurrentStreak());
        }

        user.setLastWorkoutDate(date);
    }

    // =========================
    // READ METHODS
    // =========================

    @Transactional(readOnly = true)
    public List<Workout> getUserWorkouts(User user) {
        return workoutRepository.findByUserOrderByDateDesc(user);
    }

    @Transactional(readOnly = true)
    public Workout getWorkoutOwnedByUser(Long workoutId, User user) {
        return workoutRepository.findById(workoutId)
                .filter(workout -> workout.getUser().getId().equals(user.getId()))
                .orElseThrow(() -> new IllegalArgumentException("Workout wurde nicht gefunden oder gehört nicht dir."));
    }

    // =========================
    // DASHBOARD
    // =========================

    @Transactional(readOnly = true)
    public DashboardStats buildDashboardStats(User user) {
        List<Workout> workouts = getUserWorkouts(user);

        LocalDate today = LocalDate.now();
        LocalDate startOfWeek = today.with(DayOfWeek.MONDAY);

        int workoutsThisWeek = 0;
        int totalSetsThisWeek = 0;
        double totalVolumeThisWeek = 0;
        int todayExercises = 0;
        int todaySets = 0;

        for (Workout workout : workouts) {

            if (!workout.getDate().isBefore(startOfWeek) && !workout.getDate().isAfter(today)) {
                workoutsThisWeek++;

                for (WorkoutExercise we : workout.getWorkoutExercises()) {
                    totalSetsThisWeek += we.getSets().size();

                    for (WorkoutSet set : we.getSets()) {
                        totalVolumeThisWeek += set.getReps() * set.getWeight();
                    }
                }
            }

            if (workout.getDate().equals(today)) {
                todayExercises += workout.getWorkoutExercises().size();
                todaySets += workout.getWorkoutExercises()
                        .stream()
                        .mapToInt(we -> we.getSets().size())
                        .sum();
            }
        }

        int progressPercent = Math.min(100, todaySets * 20);

        DashboardStats stats = new DashboardStats();
        stats.setWorkoutsThisWeek(workoutsThisWeek);
        stats.setTotalSetsThisWeek(totalSetsThisWeek);
        stats.setTotalVolumeThisWeek(totalVolumeThisWeek);
        stats.setTodayExercises(todayExercises);
        stats.setTodaySets(todaySets);
        stats.setProgressPercent(progressPercent);

        stats.setRecentWorkouts(
                workouts.stream()
                        .sorted(Comparator.comparing(Workout::getDate).reversed())
                        .limit(5)
                        .toList()
        );

        return stats;
    }

    public static class DashboardStats {
        private int workoutsThisWeek;
        private int totalSetsThisWeek;
        private double totalVolumeThisWeek;
        private int todayExercises;
        private int todaySets;
        private int progressPercent;
        private List<Workout> recentWorkouts;

        public int getWorkoutsThisWeek() { return workoutsThisWeek; }
        public void setWorkoutsThisWeek(int workoutsThisWeek) { this.workoutsThisWeek = workoutsThisWeek; }

        public int getTotalSetsThisWeek() { return totalSetsThisWeek; }
        public void setTotalSetsThisWeek(int totalSetsThisWeek) { this.totalSetsThisWeek = totalSetsThisWeek; }

        public double getTotalVolumeThisWeek() { return totalVolumeThisWeek; }
        public void setTotalVolumeThisWeek(double totalVolumeThisWeek) { this.totalVolumeThisWeek = totalVolumeThisWeek; }

        public int getTodayExercises() { return todayExercises; }
        public void setTodayExercises(int todayExercises) { this.todayExercises = todayExercises; }

        public int getTodaySets() { return todaySets; }
        public void setTodaySets(int todaySets) { this.todaySets = todaySets; }

        public int getProgressPercent() { return progressPercent; }
        public void setProgressPercent(int progressPercent) { this.progressPercent = progressPercent; }

        public List<Workout> getRecentWorkouts() { return recentWorkouts; }
        public void setRecentWorkouts(List<Workout> recentWorkouts) { this.recentWorkouts = recentWorkouts; }
    }
}
