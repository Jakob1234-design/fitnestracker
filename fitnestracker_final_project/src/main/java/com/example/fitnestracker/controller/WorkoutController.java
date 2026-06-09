package com.example.fitnestracker.controller;

import com.example.fitnestracker.entity.Exercise;
import com.example.fitnestracker.entity.User;
import com.example.fitnestracker.entity.Workout;
import com.example.fitnestracker.entity.WorkoutExercise;
import com.example.fitnestracker.service.ExerciseService;
import com.example.fitnestracker.service.UserService;
import com.example.fitnestracker.service.WorkoutService;
import com.example.fitnestracker.util.MuscleGroupCatalog;
import jakarta.validation.constraints.Min;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.*;

@Controller
public class WorkoutController {

    private final UserService userService;
    private final WorkoutService workoutService;
    private final ExerciseService exerciseService;

    public WorkoutController(UserService userService,
                             WorkoutService workoutService,
                             ExerciseService exerciseService) {
        this.userService = userService;
        this.workoutService = workoutService;
        this.exerciseService = exerciseService;
    }

    @PostMapping("/workout/start")
    public String startWorkout(Authentication authentication, RedirectAttributes redirectAttributes) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return "redirect:/login";
        }
        try {
            User user = userService.findByUsername(authentication.getName());
            Workout workout = workoutService.getOrCreateTodayWorkout(user);
            return "redirect:/workout/" + workout.getId();
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("dashboardError", "Workout konnte nicht gestartet werden: " + ex.getMessage());
            return "redirect:/dashboard";
        }
    }

    @GetMapping("/workout/today")
    public String workoutToday(Authentication authentication, RedirectAttributes redirectAttributes) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return "redirect:/login";
        }
        try {
            User user = userService.findByUsername(authentication.getName());
            Workout workout = workoutService.getOrCreateTodayWorkout(user);
            return "redirect:/workout/" + workout.getId();
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("dashboardError", "Workout konnte nicht geladen werden: " + ex.getMessage());
            return "redirect:/dashboard";
        }
    }

    @GetMapping("/workout/open")
    public String openWorkoutByDate(@RequestParam("date") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                    Authentication authentication,
                                    RedirectAttributes redirectAttributes) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return "redirect:/login";
        }
        try {
            User user = userService.findByUsername(authentication.getName());
            Workout workout = workoutService.getOrCreateWorkoutByDate(user, date);
            redirectAttributes.addFlashAttribute("successMessage", "Workout vom " + date + " wurde geöffnet.");
            return "redirect:/workout/" + workout.getId();
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("dashboardError", "Workout konnte nicht geöffnet werden: " + ex.getMessage());
            return "redirect:/dashboard";
        }
    }

    @GetMapping("/workout/{workoutId}")
    public String workoutSession(@PathVariable Long workoutId,
                                 Authentication authentication,
                                 Model model,
                                 RedirectAttributes redirectAttributes) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return "redirect:/login";
        }
        try {
            User user = userService.findByUsername(authentication.getName());
            Workout workout = workoutService.getWorkoutOwnedByUser(workoutId, user);

            model.addAttribute("workout", workout);
            model.addAttribute("availableExercises", exerciseService.getAvailableExercises(user));
            model.addAttribute("userCustomExercises", exerciseService.getUserCustomExercises(user));
            model.addAttribute("muscleGroupOptions", MuscleGroupCatalog.grouped().entrySet());
            model.addAttribute("isPastWorkout", workout.getDate().isBefore(LocalDate.now()));
            model.addAttribute("isFutureWorkout", workout.getDate().isAfter(LocalDate.now()));
            model.addAttribute("workoutActivationMap", buildWorkoutActivationMap(workout));
            return "workout-session";
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("dashboardError", "Fehler beim Laden des Workouts: " + ex.getMessage());
            return "redirect:/dashboard";
        }
    }

    private Map<String, Integer> buildWorkoutActivationMap(Workout workout) {
        Map<String, Integer> map = new LinkedHashMap<>();
        List<String> keys = List.of(
                "chestUpper", "chestMain", "chestLower", "serratus",
                "frontDelts", "lateralDelts", "rearDelts", "rotatorCuff",
                "biceps", "triceps", "forearms",
                "traps", "upperBack", "rhomboids", "lats", "lowerBack", "neck",
                "abs", "obliques",
                "glutes", "gluteMedius", "quads", "hamstrings", "adductors", "calves", "tibialisAnterior"
        );
        for (String key : keys) {
            map.put(key, 0);
        }

        for (WorkoutExercise we : workout.getWorkoutExercises()) {
            int setCount = we.getSets() == null ? 0 : we.getSets().size();
            if (setCount <= 0) {
                continue;
            }
            Exercise ex = we.getExercise();
            List<String> groups = new ArrayList<>();
            groups.add(ex.getMuscleGroup());
            groups.addAll(MuscleGroupCatalog.parseCsv(ex.getSecondaryMuscleGroups()));
            for (String group : groups) {
                for (String region : normalizeGroup(group)) {
                    map.put(region, map.get(region) + setCount);
                }
            }
        }
        return map;
    }

    private List<String> normalizeGroup(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        String g = raw.toLowerCase(Locale.ROOT);
        List<String> hits = new ArrayList<>();

        if (g.contains("obere brust")) hits.add("chestUpper");
        if (g.equals("brust") || g.contains("brust")) hits.add("chestMain");
        if (g.contains("untere brust")) hits.add("chestLower");
        if (g.contains("serratus")) hits.add("serratus");

        if (g.contains("front delts") || g.contains("vordere schulter")) hits.add("frontDelts");
        if (g.contains("lateral delts") || g.contains("seitliche schulter")) hits.add("lateralDelts");
        if (g.contains("rear delts") || g.contains("hintere schulter")) hits.add("rearDelts");
        if (g.equals("schultern") || g.contains("schultern")) hits.addAll(List.of("frontDelts", "lateralDelts", "rearDelts"));
        if (g.contains("rotatorenmanschette")) hits.add("rotatorCuff");

        if (g.contains("bizeps")) hits.add("biceps");
        if (g.contains("trizeps")) hits.add("triceps");
        if (g.contains("unterarme") || g.contains("forearms")) hits.add("forearms");
        if (g.equals("arme") || g.contains("arme")) hits.addAll(List.of("biceps", "triceps", "forearms"));

        if (g.contains("trapez") || g.contains("traps")) hits.add("traps");
        if (g.contains("oberer rücken")) hits.add("upperBack");
        if (g.contains("rhomboiden")) hits.add("rhomboids");
        if (g.contains("latissimus") || g.contains("lats")) hits.add("lats");
        if (g.contains("unterer rücken")) hits.add("lowerBack");
        if (g.contains("nacken")) hits.add("neck");
        if (g.equals("rücken") || g.contains("rücken")) hits.addAll(List.of("upperBack", "lats", "lowerBack"));

        if (g.contains("bauch") || g.contains("abs") || g.equals("core") || g.contains("core")) hits.add("abs");
        if (g.contains("obliques") || g.contains("seitliche bauchmuskeln")) hits.add("obliques");

        if (g.contains("gluteus (glutes)") || g.contains("glutes")) hits.add("glutes");
        if (g.contains("gluteus medius") || g.contains("gluteus medius/minimus")) hits.add("gluteMedius");
        if (g.contains("quadrizeps") || g.contains("quads")) hits.add("quads");
        if (g.contains("hamstrings")) hits.add("hamstrings");
        if (g.contains("adduktoren")) hits.add("adductors");
        if (g.contains("waden") || g.contains("calves")) hits.add("calves");
        if (g.contains("tibialis anterior")) hits.add("tibialisAnterior");
        if (g.equals("beine") || g.contains("beine")) hits.addAll(List.of("quads", "hamstrings", "calves"));

        return hits.stream().distinct().toList();
    }

    @PostMapping("/workout/{workoutId}/exercise")
    public String addExercise(@PathVariable Long workoutId,
                              @RequestParam Long exerciseId,
                              Authentication authentication,
                              RedirectAttributes redirectAttributes) {
        User user = userService.findByUsername(authentication.getName());
        try {
            workoutService.addExerciseToWorkout(workoutId, exerciseId, user);
            redirectAttributes.addFlashAttribute("successMessage", "Übung wurde zum Workout hinzugefügt.");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/workout/" + workoutId;
    }

    @PostMapping("/workout-exercise/{workoutExerciseId}/sets")
    public String addSet(@PathVariable Long workoutExerciseId,
                         @RequestParam @Min(1) int reps,
                         @RequestParam @Min(0) double weight,
                         @RequestParam Long workoutId,
                         Authentication authentication,
                         RedirectAttributes redirectAttributes) {
        User user = userService.findByUsername(authentication.getName());
        try {
            workoutService.addSetToWorkoutExercise(workoutExerciseId, reps, weight, user);
            redirectAttributes.addFlashAttribute("successMessage", "Satz wurde gespeichert.");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/workout/" + workoutId;
    }

    @PostMapping("/workout-exercise/{workoutExerciseId}/delete")
    public String deleteWorkoutExercise(@PathVariable Long workoutExerciseId,
                                        @RequestParam Long workoutId,
                                        Authentication authentication,
                                        RedirectAttributes redirectAttributes) {
        User user = userService.findByUsername(authentication.getName());
        try {
            workoutService.removeWorkoutExercise(workoutExerciseId, user);
            redirectAttributes.addFlashAttribute("successMessage", "Übung wurde aus dem Workout entfernt.");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/workout/" + workoutId;
    }

    @PostMapping("/workout-set/{workoutSetId}/delete")
    public String deleteWorkoutSet(@PathVariable Long workoutSetId,
                                   @RequestParam Long workoutId,
                                   Authentication authentication,
                                   RedirectAttributes redirectAttributes) {
        User user = userService.findByUsername(authentication.getName());
        try {
            workoutService.removeWorkoutSet(workoutSetId, user);
            redirectAttributes.addFlashAttribute("successMessage", "Satz wurde gelöscht.");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/workout/" + workoutId;
    }

    @PostMapping("/exercises/custom")
    public String createCustomExercise(@RequestParam String name,
                                       @RequestParam String muscleGroup,
                                       @RequestParam(required = false) List<String> secondaryMuscleGroups,
                                       @RequestParam(required = false) String description,
                                       @RequestParam Long workoutId,
                                       Authentication authentication,
                                       RedirectAttributes redirectAttributes) {
        User user = userService.findByUsername(authentication.getName());
        try {
            exerciseService.createCustomExercise(user, name, muscleGroup, secondaryMuscleGroups, description);
            redirectAttributes.addFlashAttribute("successMessage", "Eigene Übung wurde erstellt.");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/workout/" + workoutId;
    }

    @PostMapping("/exercises/{exerciseId}/delete")
    public String deleteCustomExercise(@PathVariable Long exerciseId,
                                       @RequestParam Long workoutId,
                                       Authentication authentication,
                                       RedirectAttributes redirectAttributes) {
        User user = userService.findByUsername(authentication.getName());
        try {
            exerciseService.deleteCustomExercise(exerciseId, user);
            redirectAttributes.addFlashAttribute("successMessage", "Eigene Übung wurde gelöscht.");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/workout/" + workoutId;
    }
}
