package com.example.fitnestracker.controller;

import com.example.fitnestracker.entity.User;
import com.example.fitnestracker.entity.Workout;
import com.example.fitnestracker.service.UserService;
import com.example.fitnestracker.service.WorkoutService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import java.util.Map;

@Controller
public class DashboardController {

    private final UserService userService;
    private final WorkoutService workoutService;

    public DashboardController(UserService userService, WorkoutService workoutService) {
        this.userService = userService;
        this.workoutService = workoutService;
    }

    @GetMapping("/dashboard")
    public String dashboard(Authentication authentication, Model model) {
        String username = authentication != null ? authentication.getName() : null;

        model.addAttribute("username", username != null ? username : "Unbekannt");
        model.addAttribute("todayExercises", 0);
        model.addAttribute("todaySets", 0);
        model.addAttribute("workoutsThisWeek", 0);
        model.addAttribute("dashboardError", null);

        try {
            if (username == null) {
                throw new IllegalArgumentException("Keine Authentifizierung gefunden.");
            }

            User user = userService.findByUsername(username);
            Workout todayWorkout = workoutService.getOrCreateTodayWorkout(user);
            WorkoutService.DashboardStats stats = workoutService.buildDashboardStats(user);

            model.addAttribute("todayWorkout", todayWorkout);
            model.addAttribute("todayExercises", stats.getTodayExercises());
            model.addAttribute("todaySets", stats.getTodaySets());
            model.addAttribute("workoutsThisWeek", stats.getWorkoutsThisWeek());
        } catch (Exception e) {
            model.addAttribute("dashboardError", e.getClass().getSimpleName() + ": " + e.getMessage());
        }

        return "dashboard";
    }

    @GetMapping("/api/chart/volume")
    @ResponseBody
    public Map<String, Object> getVolumeChart(Authentication auth) {
        User user = userService.findByUsername(auth.getName());

        Map<String, Double> data = workoutService.getVolumePerDay(user);

        return Map.of(
                "labels", data.keySet(),
                "data", data.values());
    }

}
